package mchorse.bbs_mod.graphics;

import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.forms.CustomVertexConsumerProvider;
import mchorse.bbs_mod.graphics.vertex.VertexFormat;
import mchorse.bbs_mod.graphics.vertex.VertexFormats;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.BlockRenderLayer;
import org.lwjgl.opengl.GL11;

public class RenderLayer
{
    private static final RenderLayer[] LAYERS = createLayers();

    private final BlockRenderLayer layer;

    private static RenderLayer[] createLayers()
    {
        BlockRenderLayer[] layers = BlockRenderLayer.values();
        RenderLayer[] result = new RenderLayer[layers.length];

        for (BlockRenderLayer layer : layers)
        {
            result[layer.ordinal()] = new RenderLayer(layer);
        }

        return result;
    }

    public static RenderLayer of(BlockRenderLayer layer)
    {
        return LAYERS[layer.ordinal()];
    }

    public static RenderLayer getSolid()
    {
        return of(BlockRenderLayer.SOLID);
    }

    public static RenderLayer getCutout()
    {
        return of(BlockRenderLayer.CUTOUT);
    }

    public static RenderLayer getCutoutMipped()
    {
        return of(BlockRenderLayer.CUTOUT_MIPPED);
    }

    public static RenderLayer getTranslucent()
    {
        return of(BlockRenderLayer.TRANSLUCENT);
    }

    private RenderLayer(BlockRenderLayer layer)
    {
        this.layer = layer;
    }

    public BlockRenderLayer getNativeLayer()
    {
        return this.layer;
    }

    public VertexFormat getVertexFormat()
    {
        return VertexFormats.POSITION_COLOR_TEXTURE_LIGHT_NORMAL;
    }

    public VertexFormat.DrawMode getDrawMode()
    {
        return VertexFormat.DrawMode.QUADS;
    }

    public int getExpectedBufferSize()
    {
        return this.layer == BlockRenderLayer.SOLID ? 2097152 : 262144;
    }

    public void startDrawing()
    {
        RenderSystem.setShaderTexture(0, TextureMap.LOCATION_BLOCKS_TEXTURE);
        RenderSystem.setShader(BBSShaders::getBlockProgram);
        GlStateManager.enableTexture2D();
        /* Block colors already contain face shading and AO, so fixed-function rendering
         * (OptiFine's internal shader pack) must interpolate them without lighting */
        GlStateManager.disableLighting();
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        /* Other form renderers disable the lightmap when they finish, and fixed-function
         * rendering draws fullbright without it */
        LightmapTextureManager.INSTANCE.enable();
        GlStateManager.enableAlpha();
        GlStateManager.alphaFunc(GL11.GL_GREATER, this.layer == BlockRenderLayer.TRANSLUCENT ? 0.001F : 0.1F);
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        RenderStates.cullBlockFaces();

        if (this.layer == BlockRenderLayer.TRANSLUCENT)
        {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
        }
        else
        {
            RenderSystem.disableBlend();
        }

        CustomVertexConsumerProvider.drawLayer(this);
    }

    public void endDrawing()
    {
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
        GlStateManager.depthMask(true);
    }
}
