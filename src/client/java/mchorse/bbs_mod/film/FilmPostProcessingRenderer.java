package mchorse.bbs_mod.film;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.camera.clips.misc.FilterClip.FilterPass;
import mchorse.bbs_mod.graphics.Framebuffer;
import mchorse.bbs_mod.graphics.RenderState;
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
import org.lwjgl.opengl.GL30;

import java.util.List;

public class FilmPostProcessingRenderer
{
    private Framebuffer first;
    private Framebuffer second;

    public void render(List<FilterPass> filters, net.minecraft.client.gl.Framebuffer target, ShaderProgram shader, float tanHalfFov)
    {
        if (filters.isEmpty() || shader == null || target.textureWidth <= 0 || target.textureHeight <= 0)
        {
            return;
        }

        try (RenderState state = new RenderState())
        {
            this.setupState();
            this.resize(target.textureWidth, target.textureHeight);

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
                shader.getUniform("TanHalfFov").set(tanHalfFov);
                this.draw();

                Framebuffer swap = source;

                source = destination;
                destination = swap;
            }

            Framebuffer.blit(source.id, target.fbo, target.textureWidth, target.textureHeight, target.textureWidth, target.textureHeight);
        }
    }

    public void downsample(int texture, Framebuffer target, int scale, ShaderProgram shader)
    {
        try (RenderState state = new RenderState())
        {
            this.setupState();
            target.apply();
            RenderSystem.setShader(() -> shader);
            RenderSystem.setShaderTexture(0, texture);
            shader.getUniform("Scale").set(scale);
            this.draw();
        }
    }

    private void setupState()
    {
        RenderSystem.activeTexture(GL13.GL_TEXTURE0);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableBlend();
        RenderSystem.disableCull();
        RenderSystem.disableScissor();
        RenderSystem.colorMask(true, true, true, true);
        GL11.glDisable(GL11.GL_STENCIL_TEST);
        GL11.glDisable(GL30.GL_FRAMEBUFFER_SRGB);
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
        texture.setFilter(TextureFilter.LINEAR);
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
}
