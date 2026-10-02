package mchorse.bbs_mod.film;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import mchorse.bbs_mod.camera.clips.misc.FilterClip.FilterPass;
import mchorse.bbs_mod.graphics.Framebuffer;
import mchorse.bbs_mod.graphics.RenderState;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.texture.TextureFilter;
import mchorse.bbs_mod.graphics.texture.TextureFormat;
import mchorse.bbs_mod.graphics.texture.TextureWrap;
import net.minecraft.client.renderer.ShaderInstance;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL30;

import java.util.List;

public class FilmPostProcessingRenderer
{
    private Framebuffer first;
    private Framebuffer second;

    public void render(List<FilterPass> filters, com.mojang.blaze3d.pipeline.RenderTarget target, ShaderInstance shader)
    {
        if (filters.isEmpty() || shader == null || target.width <= 0 || target.height <= 0)
        {
            return;
        }

        try (RenderState state = new RenderState())
        {
            RenderSystem.activeTexture(GL13.GL_TEXTURE0);
            this.resize(target.width, target.height);
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableBlend();
            RenderSystem.disableCull();
            RenderSystem.disableScissor();
            RenderSystem.colorMask(true, true, true, true);
            GL11.glDisable(GL11.GL_STENCIL_TEST);
            GL11.glDisable(GL30.GL_FRAMEBUFFER_SRGB);

            Framebuffer.blit(target.frameBufferId, this.first.id, target.width, target.height, target.width, target.height);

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

            Framebuffer.blit(source.id, target.frameBufferId, target.width, target.height, target.width, target.height);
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
        BufferBuilder builder = Tesselator.getInstance().getBuilder();

        builder.begin(PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX);
        builder.addVertex(-1D, -1D, 0D).setUv(0F, 0F);
        builder.addVertex(1D, -1D, 0D).setUv(1F, 0F);
        builder.addVertex(1D, 1D, 0D).setUv(1F, 1F);
        builder.addVertex(-1D, 1D, 0D).setUv(0F, 1F);
        BufferUploader.drawWithShader(builder.end());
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
