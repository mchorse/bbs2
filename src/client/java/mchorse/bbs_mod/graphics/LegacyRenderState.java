package mchorse.bbs_mod.graphics;

import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;

public class LegacyRenderState implements AutoCloseable
{
    private final DepthState depth = new DepthState();
    private final boolean alpha = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
    private final boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
    private final boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
    private final boolean fog = GL11.glIsEnabled(GL11.GL_FOG);
    private final boolean lighting = GL11.glIsEnabled(GL11.GL_LIGHTING);
    private final boolean normalize = GL11.glIsEnabled(GL11.GL_NORMALIZE);
    private final boolean rescaleNormal = GL11.glIsEnabled(GL12.GL_RESCALE_NORMAL);
    private final boolean lightmap = LightmapTextureManager.INSTANCE.isEnabled();
    private final int shadeModel = GL11.glGetInteger(GL11.GL_SHADE_MODEL);
    private final int alphaFunction = GL11.glGetInteger(GL11.GL_ALPHA_TEST_FUNC);
    private final float alphaReference = GL11.glGetFloat(GL11.GL_ALPHA_TEST_REF);
    private final int cullFace = GL11.glGetInteger(GL11.GL_CULL_FACE_MODE);
    private final int sourceRGB = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
    private final int destRGB = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
    private final int sourceAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
    private final int destAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
    private final int blendEquation = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_RGB);
    private final int blendAlphaEquation = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_ALPHA);

    @Override
    public void close()
    {
        this.depth.close();

        if (this.alpha) GlStateManager.enableAlpha();
        else GlStateManager.disableAlpha();
        if (this.blend) GlStateManager.enableBlend();
        else GlStateManager.disableBlend();
        if (this.cull) GlStateManager.enableCull();
        else GlStateManager.disableCull();
        if (this.fog) GlStateManager.enableFog();
        else GlStateManager.disableFog();
        if (this.lighting) GlStateManager.enableLighting();
        else GlStateManager.disableLighting();
        if (this.normalize) GlStateManager.enableNormalize();
        else GlStateManager.disableNormalize();
        if (this.rescaleNormal) GlStateManager.enableRescaleNormal();
        else GlStateManager.disableRescaleNormal();
        if (this.lightmap) LightmapTextureManager.INSTANCE.enable();
        else LightmapTextureManager.INSTANCE.disable();

        GlStateManager.shadeModel(this.shadeModel);
        GlStateManager.alphaFunc(this.alphaFunction, this.alphaReference);
        GlStateManager.cullFace(this.cullFace == GL11.GL_FRONT ? GlStateManager.CullFace.FRONT : this.cullFace == GL11.GL_BACK ? GlStateManager.CullFace.BACK : GlStateManager.CullFace.FRONT_AND_BACK);
        GlStateManager.tryBlendFuncSeparate(this.sourceRGB, this.destRGB, this.sourceAlpha, this.destAlpha);
        GL20.glBlendEquationSeparate(this.blendEquation, this.blendAlphaEquation);
    }
}
