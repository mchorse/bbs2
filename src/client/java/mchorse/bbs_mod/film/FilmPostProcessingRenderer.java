package mchorse.bbs_mod.film;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.camera.clips.misc.FilterClip.FilterPass;
import mchorse.bbs_mod.graphics.Framebuffer;
import mchorse.bbs_mod.graphics.RenderStates;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.texture.TextureFilter;
import mchorse.bbs_mod.graphics.texture.TextureFormat;
import mchorse.bbs_mod.graphics.texture.TextureWrap;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryStack;

import java.nio.IntBuffer;
import java.util.List;

public class FilmPostProcessingRenderer
{
    private Framebuffer first;
    private Framebuffer second;

    public void render(List<FilterPass> filters, net.minecraft.client.gl.Framebuffer target, ShaderProgram shader)
    {
        if (filters.isEmpty() || shader == null || target.textureWidth <= 0 || target.textureHeight <= 0)
        {
            return;
        }

        try (MemoryStack stack = MemoryStack.stackPush())
        {
            RenderState state = new RenderState(stack);

            try
            {
                RenderSystem.activeTexture(GL13.GL_TEXTURE0);
                this.resize(target.textureWidth, target.textureHeight);
                RenderSystem.disableDepthTest();
                RenderSystem.depthMask(false);
                RenderSystem.disableBlend();
                RenderSystem.disableCull();
                RenderSystem.disableScissor();
                RenderSystem.colorMask(true, true, true, true);
                GL11.glDisable(GL11.GL_STENCIL_TEST);
                GL11.glDisable(GL30.GL_FRAMEBUFFER_SRGB);

                Framebuffer.blit(target.fbo, this.first.id, target.textureWidth, target.textureHeight, target.textureWidth, target.textureHeight);

                Framebuffer source = this.first;
                Framebuffer destination = this.second;

                for (FilterPass filter : filters)
                {
                    destination.apply();
                    RenderSystem.setShader(() -> shader);
                    RenderSystem.setShaderTexture(0, source.getMainTexture().id);
                    shader.getUniform("FilterType").set(filter.type());
                    shader.getUniform("Parameters").set(filter.first(), filter.second(), filter.third());
                    shader.getUniform("Strength").set(filter.strength());
                    this.draw();

                    Framebuffer swap = source;

                    source = destination;
                    destination = swap;
                }

                Framebuffer.blit(source.id, target.fbo, target.textureWidth, target.textureHeight, target.textureWidth, target.textureHeight);
            }
            finally
            {
                state.restore();
            }
        }
    }

    private void resize(int width, int height)
    {
        if (this.first == null)
        {
            this.first = this.createFramebuffer(width, height);
        }

        if (this.second == null)
        {
            this.second = this.createFramebuffer(width, height);
        }

        if (this.first.getMainTexture().width != width || this.first.getMainTexture().height != height)
        {
            this.first.resize(width, height);
            this.second.resize(width, height);
        }
    }

    private Framebuffer createFramebuffer(int width, int height)
    {
        Texture texture = new Texture();

        texture.setFormat(TextureFormat.RGBA_F16);
        texture.setFilter(TextureFilter.NEAREST);
        texture.setWrap(TextureWrap.CLAMP_TO_EDGE);
        texture.setSize(width, height);

        return new Framebuffer().deleteTextures().attach(texture);
    }

    private void draw()
    {
        BufferBuilder builder = Tessellator.getInstance().getBuffer();

        builder.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE);
        builder.vertex(-1D, -1D, 0D).texture(0F, 0F).next();
        builder.vertex(1D, -1D, 0D).texture(1F, 0F).next();
        builder.vertex(1D, 1D, 0D).texture(1F, 1F).next();
        builder.vertex(-1D, 1D, 0D).texture(0F, 1F).next();
        BufferRenderer.drawWithGlobalProgram(builder.end());
    }

    public void close()
    {
        if (this.first != null)
        {
            this.first.delete();
            this.first = null;
        }

        if (this.second != null)
        {
            this.second.delete();
            this.second = null;
        }
    }

    private static class RenderState
    {
        private final IntBuffer viewport;
        private final IntBuffer colorMask;
        private final ShaderProgram shader = RenderSystem.getShader();
        private final int program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        private final int readFramebuffer = RenderStates.getReadFramebufferBinding();
        private final int drawFramebuffer = GlStateManager.getBoundFramebuffer();
        private final int activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        private final int shaderTexture = RenderSystem.getShaderTexture(0);
        private final int texture;
        private final int blendSrcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
        private final int blendDstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        private final int blendSrcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
        private final int blendDstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        private final boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        private final boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        private final boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        private final boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        private final boolean scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        private final boolean stencil = GL11.glIsEnabled(GL11.GL_STENCIL_TEST);
        private final boolean srgb = GL11.glIsEnabled(GL30.GL_FRAMEBUFFER_SRGB);
        private final IntBuffer scissorBox;

        private RenderState(MemoryStack stack)
        {
            this.viewport = stack.mallocInt(4);
            this.colorMask = stack.mallocInt(4);
            this.scissorBox = stack.mallocInt(4);
            GL11.glGetIntegerv(GL11.GL_VIEWPORT, this.viewport);
            GL11.glGetIntegerv(GL11.GL_COLOR_WRITEMASK, this.colorMask);
            GL11.glGetIntegerv(GL11.GL_SCISSOR_BOX, this.scissorBox);
            RenderSystem.activeTexture(GL13.GL_TEXTURE0);
            this.texture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        }

        private void restore()
        {
            RenderStates.bindReadFramebuffer(this.readFramebuffer);
            RenderStates.bindDrawFramebuffer(this.drawFramebuffer);
            RenderSystem.viewport(this.viewport.get(0), this.viewport.get(1), this.viewport.get(2), this.viewport.get(3));
            RenderSystem.setShader(() -> this.shader);
            GlStateManager._glUseProgram(this.program);
            RenderSystem.setShaderTexture(0, this.shaderTexture);
            RenderSystem.activeTexture(GL13.GL_TEXTURE0);
            RenderSystem.bindTextureForSetup(this.texture);
            RenderSystem.activeTexture(this.activeTexture);
            RenderSystem.depthMask(this.depthMask);
            RenderSystem.colorMask(this.colorMask.get(0) != 0, this.colorMask.get(1) != 0, this.colorMask.get(2) != 0, this.colorMask.get(3) != 0);
            RenderSystem.blendFuncSeparate(this.blendSrcRgb, this.blendDstRgb, this.blendSrcAlpha, this.blendDstAlpha);

            if (this.depth) RenderSystem.enableDepthTest();
            else RenderSystem.disableDepthTest();

            if (this.blend) RenderSystem.enableBlend();
            else RenderSystem.disableBlend();

            if (this.cull) RenderSystem.enableCull();
            else RenderSystem.disableCull();

            if (this.scissor) RenderSystem.enableScissor(this.scissorBox.get(0), this.scissorBox.get(1), this.scissorBox.get(2), this.scissorBox.get(3));
            else RenderSystem.disableScissor();

            if (this.stencil) GL11.glEnable(GL11.GL_STENCIL_TEST);
            else GL11.glDisable(GL11.GL_STENCIL_TEST);

            if (this.srgb) GL11.glEnable(GL30.GL_FRAMEBUFFER_SRGB);
            else GL11.glDisable(GL30.GL_FRAMEBUFFER_SRGB);
        }
    }
}
