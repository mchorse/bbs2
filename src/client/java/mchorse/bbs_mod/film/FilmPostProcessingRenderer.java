package mchorse.bbs_mod.film;

import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.camera.clips.misc.Filter;
import mchorse.bbs_mod.film.filters.ColorFilterType;
import mchorse.bbs_mod.graphics.Framebuffer;
import mchorse.bbs_mod.graphics.RenderState;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.texture.TextureFilter;
import mchorse.bbs_mod.graphics.texture.TextureFormat;
import mchorse.bbs_mod.graphics.texture.TextureWrap;
import mchorse.bbs_mod.graphics.shaders.ShaderProgram;
import mchorse.bbs_mod.graphics.vertex.BufferBuilder;
import mchorse.bbs_mod.graphics.vertex.BufferRenderer;
import mchorse.bbs_mod.graphics.vertex.Tessellator;
import mchorse.bbs_mod.graphics.vertex.VertexFormat;
import mchorse.bbs_mod.graphics.vertex.VertexFormats;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL30;

import java.util.List;

public class FilmPostProcessingRenderer
{
    private final FilmBloomRenderer bloom = new FilmBloomRenderer();
    private Framebuffer first;
    private Framebuffer second;

    static Framebuffer createFramebuffer(int width, int height)
    {
        Texture texture = new Texture();

        texture.setFormat(TextureFormat.RGBA_F16);
        texture.setFilter(TextureFilter.LINEAR);
        texture.setWrap(TextureWrap.CLAMP_TO_EDGE);
        texture.setSize(width, height);

        return new Framebuffer().deleteTextures().attach(texture);
    }

    static void draw()
    {
        BufferBuilder builder = Tessellator.getInstance().getBuffer();

        builder.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE);
        builder.vertex(-1D, -1D, 0D).texture(0F, 0F).next();
        builder.vertex(1D, -1D, 0D).texture(1F, 0F).next();
        builder.vertex(1D, 1D, 0D).texture(1F, 1F).next();
        builder.vertex(-1D, 1D, 0D).texture(0F, 1F).next();
        BufferRenderer.drawWithGlobalProgram(builder.end());
    }

    public void render(List<Filter.Pass> filters, net.minecraft.client.shader.Framebuffer target, ShaderProgram shader, ShaderProgram bloomShader, float tanHalfFov)
    {
        if (filters.isEmpty() || shader == null || target.framebufferTextureWidth <= 0 || target.framebufferTextureHeight <= 0)
        {
            return;
        }

        try (RenderState state = new RenderState())
        {
            this.setupState();
            this.resize(target.framebufferTextureWidth, target.framebufferTextureHeight);

            Framebuffer.blit(target.framebufferObject, this.first.id, target.framebufferTextureWidth, target.framebufferTextureHeight, target.framebufferTextureWidth, target.framebufferTextureHeight);

            Framebuffer source = this.first;
            Framebuffer destination = this.second;

            for (Filter.Pass filter : filters)
            {
                if (filter.type() == ColorFilterType.BLOOM.shaderId)
                {
                    if (bloomShader == null)
                    {
                        continue;
                    }

                    this.bloom.render(source, destination, filter, bloomShader);
                }
                else
                {
                    destination.apply();
                    RenderSystem.setShader(() -> shader);
                    RenderSystem.setShaderTexture(0, source.getMainTexture().id);
                    shader.getUniform("FilterType").set(filter.type());
                    shader.getUniform("Parameters").set(filter.first(), filter.second(), filter.third());
                    shader.getUniform("Strength").set(filter.strength());
                    shader.getUniform("TanHalfFov").set(tanHalfFov);
                    draw();
                }

                Framebuffer swap = source;

                source = destination;
                destination = swap;
            }

            Framebuffer.blit(source.id, target.framebufferObject, target.framebufferTextureWidth, target.framebufferTextureHeight, target.framebufferTextureWidth, target.framebufferTextureHeight);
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
            draw();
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
            this.first = createFramebuffer(width, height);
        }

        if (this.second == null)
        {
            this.second = createFramebuffer(width, height);
        }

        if (this.first.getMainTexture().width != width || this.first.getMainTexture().height != height)
        {
            this.first.resize(width, height);
            this.second.resize(width, height);
        }
    }

    public void close()
    {
        this.bloom.close();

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
