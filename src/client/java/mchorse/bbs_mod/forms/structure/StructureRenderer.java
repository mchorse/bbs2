package mchorse.bbs_mod.forms.structure;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.forms.forms.StructureForm;
import mchorse.bbs_mod.mixin.client.LightmapTextureManagerAccessor;
import mchorse.bbs_mod.resources.Link;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.render.block.entity.BlockEntityRenderDispatcher;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.fluid.FluidState;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3i;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.biome.Biome;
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
    private final Map<RenderLayer, VertexBuffer> bakedLayers = new LinkedHashMap<>();
    private final Random random = Random.create();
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

    public void render(MatrixStack matrices, StructureForm form, int light)
    {
        this.render(matrices, form, light, null);
    }

    public void render(MatrixStack matrices, StructureForm form, int light, Runnable afterLayerStart)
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
            Matrix4f modelView = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(matrices.peek().getPositionMatrix());
            Matrix4f projection = RenderSystem.getProjectionMatrix();

            for (Map.Entry<RenderLayer, VertexBuffer> entry : this.bakedLayers.entrySet())
            {
                RenderLayer layer = entry.getKey();
                VertexBuffer buffer = entry.getValue();
                ShaderProgram shader;

                layer.startDrawing();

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
                        buffer.draw(modelView, projection, shader);
                    }
                    finally
                    {
                        this.unbindDrawLight(shaders);
                        VertexBuffer.unbind();
                    }
                }

                layer.endDrawing();
            }
        }
        finally
        {
            RenderSystem.setShaderColor(previousR, previousG, previousB, previousA);
        }
    }

    public void renderTEs(MatrixStack matrices, VertexConsumerProvider consumers, StructureForm form, float tickDelta, int light, int overlay)
    {
        if (renderTimes >= 10 || this.data == null || this.data.blockEntities.isEmpty())
        {
            return;
        }

        renderTimes++;

        try
        {
            MinecraftClient mc = MinecraftClient.getInstance();

            if (mc.world == null)
            {
                for (BlockEntity te : this.blockEntities.values())
                {
                    te.setWorld(null);
                }

                return;
            }

            int w = this.size.getX();
            int d = this.size.getZ();
            BlockEntityRenderDispatcher dispatcher = mc.getBlockEntityRenderDispatcher();

            for (Map.Entry<BlockPos, NbtCompound> entry : this.data.blockEntities.entrySet())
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
                    te = BlockEntity.createFromNbt(pos, state, entry.getValue(), MinecraftClient.getInstance().world.getRegistryManager());

                    if (te == null)
                    {
                        continue;
                    }

                    this.blockEntities.put(pos, te);
                }

                BlockEntityRenderer<BlockEntity> renderer = dispatcher.get(te);

                if (renderer == null)
                {
                    continue;
                }

                if (te.getWorld() != mc.world)
                {
                    te.setWorld(mc.world);
                }

                matrices.push();
                matrices.translate(pos.getX() - w / 2.0, pos.getY(), pos.getZ() - d / 2.0);

                try
                {
                    renderer.render(te, tickDelta, matrices, consumers, light, overlay);
                }
                catch (Exception ignored)
                {}

                matrices.pop();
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
            te.markRemoved();
            te.setWorld(null);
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

        this.world.setLight(LightmapTextureManager.MAX_LIGHT_COORDINATE);
        this.world.biome = resolveBiome(form);

        BlockRenderManager dispatcher = MinecraftClient.getInstance().getBlockRenderManager();
        Map<RenderLayer, BufferBuilder> builders = new LinkedHashMap<>();
        MatrixStack matrices = new MatrixStack();
        int w = this.size.getX();
        int d = this.size.getZ();
        int bufferSize = Math.max(786432, this.data.blocks.size() * 512);

        matrices.translate(-w / 2F, 0F, -d / 2F);
        this.emitBlocks(matrices, dispatcher, (layer) ->
        {
            BufferBuilder builder = builders.get(layer);

            if (builder == null)
            {
                builder = new BufferBuilder(new BufferAllocator(bufferSize), layer.getDrawMode(), layer.getVertexFormat());
                builders.put(layer, builder);
            }

            return builder;
        });

        for (Map.Entry<RenderLayer, BufferBuilder> entry : builders.entrySet())
        {
            BuiltBuffer built;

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
                    built.close();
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
        if (shaders || light == LightmapTextureManager.MAX_LIGHT_COORDINATE)
        {
            RenderSystem.setShaderColor(1F, 1F, 1F, 1F);

            return;
        }

        NativeImage image = ((LightmapTextureManagerAccessor) MinecraftClient.getInstance().gameRenderer.getLightmapTextureManager()).bbs$getImage();
        int block = MathHelper.clamp(LightmapTextureManager.getBlockLightCoordinates(light), 0, 15);
        int sky = MathHelper.clamp(LightmapTextureManager.getSkyLightCoordinates(light), 0, 15);
        int want = image.getColor(block, sky);
        int full = image.getColor(15, 15);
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

    private void emitBlocks(MatrixStack matrices, BlockRenderManager dispatcher, LayerBuffer source)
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
                RenderLayer layer = RenderLayers.getFluidLayer(fluid);

                matrices.push();
                matrices.translate(pos.getX() & ~15, pos.getY() & ~15, pos.getZ() & ~15);
                dispatcher.renderFluid(pos, this.world, new MatrixVertexConsumer(source.get(layer), matrices.peek()), state, fluid);
                matrices.pop();
            }

            if (state.getRenderType() == BlockRenderType.INVISIBLE)
            {
                continue;
            }

            RenderLayer layer = RenderLayers.getBlockLayer(state);
            VertexConsumer consumer = source.get(layer);

            matrices.push();
            matrices.translate(pos.getX(), pos.getY(), pos.getZ());
            dispatcher.renderBlock(state, pos, this.world, matrices, consumer, true, this.random);
            matrices.pop();
        }
    }

    private void sortLayers()
    {
        if (this.bakedLayers.size() <= 1)
        {
            return;
        }

        List<RenderLayer> preferred = new ArrayList<>();

        preferred.add(RenderLayer.getSolid());
        preferred.add(RenderLayer.getCutoutMipped());
        preferred.add(RenderLayer.getCutout());
        preferred.add(RenderLayer.getTripwire());
        preferred.add(RenderLayer.getTranslucent());

        Map<RenderLayer, VertexBuffer> sorted = new LinkedHashMap<>();

        for (RenderLayer layer : preferred)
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
            if (!buffer.isClosed())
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
        MinecraftClient mc = MinecraftClient.getInstance();

        if (mc == null || mc.world == null)
        {
            return null;
        }

        Registry<Biome> registry = mc.world.getRegistryManager().get(RegistryKeys.BIOME);
        Link link = form.getBiome();
        Identifier id = link == null ? null : Identifier.of(link.source, link.path);
        Biome biome = id == null ? null : registry.get(id);

        if (biome == null)
        {
            Link fallback = StructureForm.DEFAULT_BIOME;

            biome = registry.get(Identifier.of(fallback.source, fallback.path));
        }

        return biome;
    }

    @FunctionalInterface
    private interface LayerBuffer
    {
        VertexConsumer get(RenderLayer layer);
    }
}
