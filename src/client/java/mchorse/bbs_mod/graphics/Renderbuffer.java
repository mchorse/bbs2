package mchorse.bbs_mod.graphics;

import com.mojang.renderpearl.backend.opengl.GlConst;
import com.mojang.renderpearl.backend.opengl.GlStateManager;
import org.lwjgl.opengl.GL30;

public class Renderbuffer
{
    public int id;
    public final int target;
    public final int storage;

    public Renderbuffer()
    {
        this(GL30.GL_DEPTH_STENCIL_ATTACHMENT, GL30.GL_DEPTH24_STENCIL8);
    }

    public Renderbuffer(int target, int storage)
    {
        this.id = GlStateManager.glGenRenderbuffers();
        this.target = target;
        this.storage = storage;
    }

    public void bind()
    {
        GlStateManager._glBindRenderbuffer(GlConst.GL_RENDERBUFFER, this.id);
    }

    public void unbind()
    {
        GlStateManager._glBindRenderbuffer(GlConst.GL_RENDERBUFFER, 0);
    }

    public void delete()
    {
        if (this.id >= 0)
        {
            GlStateManager._glDeleteRenderbuffers(this.id);

            this.id = -1;
        }
    }

    public void resize(int width, int height)
    {
        this.bind();

        GlStateManager._glRenderbufferStorage(GlConst.GL_RENDERBUFFER, this.storage, width, height);
    }
}