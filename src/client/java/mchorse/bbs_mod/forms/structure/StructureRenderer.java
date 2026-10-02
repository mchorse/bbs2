package mchorse.bbs_mod.forms.structure;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.forms.forms.StructureForm;
import mchorse.bbs_mod.mixin.client.LightmapTextureManagerAccessor;
import mchorse.bbs_mod.resources.Link;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

@Environment(EnvType.CLIENT)
public class StructureRenderer
{
    private static final int LIGHTMAP_ATTRIBUTE = 3;

    public static int renderTimes = 0;

    public StructureStatus status = StructureStatus.UNLOADED;
    public StructureData data;
    public FakeBlockRenderView world;
    public BlockPos size;
    public long lastModified;

    private final Map<BlockPos, BlockEntity> blockEntities = new LinkedHashMap<>();
    private final Map<RenderType, VertexBuffer> bakedLayers = new LinkedHashMap<>();
    private final RandomSource random = RandomSource.create();
    private Link bakedBiome;
    private boolean baked;

    public StructureRenderer(StructureData data, long lastModified)
    {
        this.data = data;
        this.lastModified = lastModified;
        Vec3i s = data.size;
        this.size = new BlockPos(s.getX(), s.getY(), s.getZ());
        this.world = new FakeBlockRenderView(data);
        this.status = StructureStatus.LOADED;
    }

    public void render(PoseStack matrices, StructureForm form, int light)
    {
        this.render(matrices, form, light, null);
    }

    public void render(PoseStack matrices, StructureForm form, int light, Runnable afterLayerStart)
    {
        if (this.status != StructureStatus.LOADED || this.data == null)
        {
            return;
        }

        this.ensureBaked(form);

        if (this.bakedLayers.isEmpty())
        {
            return;
        }

        float[] previous = RenderSystem.getShaderColor();
        float previousR = previous[0];
        float previousG = previous[1];
        float previousB = previous[2];
        float previousA = previous[3];

        boolean shaders = BBSRendering.isIrisShadersEnabled();

        this.applyDrawLight(light, shaders);

        try
        {
            Matrix4f modelView = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(matrices.last().pose());
            Matrix4f projection = RenderSystem.getProjectionMatrix();

            for (Map.Entry<RenderType, VertexBuffer> entry : this.bakedLayers.entrySet())
            {
                RenderType layer = entry.getKey();
                VertexBuffer buffer = entry.getValue();
                ShaderInstance shader;

                layer.setupRenderState();

                if (afterLayerStart != null)
                {
                    afterLayerStart.run();
                }

                shader = RenderSystem.getShader();

                if (shader != null)
                {
                    buffer.bind();

                    try
                    {
                        this.bindDrawLight(light, shaders);
                        buffer.drawWithShader(modelView, projection, shader);
                    }
                    finally
                    {
                        this.unbindDrawLight(shaders);
                        VertexBuffer.unbind();
                    }
                }

                layer.clearRenderState();
            }
        }
        finally
        {
            RenderSystem.setShaderColor(previousR, previousG, previousB, previousA);
        }
    }

    public void renderTEs(PoseStack matrices, MultiBufferSource consumers, StructureForm form, float tickDelta, int light, int overlay)
    {
        if (renderTimes >= 10 || this.data == null || this.data.blockEntities.isEmpty())
        {
            return;
        }

        renderTimes++;

        try
        {
            Minecraft mc = Minecraft.getInstance();

            if (mc.level == null)
            {
                for (BlockEntity te : this.blockEntities.values())
                {
                    te.setLevel(null);
                }

                return;
            }

            int w = this.size.getX();
            int d = this.size.getZ();
            BlockEntityRenderDispatcher dispatcher = mc.getBlockEntityRenderDispatcher();

            for (Map.Entry<BlockPos, CompoundTag> entry : this.data.blockEntities.entrySet())
            {
                BlockPos pos = entry.getKey();
                BlockState state = this.data.blocks.get(pos);

                if (state == null || ChiseledStructureMesher.isChiseled(state))
                {
                    continue;
                }

                BlockEntity te = this.blockEntities.get(pos);

                if (te == null)
                {
                    te = BlockEntity.loadStatic(pos, state, entry.getValue());

                    if (te == null)
                    {
                        continue;
                    }

                    this.blockEntities.put(pos, te);
                }

                BlockEntityRenderer<BlockEntity> renderer = dispatcher.getRenderer(te);

                if (renderer == null)
                {
                    continue;
                }

                if (te.getLevel() != mc.level)
                {
                    te.setLevel(mc.level);
                }

                matrices.pushPose();
                matrices.translate(pos.getX() - w / 2.0, pos.getY(), pos.getZ() - d / 2.0);

                try
                {
                    renderer.render(te, tickDelta, matrices, consumers, light, overlay);
                }
                catch (Exception ignored)
                {}

                matrices.popPose();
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
        this.detachBlockEntities();
        this.data = null;

        if (this.world != null)
        {
            this.world.delete();
            this.world = null;
        }

        this.status = StructureStatus.UNLOADED;
        this.lastModified = 0L;
    }

    private void detachBlockEntities()
    {
        for (BlockEntity te : this.blockEntities.values())
        {
            te.setRemoved();
            te.setLevel(null);
        }

        this.blockEntities.clear();
    }

    private void ensureBaked(StructureForm form)
    {
        Link biome = form.getBiome();

        if (this.baked && Objects.equals(this.bakedBiome, biome))
        {
            return;
        }

        this.bake(form);
    }

    private void bake(StructureForm form)
    {
        this.deleteBaked();

        if (this.data == null || this.data.blocks.isEmpty())
        {
            this.baked = true;
            this.bakedBiome = form.getBiome();

            return;
        }

        this.world.setLight(LightCoordsUtil.FULL_BRIGHT);
        this.world.biome = resolveBiome(form);

        BlockRenderDispatcher dispatcher = Minecraft.getInstance().getBlockRenderer();
        Map<RenderType, BufferBuilder> builders = new LinkedHashMap<>();
        PoseStack matrices = new PoseStack();
        int w = this.size.getX();
        int d = this.size.getZ();
        int bufferSize = Math.max(786432, this.data.blocks.size() * 512);

        matrices.translate(-w / 2F, 0F, -d / 2F);
        this.emitBlocks(matrices, dispatcher, (layer) ->
        {
            BufferBuilder builder = builders.get(layer);

            if (builder == null)
            {
                builder = new BufferBuilder(bufferSize);
                builder.begin(layer.mode(), layer.format());
                builders.put(layer, builder);
            }

            return builder;
        });

        for (Map.Entry<RenderType, BufferBuilder> entry : builders.entrySet())
        {
            BufferBuilder.RenderedBuffer built;

            try
            {
                built = entry.getValue().end();
            }
            catch (IllegalStateException e)
            {
                continue;
            }

            if (built == null)
            {
                continue;
            }

            VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);

            try
            {
                buffer.bind();
                buffer.upload(built);
                VertexBuffer.unbind();
                this.bakedLayers.put(entry.getKey(), buffer);
            }
            catch (Exception e)
            {
                e.printStackTrace();
                buffer.close();

                try
                {
                    built.release();
                }
                catch (IllegalStateException ignored)
                {}
            }
        }

        this.sortLayers();
        this.baked = true;
        this.bakedBiome = form.getBiome();
    }

    private void applyDrawLight(int light, boolean shaders)
    {
        if (shaders || light == LightCoordsUtil.FULL_BRIGHT)
        {
            RenderSystem.setShaderColor(1F, 1F, 1F, 1F);

            return;
        }

        NativeImage image = ((LightmapTextureManagerAccessor) Minecraft.getInstance().gameRenderer.lightTexture()).bbs$getImage();
        int block = Mth.clamp(LightCoordsUtil.block(light), 0, 15);
        int sky = Mth.clamp(LightCoordsUtil.sky(light), 0, 15);
        int want = image.getPixelRGBA(block, sky);
        int full = image.getPixelRGBA(15, 15);
        float wantR = (want & 255) / 255F;
        float wantG = (want >> 8 & 255) / 255F;
        float wantB = (want >> 16 & 255) / 255F;
        float fullR = Math.max((full & 255) / 255F, 1F / 255F);
        float fullG = Math.max((full >> 8 & 255) / 255F, 1F / 255F);
        float fullB = Math.max((full >> 16 & 255) / 255F, 1F / 255F);

        RenderSystem.setShaderColor(wantR / fullR, wantG / fullG, wantB / fullB, 1F);
    }

    private void bindDrawLight(int light, boolean shaders)
    {
        if (!shaders)
        {
            return;
        }

        /* Iris samples the lightmap from UV2. The mesh is baked fullbright. */
        GL20.glDisableVertexAttribArray(LIGHTMAP_ATTRIBUTE);
        GL30.glVertexAttribI2i(LIGHTMAP_ATTRIBUTE, light & '\uffff', light >> 16 & '\uffff');
    }

    private void unbindDrawLight(boolean shaders)
    {
        if (!shaders)
        {
            return;
        }

        GL20.glEnableVertexAttribArray(LIGHTMAP_ATTRIBUTE);
    }

    private void emitBlocks(PoseStack matrices, BlockRenderDispatcher dispatcher, LayerBuffer source)
    {
        for (Map.Entry<BlockPos, BlockState> entry : this.data.blocks.entrySet())
        {
            BlockPos pos = entry.getKey();
            BlockState state = entry.getValue();

            if (ChiseledStructureMesher.tryEmit(
                state,
                pos,
                this.data.blockEntities.get(pos),
                this.world,
                dispatcher,
                matrices,
                source::get,
                this.random))
            {
                continue;
            }

            FluidState fluid = state.getFluidState();

            if (!fluid.isEmpty())
            {
                RenderType layer = ItemBlockRenderTypes.getRenderLayer(fluid);

                matrices.pushPose();
                matrices.translate(pos.getX() & ~15, pos.getY() & ~15, pos.getZ() & ~15);
                dispatcher.renderLiquid(pos, this.world, new MatrixVertexConsumer(source.get(layer), matrices.last()), state, fluid);
                matrices.popPose();
            }

            if (state.getRenderShape() == RenderShape.INVISIBLE)
            {
                continue;
            }

            RenderType layer = ItemBlockRenderTypes.getChunkRenderType(state);
            VertexConsumer consumer = source.get(layer);

            matrices.pushPose();
            matrices.translate(pos.getX(), pos.getY(), pos.getZ());
            dispatcher.renderBatched(state, pos, this.world, matrices, consumer, true, this.random);
            matrices.popPose();
        }
    }

    private void sortLayers()
    {
        if (this.bakedLayers.size() <= 1)
        {
            return;
        }

        List<RenderType> preferred = new ArrayList<>();

        preferred.add(RenderType.solid());
        preferred.add(RenderType.cutoutMipped());
        preferred.add(RenderType.cutout());
        preferred.add(RenderType.tripwire());
        preferred.add(RenderType.translucent());

        Map<RenderType, VertexBuffer> sorted = new LinkedHashMap<>();

        for (RenderType layer : preferred)
        {
            VertexBuffer buffer = this.bakedLayers.remove(layer);

            if (buffer != null)
            {
                sorted.put(layer, buffer);
            }
        }

        sorted.putAll(this.bakedLayers);
        this.bakedLayers.clear();
        this.bakedLayers.putAll(sorted);
    }

    private void deleteBaked()
    {
        for (VertexBuffer buffer : this.bakedLayers.values())
        {
            if (!buffer.isInvalid())
            {
                buffer.close();
            }
        }

        this.bakedLayers.clear();
        this.baked = false;
        this.bakedBiome = null;
    }

    private static Biome resolveBiome(StructureForm form)
    {
        Minecraft mc = Minecraft.getInstance();

        if (mc == null || mc.level == null)
        {
            return null;
        }

        Registry<Biome> registry = mc.level.registryAccess().lookupOrThrow(Registries.BIOME);
        Link link = form.getBiome();
        Identifier id = link == null ? null : Identifier.fromNamespaceAndPath(link.source, link.path);
        Biome biome = id == null ? null : registry.get(id);

        if (biome == null)
        {
            Link fallback = StructureForm.DEFAULT_BIOME;

            biome = registry.get(Identifier.fromNamespaceAndPath(fallback.source, fallback.path));
        }

        return biome;
    }

    @FunctionalInterface
    private interface LayerBuffer
    {
        VertexConsumer get(RenderType layer);
    }
}
