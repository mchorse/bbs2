package mchorse.bbs_mod.ui.utils;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.graphics.Framebuffer;
import mchorse.bbs_mod.graphics.LegacyRenderState;
import mchorse.bbs_mod.graphics.RenderState;
import mchorse.bbs_mod.graphics.RenderStates;
import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.graphics.Renderbuffer;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.texture.TextureFilter;
import mchorse.bbs_mod.graphics.texture.TextureWrap;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.NativeBufferStack;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GL30;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.HashMap;
import java.util.Map;

public class StencilFormFramebuffer
{
    private Framebuffer framebuffer;

    private int index;
    private Map<Integer, Pair<Form, String>> indexMap = new HashMap<>();

    public Framebuffer getFramebuffer()
    {
        return this.framebuffer;
    }

    public int getIndex()
    {
        return this.index;
    }

    public Map<Integer, Pair<Form, String>> getIndexMap()
    {
        return this.indexMap;
    }

    public Pair<Form, String> getPicked()
    {
        return this.indexMap.get(this.index);
    }

    public void setup(Link id)
    {
        if (this.framebuffer != null)
        {
            return;
        }

        try (RenderState state = new RenderState())
        {
            this.framebuffer = BBSModClient.getFramebuffers().getFramebuffer(id, (framebuffer) ->
            {
                Texture texture = new Texture();

                texture.setSize(2, 2);
                texture.setFilter(TextureFilter.NEAREST);
                texture.setWrap(TextureWrap.CLAMP_TO_EDGE);

                Renderbuffer renderbuffer = new Renderbuffer();

                renderbuffer.resize(2, 2);

                framebuffer.deleteTextures().attach(texture);
                framebuffer.attach(renderbuffer);
            });
        }
    }

    public void resizeGUI(int w, int h)
    {
        this.resize(w, h, BBSModClient.getGUIScale());
    }

    public void resize(int w, int h, int scale)
    {
        this.resize(w * scale, h * scale);
    }

    public void resize(int w, int h)
    {
        if (this.framebuffer != null)
        {
            Texture texture = this.framebuffer.getMainTexture();

            if (texture.width != w || texture.height != h)
            {
                try (RenderState state = new RenderState())
                {
                    this.framebuffer.resize(w, h);
                }
            }
        }
    }

    public void render(StencilMap map, Runnable render)
    {
        this.clearPicking();

        this.render(render);
        this.indexMap.putAll(map.indexMap);

        if (!this.indexMap.containsKey(this.index))
        {
            this.index = 0;
        }
    }

    public void render(Runnable render)
    {
        try (RenderState state = new RenderState(); LegacyRenderState legacy = new LegacyRenderState(); NativeBufferStack buffers = NativeBufferStack.stackPush())
        {
            FloatBuffer clear = buffers.mallocFloat(4);
            boolean dither = GL11.glIsEnabled(GL11.GL_DITHER);

            try
            {
                BBSRendering.renderOffscreen(() ->
                {
                    this.framebuffer.apply();
                    GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);
                    RenderSystem.disableScissor();
                    RenderSystem.disableBlend();
                    GlStateManager.disableAlpha();
                    GL11.glDisable(GL11.GL_STENCIL_TEST);
                    GL11.glDisable(GL11.GL_DITHER);
                    GL11.glDisable(GL30.GL_FRAMEBUFFER_SRGB);
                    RenderSystem.enableDepthTest();
                    RenderSystem.depthFunc(GL11.GL_LEQUAL);
                    RenderSystem.depthMask(true);
                    RenderSystem.colorMask(true, true, true, true);
                    RenderSystem.setShaderColor(1F, 1F, 1F, 1F);

                    /* OptiFine changes clear colours without updating Minecraft's state cache. */
                    clear.put(0F).put(0F).put(0F).put(0F).flip();
                    GL30.glClearBuffer(GL11.GL_COLOR, 0, clear);
                    clear.put(0, 1F);
                    GL30.glClearBuffer(GL11.GL_DEPTH, 0, clear);

                    render.run();
                });
            }
            finally
            {
                if (dither) GL11.glEnable(GL11.GL_DITHER);
                else GL11.glDisable(GL11.GL_DITHER);
            }
        }
    }

    public void pickGUI(UIContext context, Area area)
    {
        int scale = BBSModClient.getGUIScale();

        this.pick((context.mouseX - area.x) * scale, (area.h - context.mouseY + area.y) * scale - 1);
    }

    public void pickGUI(int x, int y)
    {
        int scale = BBSModClient.getGUIScale();

        this.pick(x * scale, y * scale);
    }

    public void pick(int x, int y)
    {
        this.index = 0;

        Texture texture = this.framebuffer.getMainTexture();

        if (x < 0 || y < 0 || x >= texture.width || y >= texture.height)
        {
            return;
        }

        int framebuffer = RenderStates.getReadFramebufferBinding();
        int buffer = GL11.glGetInteger(GL21.GL_PIXEL_PACK_BUFFER_BINDING);
        int alignment = GL11.glGetInteger(GL11.GL_PACK_ALIGNMENT);
        int rowLength = GL11.glGetInteger(GL11.GL_PACK_ROW_LENGTH);
        int skipPixels = GL11.glGetInteger(GL11.GL_PACK_SKIP_PIXELS);
        int skipRows = GL11.glGetInteger(GL11.GL_PACK_SKIP_ROWS);

        try (NativeBufferStack stack = NativeBufferStack.stackPush())
        {
            ByteBuffer pixel = stack.malloc(4);

            pixel.putInt(0, 0);
            RenderStates.bindReadFramebuffer(this.framebuffer.id);
            GL11.glReadBuffer(GL30.GL_COLOR_ATTACHMENT0);
            GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
            GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 1);
            GL11.glPixelStorei(GL11.GL_PACK_ROW_LENGTH, 0);
            GL11.glPixelStorei(GL11.GL_PACK_SKIP_PIXELS, 0);
            GL11.glPixelStorei(GL11.GL_PACK_SKIP_ROWS, 0);
            GL11.glReadPixels(x, y, 1, 1, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixel);

            int r = pixel.get(0) & 0xFF;
            int g = pixel.get(1) & 0xFF;
            int b = pixel.get(2) & 0xFF;
            int a = pixel.get(3) & 0xFF;

            this.index = a == 255 ? r | (g << 8) | (b << 16) : 0;
        }
        finally
        {
            GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, buffer);
            GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, alignment);
            GL11.glPixelStorei(GL11.GL_PACK_ROW_LENGTH, rowLength);
            GL11.glPixelStorei(GL11.GL_PACK_SKIP_PIXELS, skipPixels);
            GL11.glPixelStorei(GL11.GL_PACK_SKIP_ROWS, skipRows);
            RenderStates.bindReadFramebuffer(framebuffer);
        }
    }

    public void clearPicking()
    {
        this.index = 0;
        this.indexMap.clear();
    }

    public boolean hasPicked()
    {
        return this.index > 0;
    }
}
