package mchorse.bbs_mod.graphics;

import org.lwjgl.opengl.GL12;

import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.texture.TextureFilter;
import mchorse.bbs_mod.graphics.texture.TextureWrap;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Set;

public class FramebufferPool
{
    private static final int MAX_IDLE_BUFFERS = 8;
    private static final long MAX_IDLE_BYTES = 128L * 1024L * 1024L;

    private final Set<Framebuffer> idle = new LinkedHashSet<>();
    private final Set<Framebuffer> active = new HashSet<>();
    private long idleBytes;

    private static long getBytes(Framebuffer framebuffer)
    {
        Texture texture = framebuffer.getMainTexture();

        return (long) texture.width * texture.height * 8L;
    }

    private static Framebuffer create(int width, int height)
    {
        int previousDraw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int previousRead = RenderStates.getReadFramebufferBinding();
        int previousTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        int previousRenderbuffer = GL11.glGetInteger(GL30.GL_RENDERBUFFER_BINDING);
        Framebuffer framebuffer = new Framebuffer();

        try
        {
            /* Storage goes in before attaching: some Intel drivers do not revalidate
             * an attachment whose image gets defined after it was attached. */
            Texture texture = new Texture();

            texture.setSize(width, height);
            texture.setFilter(TextureFilter.NEAREST);
            texture.setWrap(TextureWrap.CLAMP_TO_EDGE);
            RenderSystem.texParameter(texture.target, GL12.GL_TEXTURE_BASE_LEVEL, 0);
            RenderSystem.texParameter(texture.target, GL12.GL_TEXTURE_MAX_LEVEL, 0);

            Renderbuffer depth = new Renderbuffer();

            depth.resize(width, height);

            framebuffer.deleteTextures().attach(texture);
            framebuffer.attach(depth);

            GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);
            GL11.glReadBuffer(GL30.GL_COLOR_ATTACHMENT0);

            int status = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);

            if (status != GL30.GL_FRAMEBUFFER_COMPLETE)
            {
                throw new IllegalStateException("Framebuffer form " + width + "x" + height + " is incomplete: 0x" + Integer.toHexString(status) + " (" + GL11.glGetString(GL11.GL_RENDERER) + ")");
            }

            return framebuffer;
        }
        catch (RuntimeException | Error e)
        {
            framebuffer.delete();

            throw e;
        }
        finally
        {
            RenderSystem.bindTextureForSetup(previousTexture);
            GL30.glBindRenderbuffer(GL30.GL_RENDERBUFFER, previousRenderbuffer);
            RenderStates.bindDrawFramebuffer(previousDraw);
            RenderStates.bindReadFramebuffer(previousRead);
        }
    }

    public Framebuffer get(int width, int height)
    {
        Iterator<Framebuffer> iterator = this.idle.iterator();

        while (iterator.hasNext())
        {
            Framebuffer framebuffer = iterator.next();
            Texture texture = framebuffer.getMainTexture();

            if (texture.width == width && texture.height == height)
            {
                iterator.remove();
                this.idleBytes -= getBytes(framebuffer);
                this.active.add(framebuffer);

                return framebuffer;
            }
        }

        Framebuffer framebuffer = create(width, height);

        this.active.add(framebuffer);

        return framebuffer;
    }

    public void release(Framebuffer framebuffer)
    {
        if (!this.active.remove(framebuffer))
        {
            return;
        }

        this.idle.add(framebuffer);
        this.idleBytes += getBytes(framebuffer);

        Iterator<Framebuffer> iterator = this.idle.iterator();

        while (this.idle.size() > MAX_IDLE_BUFFERS || this.idleBytes > MAX_IDLE_BYTES)
        {
            Framebuffer oldest = iterator.next();

            iterator.remove();
            this.idleBytes -= getBytes(oldest);
            oldest.delete();
        }
    }

    public void delete()
    {
        for (Framebuffer framebuffer : this.idle)
        {
            framebuffer.delete();
        }

        for (Framebuffer framebuffer : this.active)
        {
            framebuffer.delete();
        }

        this.idle.clear();
        this.active.clear();
        this.idleBytes = 0L;
    }
}
