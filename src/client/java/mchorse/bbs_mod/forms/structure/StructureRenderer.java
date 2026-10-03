package mchorse.bbs_mod.forms.structure;

import mchorse.bbs_mod.blocks.entities.ModelBlockEntity;
import mchorse.bbs_mod.client.renderer.ModelBlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.SubmitNodeCollector;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.util.TextureViewAndSampler;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.forms.forms.StructureForm;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import mchorse.bbs_mod.graphics.RenderState;
import mchorse.bbs_mod.graphics.shader.BBSGeometry;
import mchorse.bbs_mod.graphics.shader.BBSNativePicker;
import mchorse.bbs_mod.graphics.shader.BBSShader;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.utils.colors.Color;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

@Environment(EnvType.CLIENT)
public class StructureRenderer
{
    public static int renderTimes;

    public StructureStatus status = StructureStatus.UNLOADED;
    public StructureData data;
    public FakeBlockRenderView world;
    public BlockPos size;
    public long lastModified;

    private final Map<BlockPos, BlockEntity> blockEntities = new LinkedHashMap<>();
    private final Map<Layer, BBSGeometry> bakedLayers = new LinkedHashMap<>();
    private Link bakedBiome;
    private boolean baked;

    private static Biome resolveBiome(StructureForm form)
    {
        Minecraft minecraft = Minecraft.getInstance();

        if (minecraft.level == null)
        {
            return null;
        }

        Registry<Biome> registry = minecraft.level.registryAccess().lookupOrThrow(Registries.BIOME);
        Link link = form.getBiome();
        Biome biome = link == null ? null : registry.getValue(Identifier.fromNamespaceAndPath(link.source, link.path));

        if (biome == null)
        {
            Link fallback = StructureForm.DEFAULT_BIOME;

            biome = registry.getValue(Identifier.fromNamespaceAndPath(fallback.source, fallback.path));
        }

        return biome;
    }

    public StructureRenderer(StructureData data, long lastModified)
    {
        this.data = data;
        this.lastModified = lastModified;

        Vec3i size = data.size;

        this.size = new BlockPos(size.getX(), size.getY(), size.getZ());
        this.world = new FakeBlockRenderView(data);
        this.status = StructureStatus.LOADED;
    }

    public void render(PoseStack matrices, StructureForm form, int light)
    {
        this.render(matrices, form, light, -1);
    }

    public void render(PoseStack matrices, StructureForm form, int light, int target)
    {
        if (this.status != StructureStatus.LOADED || this.data == null)
        {
            return;
        }

        if (!this.baked || !Objects.equals(this.bakedBiome, form.getBiome()))
        {
            this.bake(form);
        }

        BBSRenderContext render = BBSRenderContext.current();
        BBSShader shader = target < 0 ? BBSShaders.getStructure() : BBSNativePicker.get(DefaultVertexFormat.BLOCK, false);

        try (RenderState ignored = new RenderState())
        {
            if (target < 0)
            {
                shader.getUniform("Light").set(light);
            }
            else
            {
                shader.getUniform("Target").set(target);
            }

            for (Map.Entry<Layer, BBSGeometry> entry : this.bakedLayers.entrySet())
            {
                Layer layer = entry.getKey();
                AbstractTexture atlas = Minecraft.getInstance().getTextureManager().getTexture(layer.atlas());

                render.setTexture("Sampler0", new TextureViewAndSampler(atlas.getTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST, true)));
                render.setBlend(target < 0 && layer.type().translucent() ? BlendFunction.TRANSLUCENT : null);

                if (target < 0)
                {
                    shader.getUniform("AlphaCutoff").set(layer.type() == ChunkSectionLayer.CUTOUT ? 0.5F : 0F);
                }

                render.capture(entry.getValue(), shader, matrices.last().pose(), matrices.last().normal());
            }
        }
    }

    public void renderTEs(PoseStack matrices, float transition, int light)
    {
        if (renderTimes >= 10 || this.data == null || this.data.blockEntities.isEmpty())
        {
            return;
        }

        renderTimes++;

        try
        {
            Minecraft minecraft = Minecraft.getInstance();

            if (minecraft.level == null)
            {
                for (BlockEntity entity : this.blockEntities.values())
                {
                    entity.setLevel(null);
                }

                return;
            }

            CameraRenderState camera = new CameraRenderState();

            camera.orientation.setFromNormalized(BBSRenderContext.current().getInverseViewRotation());

            for (Map.Entry<BlockPos, CompoundTag> entry : this.data.blockEntities.entrySet())
            {
                BlockPos pos = entry.getKey();
                BlockState block = this.data.blocks.get(pos);

                if (block == null)
                {
                    continue;
                }

                BlockEntity entity = this.blockEntities.get(pos);

                if (entity == null)
                {
                    entity = BlockEntity.loadStatic(pos, block, entry.getValue(), minecraft.level.registryAccess());

                    if (entity == null)
                    {
                        continue;
                    }

                    this.blockEntities.put(pos, entity);
                }

                entity.setLevel(minecraft.level);

                BlockEntityRenderer<BlockEntity, BlockEntityRenderState> renderer = minecraft.getBlockEntityRenderDispatcher().getRenderer(entity);

                if (renderer == null)
                {
                    continue;
                }

                matrices.pushPose();

                try
                {
                    matrices.translate(pos.getX() - this.size.getX() / 2.0, pos.getY(), pos.getZ() - this.size.getZ() / 2.0);
                    if (entity instanceof ModelBlockEntity modelBlock && (Object) renderer instanceof ModelBlockEntityRenderer modelRenderer)
                    {
                        modelRenderer.render(modelBlock, transition, matrices, light, OverlayTexture.NO_OVERLAY);
                    }
                    else
                    {
                        BlockEntityRenderState state = renderer.createRenderState();

                        renderer.extractRenderState(entity, state, transition, Vec3.ZERO, null);
                        state.lightCoords = light;
                        BBSRenderContext.current().captureNative(matrices, (PoseStack pose, SubmitNodeCollector collector) -> renderer.submit(state, pose, collector, camera), Color.white(), -1);
                    }
                }
                finally
                {
                    matrices.popPose();
                }
            }
        }
        finally
        {
            renderTimes--;
        }
    }

    public void delete()
    {
        this.deleteBaked();

        for (BlockEntity entity : this.blockEntities.values())
        {
            entity.setRemoved();
            entity.setLevel(null);
        }

        this.blockEntities.clear();
        this.data = null;

        if (this.world != null)
        {
            this.world.delete();
            this.world = null;
        }

        this.status = StructureStatus.UNLOADED;
        this.lastModified = 0L;
    }

    private void bake(StructureForm form)
    {
        this.deleteBaked();
        this.world.setLight(LightCoordsUtil.FULL_BRIGHT);
        this.world.biome = resolveBiome(form);

        Minecraft minecraft = Minecraft.getInstance();
        ModelManager models = minecraft.getModelManager();
        ModelBlockRenderer renderer = new ModelBlockRenderer(true, true, minecraft.getBlockColors());
        ModelBlockRenderer leavesRenderer = new ModelBlockRenderer(true, false, minecraft.getBlockColors());
        FluidRenderer fluids = new FluidRenderer(models.getFluidStateModelSet());
        Map<Layer, LayerBuilder> builders = new LinkedHashMap<>();
        PoseStack matrices = new PoseStack();
        BlockQuadOutput output = (x, y, z, quad, instance) ->
        {
            Layer layer = new Layer(quad.materialInfo().layer(), quad.materialInfo().sprite().atlasLocation());
            VertexConsumer consumer = builders.computeIfAbsent(layer, key -> new LayerBuilder()).builder;

            matrices.pushPose();

            try
            {
                matrices.translate(x, y, z);
                consumer.putBakedQuad(matrices.last(), quad, instance);
            }
            finally
            {
                matrices.popPose();
            }
        };

        matrices.translate(-this.size.getX() / 2F, 0F, -this.size.getZ() / 2F);

        try
        {
            for (Map.Entry<BlockPos, BlockState> entry : this.data.blocks.entrySet())
            {
                BlockPos pos = entry.getKey();
                BlockState block = entry.getValue();

                FluidState fluid = block.getFluidState();

                if (!fluid.isEmpty())
                {
                    matrices.pushPose();

                    try
                    {
                        matrices.translate(pos.getX() & ~15, pos.getY() & ~15, pos.getZ() & ~15);
                        fluids.tesselate(this.world, pos, layer -> new MatrixVertexConsumer(builders.computeIfAbsent(new Layer(layer, TextureAtlas.LOCATION_BLOCKS), key -> new LayerBuilder()).builder, matrices.last()), block, fluid);
                    }
                    finally
                    {
                        matrices.popPose();
                    }
                }

                if (block.getRenderShape() != RenderShape.INVISIBLE)
                {
                    ModelBlockRenderer blockRenderer = block.getBlock() instanceof LeavesBlock ? leavesRenderer : renderer;

                    blockRenderer.tesselateBlock(output, pos.getX(), pos.getY(), pos.getZ(), this.world, pos, block, models.getBlockStateModelSet().get(block), block.getSeed(pos));
                }
            }

            for (Map.Entry<Layer, LayerBuilder> entry : builders.entrySet().stream().sorted(Comparator.comparingInt(entry -> entry.getKey().type().ordinal())).toList())
            {
                try (MeshData mesh = entry.getValue().builder.build())
                {
                    if (mesh != null)
                    {
                        this.bakedLayers.put(entry.getKey(), BBSGeometry.copyOf(mesh));
                    }
                }
            }

            this.baked = true;
            this.bakedBiome = form.getBiome();
        }
        catch (RuntimeException | Error e)
        {
            this.deleteBaked();

            throw e;
        }
        finally
        {
            for (LayerBuilder builder : builders.values())
            {
                builder.memory.close();
            }
        }
    }

    private void deleteBaked()
    {
        for (BBSGeometry geometry : this.bakedLayers.values())
        {
            geometry.close();
        }

        this.bakedLayers.clear();
        this.baked = false;
        this.bakedBiome = null;
    }

    private record Layer(ChunkSectionLayer type, Identifier atlas)
    {}

    private static class LayerBuilder
    {
        private final ByteBufferBuilder memory = new ByteBufferBuilder(1536);
        private final BufferBuilder builder = new BufferBuilder(this.memory, PrimitiveTopology.QUADS, DefaultVertexFormat.BLOCK);
    }
}
