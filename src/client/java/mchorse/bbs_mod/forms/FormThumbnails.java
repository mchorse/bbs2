package mchorse.bbs_mod.forms;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.graphics.Framebuffer;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.graphics.gui.BBSGuiSurface;
import mchorse.bbs_mod.graphics.gui.BBSGuiTextureState;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.framework.elements.utils.UIViewportStack;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import mchorse.bbs_mod.graphics.texture.TextureFormat;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.texture.TextureFilter;
import mchorse.bbs_mod.graphics.texture.TextureWrap;
import mchorse.bbs_mod.ui.framework.UIContext;
import net.minecraft.client.Minecraft;

import java.util.IdentityHashMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public class FormThumbnails
{
    private static final int REFRESH_MS = 2000;
    private static final int REFRESH_JITTER_MS = 500;
    private static final int CAPTURES_PER_FRAME = 2;
    private static final int LIFE = 20;

    private static final Map<Form, Map<Size, Entry>> ENTRIES = new IdentityHashMap<>();

    private static long frame = -1;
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
        Entry entry = ENTRIES.computeIfAbsent(form, (Form key) -> new HashMap<>()).computeIfAbsent(new Size(pixelW, pixelH), (Size size) -> new Entry());

        entry.life = LIFE;

        boolean stale = !entry.ready || entry.pixelW != pixelW || entry.pixelH != pixelH || now - entry.lastRefresh >= entry.refreshMs;

        if (stale && captures < CAPTURES_PER_FRAME)
        {
            capture(entry, form, context, x1, y1, w, h, pixelW, pixelH);
            captures += 1;
        }

        if (entry.ready || entry.pending != null)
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

        for (Map<Size, Entry> sizes : ENTRIES.values())
        {
            for (Entry entry : sizes.values())
            {
                entry.delete();
            }
        }

        ENTRIES.clear();
    }

    private static void beginFrame()
    {
        if (frame != BBSRendering.getFrameIndex())
        {
            frame = BBSRendering.getFrameIndex();
            captures = 0;
            ageEntries();
        }
    }

    private static void ageEntries()
    {
        Iterator<Map<Size, Entry>> forms = ENTRIES.values().iterator();

        while (forms.hasNext())
        {
            Map<Size, Entry> sizes = forms.next();
            Iterator<Entry> entries = sizes.values().iterator();

            while (entries.hasNext())
            {
                Entry entry = entries.next();

                entry.life--;

                if (entry.life <= 0)
                {
                    entry.delete();
                    entries.remove();
                }
            }

            if (sizes.isEmpty())
            {
                forms.remove();
            }
        }
    }

    private static void capture(Entry entry, Form form, UIContext context, int x1, int y1, int w, int h, int pixelW, int pixelH)
    {
        GuiRenderState state = new GuiRenderState();
        int mouseX = context.mouseX;
        int mouseY = context.mouseY;
        Batcher2D original = context.batcher;
        UIViewportStack viewport = context.viewportStack;

        try (Batcher2D batcher = new Batcher2D(new GuiGraphicsExtractor(Minecraft.getInstance(), state, mouseX - x1, mouseY - y1)))
        {
            context.batcher = batcher;
            context.viewportStack = new UIViewportStack();
            context.mouseX = mouseX - x1;
            context.mouseY = mouseY - y1;
            FormUtilsClient.renderUILive(form, context, 0, 0, w, h);
        }
        finally
        {
            context.batcher = original;
            context.viewportStack = viewport;
            context.mouseX = mouseX;
            context.mouseY = mouseY;
        }

        entry.pending = state;
        entry.pixelW = pixelW;
        entry.pixelH = pixelH;
        entry.scale = Math.max(1, BBSModClient.getGUIScale());
        entry.lastRefresh = System.currentTimeMillis();
        entry.refreshMs = REFRESH_MS + ThreadLocalRandom.current().nextInt(REFRESH_JITTER_MS + 1);
    }

    private static void blit(Entry entry, UIContext context, int x, int y, int w, int h)
    {
        GuiGraphicsExtractor graphics = context.batcher.getContext();
        int left = context.globalX(x);
        int top = context.globalY(y);

        graphics.guiRenderState.addPicturesInPictureState(new BBSGuiTextureState(entry::prepare, left, top, left + w, top + h, graphics.scissorStack.peek()));
    }

    private record Size(int width, int height)
    {}

    private static class Entry
    {
        private Framebuffer framebuffer;
        private GuiRenderState pending;
        private int scale;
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

                Texture depth = new Texture();

                depth.setFormat(TextureFormat.DEPTH_STENCIL);

                depth.setSize(pixelW, pixelH);

                this.framebuffer = new Framebuffer();
                this.framebuffer.deleteTextures().attach(texture);
                this.framebuffer.attach(depth);
            }
            else if (this.framebuffer.getMainTexture().width != pixelW || this.framebuffer.getMainTexture().height != pixelH)
            {
                this.framebuffer.resize(pixelW, pixelH);
            }

            this.pixelW = pixelW;
            this.pixelH = pixelH;
        }

        private Texture prepare()
        {
            if (this.pending != null)
            {
                this.ensure(this.pixelW, this.pixelH);
                BBSGuiSurface.render(this.pending, this.framebuffer, this.scale);
                this.pending = null;
                this.ready = true;
            }

            return this.framebuffer.getMainTexture();
        }

        private void delete()
        {
            this.pending = null;
            this.ready = false;

            if (this.framebuffer != null)
            {
                this.framebuffer.delete();
                this.framebuffer = null;
            }
        }
    }
}
