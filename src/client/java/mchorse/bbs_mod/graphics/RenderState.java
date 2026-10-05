package mchorse.bbs_mod.graphics;

import net.minecraft.client.renderer.GlStateManager;
import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.graphics.shaders.ShaderProgram;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

public class RenderState implements AutoCloseable
{
    private final int drawFramebuffer = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
    private final int readFramebuffer = RenderStates.getReadFramebufferBinding();
    private final int[] viewport = new int[4];
    private final int[] scissorBox = new int[4];
    private final int[] colorMask = new int[4];
    private final float[] clearColor = new float[4];
    private final float[] shaderColor = RenderSystem.getShaderColor().clone();
    private final float[] legacyColor = RenderSystem.getLegacyColor();
    private final boolean scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
    private final boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
    private final boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
    private final boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
    private final boolean stencil = GL11.glIsEnabled(GL11.GL_STENCIL_TEST);
    private final boolean srgb = GL11.glIsEnabled(GL30.GL_FRAMEBUFFER_SRGB);
    private final boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
    private final int depthFunction = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
    private final int blendEquation = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_RGB);
    private final int blendAlphaEquation = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_ALPHA);
    private final int sourceRGB = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
    private final int destRGB = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
    private final int sourceAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
    private final int destAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
    private final int activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
    private final int packAlignment = GL11.glGetInteger(GL11.GL_PACK_ALIGNMENT);
    private final int unpackAlignment = GL11.glGetInteger(GL11.GL_UNPACK_ALIGNMENT);
    private final int unpackRowLength = GL11.glGetInteger(GL11.GL_UNPACK_ROW_LENGTH);
    private final int unpackSkipPixels = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_PIXELS);
    private final int unpackSkipRows = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_ROWS);
    private final int[] shaderTextures = new int[12];
    private final int[] textures = new int[8];
    private final ShaderProgram shader = RenderSystem.getShader();
    private final int program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);

    public RenderState()
    {
        RenderStates.getIntegers(GL11.GL_VIEWPORT, this.viewport);
        RenderStates.getIntegers(GL11.GL_SCISSOR_BOX, this.scissorBox);
        RenderStates.getIntegers(GL11.GL_COLOR_WRITEMASK, this.colorMask);
        RenderStates.getFloats(GL11.GL_COLOR_CLEAR_VALUE, this.clearColor);

        for (int i = 0; i < this.shaderTextures.length; i++)
        {
            this.shaderTextures[i] = RenderSystem.getShaderTexture(i);
        }

        for (int i = 0; i < this.textures.length; i++)
        {
            RenderSystem.activeTexture(GL13.GL_TEXTURE0 + i);
            this.textures[i] = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        }

        RenderSystem.activeTexture(this.activeTexture);
        RenderSystem.getModelViewStack().push();
    }

    @Override
    public void close()
    {
        RenderStates.bindDrawFramebuffer(this.drawFramebuffer);
        RenderStates.bindReadFramebuffer(this.readFramebuffer);
        RenderSystem.viewport(this.viewport[0], this.viewport[1], this.viewport[2], this.viewport[3]);
        RenderSystem.getModelViewStack().pop();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setShaderColor(this.shaderColor[0], this.shaderColor[1], this.shaderColor[2], this.shaderColor[3]);
        GlStateManager.color(this.legacyColor[0], this.legacyColor[1], this.legacyColor[2], this.legacyColor[3]);
        this.restoreShader();

        for (int i = 0; i < this.textures.length; i++)
        {
            RenderSystem.activeTexture(GL13.GL_TEXTURE0 + i);
            GlStateManager.bindTexture(this.textures[i]);
        }

        RenderSystem.activeTexture(this.activeTexture);

        if (this.depth) RenderSystem.enableDepthTest();
        else RenderSystem.disableDepthTest();
        if (this.cull) RenderSystem.enableCull();
        else RenderSystem.disableCull();
        if (this.blend) RenderSystem.enableBlend();
        else RenderSystem.disableBlend();
        if (this.scissor) RenderSystem.enableScissor(this.scissorBox[0], this.scissorBox[1], this.scissorBox[2], this.scissorBox[3]);
        else RenderSystem.disableScissor();
        if (this.stencil) GL11.glEnable(GL11.GL_STENCIL_TEST);
        else GL11.glDisable(GL11.GL_STENCIL_TEST);
        if (this.srgb) GL11.glEnable(GL30.GL_FRAMEBUFFER_SRGB);
        else GL11.glDisable(GL30.GL_FRAMEBUFFER_SRGB);

        RenderSystem.depthMask(this.depthMask);
        RenderSystem.depthFunc(this.depthFunction);
        RenderSystem.colorMask(this.colorMask[0] != 0, this.colorMask[1] != 0, this.colorMask[2] != 0, this.colorMask[3] != 0);
        RenderSystem.blendFuncSeparate(this.sourceRGB, this.destRGB, this.sourceAlpha, this.destAlpha);
        GL20.glBlendEquationSeparate(this.blendEquation, this.blendAlphaEquation);
        RenderSystem.clearColor(this.clearColor[0], this.clearColor[1], this.clearColor[2], this.clearColor[3]);
        GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, this.packAlignment);
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, this.unpackAlignment);
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, this.unpackRowLength);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, this.unpackSkipPixels);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, this.unpackSkipRows);
    }

    private void restoreShader()
    {
        ShaderProgram current = RenderSystem.getShader();

        if (current != null)
        {
            current.unbind();
        }
        else if (this.shader != null)
        {
            this.shader.unbind();
        }

        for (int i = 0; i < this.shaderTextures.length; i++)
        {
            RenderSystem.setShaderTexture(i, this.shaderTextures[i]);
        }

        RenderSystem.setShader(() -> this.shader);

        if (this.shader != null && this.shader.getGlRef() == this.program)
        {
            this.shader.bind();
        }
        else
        {
            GL20.glUseProgram(this.program);
        }
    }
}
