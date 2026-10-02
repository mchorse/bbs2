package mchorse.bbs_mod.graphics;

import com.mojang.renderpearl.backend.opengl.GlConst;
import com.mojang.renderpearl.backend.opengl.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.graphics.texture.Texture;

import java.util.ArrayList;
import java.util.List;

public class Framebuffer
{
    public int id;
    public List<Texture> textures = new ArrayList<>();
    public final List<Renderbuffer> renderbuffers = new ArrayList<>();

    private boolean deleteTextures;

    public Framebuffer()
    {
        this.id = GlStateManager.glGenFramebuffers();
    }

    public Framebuffer deleteTextures()
    {
        this.deleteTextures = true;

        return this;
    }

    public Texture getMainTexture()
    {
        return this.textures.get(0);
    }

    public Framebuffer attach(Texture texture)
    {
        return this.attach(texture, texture.getFormat().attachment);
    }

    /**
     * Attach a texture as one of the attachment buffers
     */
    public Framebuffer attach(Texture texture, int attachment)
    {
        this.textures.add(texture);

        this.bind();
        texture.bind();

        GlStateManager._glFramebufferTexture2D(GlConst.GL_FRAMEBUFFER, attachment, texture.target, texture.id, 0);

        return this;
    }

    /**
     * Attach a renderbuffer as one of the attachment buffers
     */
    public void attach(Renderbuffer renderbuffer)
    {
        this.renderbuffers.add(renderbuffer);
        renderbuffer.bind();

        GlStateManager._glFramebufferRenderbuffer(GlConst.GL_FRAMEBUFFER, renderbuffer.target, GlConst.GL_RENDERBUFFER, renderbuffer.id);
    }

    public void applyClear()
    {
        this.apply();
        this.clear();
    }

    public void apply()
    {
        Texture texture = this.getMainTexture();

        RenderSystem.viewport(0, 0, texture.width, texture.height);
        this.bind();
    }

    public void clear()
    {
        RenderStates.clearColorDepth();
    }

    public void bind()
    {
        GlStateManager._glBindFramebuffer(GlConst.GL_FRAMEBUFFER, this.id);
    }

    public void unbind()
    {
        GlStateManager._glBindFramebuffer(GlConst.GL_FRAMEBUFFER, 0);
    }

    public static void blit(int srcFbo, int dstFbo, int srcW, int srcH, int dstW, int dstH)
    {
        int prevRead = RenderStates.getReadFramebufferBinding();
        int prevDraw = GlStateManager.getBoundFramebuffer();

        RenderStates.bindReadFramebuffer(srcFbo);
        RenderStates.bindDrawFramebuffer(dstFbo);
        GlStateManager._glBlitFrameBuffer(0, 0, srcW, srcH, 0, 0, dstW, dstH, GlConst.GL_COLOR_BUFFER_BIT, GlConst.GL_LINEAR);
        RenderStates.bindReadFramebuffer(prevRead);
        RenderStates.bindDrawFramebuffer(prevDraw);
    }

    public void resize(int w, int h)
    {
        for (Texture texture : this.textures)
        {
            texture.bind();
            texture.setSize(w, h);
        }

        for (Renderbuffer renderbuffer : this.renderbuffers)
        {
            renderbuffer.bind();
            renderbuffer.resize(w, h);
            renderbuffer.unbind();
        }
    }

    public void delete()
    {
        GlStateManager._glDeleteFramebuffers(this.id);

        if (this.deleteTextures)
        {
            for (Texture texture : this.textures)
            {
                texture.delete();
            }

            this.textures.clear();
        }

        for (Renderbuffer renderbuffer : this.renderbuffers)
        {
            renderbuffer.delete();
        }

        this.renderbuffers.clear();
    }
}