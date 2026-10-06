package mchorse.bbs_mod.forms.structure;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.graphics.LegacyRenderState;
import mchorse.bbs_mod.graphics.LegacyRenderUtils;
import net.minecraft.util.BlockRenderLayer;
import net.minecraftforge.client.ForgeHooksClient;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.forms.forms.StructureForm;
import mchorse.bbs_mod.mixin.client.LightmapTextureManagerAccessor;
import mchorse.bbs_mod.resources.Link;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.client.Minecraft;
import mchorse.bbs_mod.graphics.shaders.ShaderProgram;
import mchorse.bbs_mod.graphics.vertex.VertexBuffer;
import mchorse.bbs_mod.graphics.vertex.BufferBuilder;
import mchorse.bbs_mod.graphics.LightmapTextureManager;
import mchorse.bbs_mod.graphics.RenderLayer;
import mchorse.bbs_mod.graphics.vertex.VertexConsumer;
import mchorse.bbs_mod.graphics.vertex.VertexConsumerProvider;
import net.minecraft.client.renderer.BlockRendererDispatcher;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import mchorse.bbs_mod.graphics.MatrixStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3i;
import java.util.Random;
import net.minecraft.world.biome.Biome;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

@SideOnly(Side.CLIENT)
public class StructureRenderer
{
    private static final int LIGHTMAP_ATTRIBUTE = 3;

    public static int renderTimes = 0;

    public StructureStatus status = StructureStatus.UNLOADED;
    public StructureData data;
    public FakeBlockRenderView world;
    public BlockPos size;
    public long lastModified;

    private final Map<BlockPos, TileEntity> blockEntities = new LinkedHashMap<>();
    private final Map<RenderLayer, VertexBuffer> bakedLayers = new LinkedHashMap<>();
    private final Random random = new Random();
    private Link bakedBiome;
    private boolean baked;

    private static Biome resolveBiome(StructureForm form)
    {
        Minecraft mc = Minecraft.getMinecraft();

        if (mc == null || mc.world == null)
        {
            return null;
        }

        Link link = form.getBiome();
        ResourceLocation id = link == null ? null : new ResourceLocation(link.source, link.path);
        Biome biome = id == null ? null : Biome.REGISTRY.getObject(id);

        if (biome == null)
        {
            Link fallback = StructureForm.DEFAULT_BIOME;

            biome = Biome.REGISTRY.getObject(new ResourceLocation(fallback.source, fallback.path));
        }

        return biome;
    }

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

        boolean shaders = BBSRendering.isShaderPackEnabled();

        this.applyDrawLight(light, shaders);

        try (LegacyRenderState state = new LegacyRenderState())
        {
            Matrix4f modelView = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(matrices.peek().getPositionMatrix());
            Matrix4f projection = RenderSystem.getProjectionMatrix();

            for (Map.Entry<RenderLayer, VertexBuffer> entry : this.bakedLayers.entrySet())
            {
                RenderLayer layer = entry.getKey();
                VertexBuffer buffer = entry.getValue();
                ShaderProgram shader;

                layer.startDrawing();

                try
                {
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
                            buffer.setLight(shaders ? light : -1);
                            buffer.draw(modelView, projection, shader);
                        }
                        finally
                        {
                            this.unbindDrawLight(shaders);
                            VertexBuffer.unbind();
                        }
                    }
                }
                finally
                {
                    layer.endDrawing();
                }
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
            Minecraft mc = Minecraft.getMinecraft();

            if (mc.world == null)
            {
                for (TileEntity te : this.blockEntities.values())
                {
                    te.setWorld(null);
                }

                return;
            }

            int w = this.size.getX();
            int d = this.size.getZ();
            TileEntityRendererDispatcher dispatcher = TileEntityRendererDispatcher.instance;

            for (Map.Entry<BlockPos, NBTTagCompound> entry : this.data.blockEntities.entrySet())
            {
                BlockPos pos = entry.getKey();
                IBlockState state = this.data.blocks.get(pos);

                if (state == null)
                {
                    continue;
                }

                TileEntity te = this.blockEntities.get(pos);

                if (te == null)
                {
                    te = this.world.getTileEntity(pos);

                    if (te == null)
                    {
                        continue;
                    }

                    this.blockEntities.put(pos, te);
                }

                TileEntitySpecialRenderer<TileEntity> renderer = dispatcher.getRenderer(te);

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
                    TileEntity tile = te;

                    LegacyRenderUtils.render(matrices, light, () -> renderer.render(tile, 0D, 0D, 0D, tickDelta, -1, 1F));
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

    public void invalidateMeshes()
    {
        this.baked = false;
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
        for (TileEntity te : this.blockEntities.values())
        {
            te.invalidate();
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

        BlockRendererDispatcher dispatcher = Minecraft.getMinecraft().getBlockRendererDispatcher();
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
                builder = new BufferBuilder(bufferSize);
                builder.begin(layer.getDrawMode(), layer.getVertexFormat());
                builders.put(layer, builder);
            }

            return builder;
        });

        for (Map.Entry<RenderLayer, BufferBuilder> entry : builders.entrySet())
        {
            BufferBuilder.BuiltBuffer built;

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
        if (shaders || light == LightmapTextureManager.MAX_LIGHT_COORDINATE)
        {
            RenderSystem.setShaderColor(1F, 1F, 1F, 1F);

            return;
        }

        int[] image = ((LightmapTextureManagerAccessor) Minecraft.getMinecraft().entityRenderer).bbs$getLightmapColors();
        int block = MathHelper.clamp(LightmapTextureManager.getBlockLightCoordinates(light), 0, 15);
        int sky = MathHelper.clamp(LightmapTextureManager.getSkyLightCoordinates(light), 0, 15);
        int want = image[block + sky * 16];
        int full = image[255];
        float wantR = (want >> 16 & 255) / 255F;
        float wantG = (want >> 8 & 255) / 255F;
        float wantB = (want & 255) / 255F;
        float fullR = Math.max((full >> 16 & 255) / 255F, 1F / 255F);
        float fullG = Math.max((full >> 8 & 255) / 255F, 1F / 255F);
        float fullB = Math.max((full & 255) / 255F, 1F / 255F);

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

    private void emitBlocks(MatrixStack matrices, BlockRendererDispatcher dispatcher, LayerBuffer source)
    {
        BlockMeshBuilder builder = new BlockMeshBuilder();

        try
        {
            for (BlockRenderLayer nativeLayer : BlockRenderLayer.values())
            {
                ForgeHooksClient.setRenderLayer(nativeLayer);

                for (Map.Entry<BlockPos, IBlockState> entry : this.data.blocks.entrySet())
                {
                    IBlockState state = entry.getValue();

                    if (state.getRenderType() != EnumBlockRenderType.INVISIBLE && state.getBlock().canRenderInLayer(state, nativeLayer))
                    {
                        builder.emit(state, entry.getKey(), this.world, matrices, source.get(RenderLayer.of(nativeLayer)));
                    }
                }
            }
        }
        finally
        {
            ForgeHooksClient.setRenderLayer(null);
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

    @FunctionalInterface
    private interface LayerBuffer
    {
        VertexConsumer get(RenderLayer layer);
    }
}
