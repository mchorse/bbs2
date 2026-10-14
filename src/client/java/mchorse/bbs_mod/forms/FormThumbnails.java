package mchorse.bbs_mod.forms;

import net.minecraft.client.renderer.GlStateManager;
import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.graphics.VertexSorter;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.graphics.DepthState;
import mchorse.bbs_mod.graphics.Framebuffer;
import mchorse.bbs_mod.graphics.RenderStates;
import mchorse.bbs_mod.graphics.Renderbuffer;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.texture.TextureFilter;
import mchorse.bbs_mod.graphics.texture.TextureWrap;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.Minecraft;
import mchorse.bbs_mod.graphics.MatrixStack;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public class FormThumbnails
{
    private static final int REFRESH_MS = 2000;
    private static final int REFRESH_JITTER_MS = 500;
    private static final int CAPTURES_PER_FRAME = 2;
    private static final int LIFE = 20;
    private static final long FRAME_NS = 8_000_000L;

    private static final Map<Form, Entry> ENTRIES = new IdentityHashMap<>();

    private static long frameNs;
    private static int captures;

    public static void render(Form form, UIContext context, int x1, int y1, int x2, int y2)
    {
        if (form == null || FormUtilsClient.getRenderer(form) == null)
        {
            return;
        }

        int w = x2 - x1;
        int h = y2 - y1;

        if (w <= 0 || h <= 0)
        {
            return;
        }

        beginFrame();

        long now = System.currentTimeMillis();
        int scale = Math.max(1, BBSModClient.getGUIScale());
        int pixelW = w * scale;
        int pixelH = h * scale;
        Entry entry = ENTRIES.computeIfAbsent(form, k -> new Entry());

        entry.life = LIFE;

        boolean stale = !entry.ready || entry.pixelW != pixelW || entry.pixelH != pixelH || now - entry.lastRefresh >= entry.refreshMs;

        if (stale && captures < CAPTURES_PER_FRAME)
        {
            capture(entry, form, context, x1, y1, w, h, pixelW, pixelH);
            captures += 1;
        }

        if (entry.ready)
        {
            blit(entry, context, x1, y1, w, h);
        }
        else
        {
            FormUtilsClient.renderUILive(form, context, x1, y1, x2, y2);
        }
    }

    public static void clear()
    {
        if (ENTRIES.isEmpty())
        {
            return;
        }

        for (Entry entry : ENTRIES.values())
        {
            entry.delete();
        }

        ENTRIES.clear();
    }

    private static void beginFrame()
    {
        long now = System.nanoTime();

        /* UIContext has no frame id; a gap over ~half a 60 Hz frame is a new frame. */
        if (now - frameNs > FRAME_NS)
        {
            frameNs = now;
            captures = 0;
            ageEntries();
        }
    }

    private static void ageEntries()
    {
        Iterator<Map.Entry<Form, Entry>> it = ENTRIES.entrySet().iterator();

        while (it.hasNext())
        {
            Entry entry = it.next().getValue();

            entry.life -= 1;

            if (entry.life <= 0)
            {
                entry.delete();
                it.remove();
            }
        }
    }

    private static void capture(Entry entry, Form form, UIContext context, int x1, int y1, int w, int h, int pixelW, int pixelH)
    {
        entry.ensure(pixelW, pixelH);
        context.batcher.flush();

        int mouseX = context.mouseX;
        int mouseY = context.mouseY;
        MatrixStack matrices = context.batcher.getContext().getMatrices();
        boolean scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);

        MatrixStackUtils.cacheMatrices();
        matrices.push();
        matrices.loadIdentity();
        context.mouseX = mouseX - x1;
        context.mouseY = mouseY - y1;

        if (scissor)
        {
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
        }

        try (DepthState depth = new DepthState())
        {
            RenderSystem.depthMask(true);
            entry.framebuffer.apply();
            RenderStates.clearTransparent();
            RenderSystem.setProjectionMatrix(new Matrix4f().ortho(0, w, h, 0, -10000F, 10000F), VertexSorter.BY_Z);
            FormUtilsClient.renderUILive(form, context, 0, 0, w, h);
            context.batcher.flush();
            entry.ready = true;
            entry.lastRefresh = System.currentTimeMillis();
            entry.refreshMs = REFRESH_MS + ThreadLocalRandom.current().nextInt(REFRESH_JITTER_MS + 1);
        }
        finally
        {
            Minecraft.getMinecraft().getFramebuffer().bindFramebuffer(true);
            MatrixStackUtils.restoreMatrices();
            matrices.pop();
            context.mouseX = mouseX;
            context.mouseY = mouseY;

            if (scissor)
            {
                GL11.glEnable(GL11.GL_SCISSOR_TEST);
            }
        }
    }

    private static void blit(Entry entry, UIContext context, int x, int y, int w, int h)
    {
        Texture texture = entry.framebuffer.getMainTexture();

        context.batcher.texturedBox(texture, Colors.WHITE, x, y, w, h, 0, texture.height, texture.width, 0);
    }

    private static class Entry
    {
        private Framebuffer framebuffer;
        private int pixelW;
        private int pixelH;
        private long lastRefresh;
        private int refreshMs;
        private int life;
        private boolean ready;

        private void ensure(int pixelW, int pixelH)
        {
            if (this.framebuffer == null)
            {
                Texture texture = new Texture();

                texture.setSize(pixelW, pixelH);
                texture.setFilter(TextureFilter.NEAREST);
                texture.setWrap(TextureWrap.CLAMP_TO_EDGE);

                Renderbuffer depth = new Renderbuffer();

                depth.resize(pixelW, pixelH);

                this.framebuffer = new Framebuffer();
                this.framebuffer.deleteTextures().attach(texture);
                this.framebuffer.attach(depth);
                this.framebuffer.unbind();
            }
            else if (this.pixelW != pixelW || this.pixelH != pixelH)
            {
                this.framebuffer.resize(pixelW, pixelH);
            }

            this.pixelW = pixelW;
            this.pixelH = pixelH;
        }

        private void delete()
        {
            if (this.framebuffer != null)
            {
                this.framebuffer.delete();
                this.framebuffer = null;
            }
        }
    }
}
