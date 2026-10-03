package mchorse.bbs_mod.ui.utils;

import mchorse.bbs_mod.client.BBSRendering;
import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import mchorse.bbs_mod.graphics.texture.OpenGLTextures;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.joml.Matrix4f;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.graphics.Framebuffer;
import mchorse.bbs_mod.graphics.texture.TextureFormat;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.texture.TextureFilter;
import mchorse.bbs_mod.graphics.texture.TextureWrap;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import mchorse.bbs_mod.utils.Pair;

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

        this.framebuffer = BBSModClient.getFramebuffers().getFramebuffer(id, (framebuffer) ->
        {
            Texture texture = new Texture();

            texture.setSize(2, 2);
            texture.setFilter(TextureFilter.NEAREST);
            texture.setWrap(TextureWrap.CLAMP_TO_EDGE);

            Texture renderbuffer = new Texture();

            renderbuffer.setFormat(TextureFormat.DEPTH_STENCIL);

            renderbuffer.setSize(2, 2);

            framebuffer.deleteTextures().attach(texture);
            framebuffer.attach(renderbuffer);
        });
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
        if (this.framebuffer != null && w > 0 && h > 0)
        {
            this.framebuffer.resize(w, h);
        }
    }

    public void clear()
    {
        this.framebuffer.clear();
    }

    public void render(Matrix4f projection, Runnable renderer)
    {
        this.render(projection, new Matrix4f(), null, renderer);
    }

    public void render(UIContext context, Area area, Matrix4f projection, Runnable renderer)
    {
        if (area.w <= 0 || area.h <= 0)
        {
            return;
        }

        int x = context.globalX(area.x);
        int y = context.globalY(area.y);
        Texture texture = this.framebuffer.getMainTexture();
        float scaleX = texture.width / (float) context.menu.width;
        float scaleY = texture.height / (float) context.menu.height;
        int left = Math.max(0, (int) Math.floor(x * scaleX));
        int bottom = Math.max(0, (int) Math.floor((context.menu.height - y - area.h) * scaleY));
        int right = Math.min(texture.width, (int) Math.ceil((x + area.w) * scaleX));
        int top = Math.min(texture.height, (int) Math.ceil((context.menu.height - y) * scaleY));

        if (right <= left || top <= bottom)
        {
            return;
        }

        Matrix4f transform = new Matrix4f().translation((2F * x + area.w) / context.menu.width - 1F, 1F - (2F * y + area.h) / context.menu.height, 0F).scale(area.w / (float) context.menu.width, area.h / (float) context.menu.height, 1F);

        this.render(projection, transform, new ScreenRectangle(left, bottom, right - left, top - bottom), renderer);
    }

    private void render(Matrix4f projection, Matrix4f transform, ScreenRectangle scissor, Runnable renderer)
    {
        BBSRendering.renderOffscreen(() ->
        {
            try (BBSRenderContext render = new BBSRenderContext(projection, new Matrix4f(), this.framebuffer.getMainTexture().getTexture().getFormat(), true))
            {
                render.setProjectionTransform(transform);
                render.setBlend(null);
                renderer.run();
                BBSRenderContext.render(render.snapshot(), RenderSystem.getDevice().createCommandEncoder(), this.framebuffer.getMainTexture().getTextureView(), this.framebuffer.getDepthTexture().getTextureView(), scissor);
            }
        });
    }

    public void setMap(StencilMap map)
    {
        this.indexMap.clear();
        this.indexMap.putAll(map.indexMap);
    }

    public void apply()
    {
        this.framebuffer.applyClear();
    }

    public void pickGUI(UIContext context, Area area)
    {
        Texture texture = this.framebuffer.getMainTexture();
        int x = (int) Math.floor((context.mouseX - area.x) * texture.width / (double) area.w);
        int y = texture.height - 1 - (int) Math.floor((context.mouseY - area.y) * texture.height / (double) area.h);

        this.pick(x, y);
    }

    public void pickGUI(int x, int y)
    {
        int scale = BBSModClient.getGUIScale();

        this.pick(x * scale, y * scale);
    }

    public void pickScreen(UIContext context)
    {
        Texture texture = this.framebuffer.getMainTexture();
        int x = (int) Math.floor(context.globalX(context.mouseX) * texture.width / (double) context.menu.width);
        int y = texture.height - 1 - (int) Math.floor(context.globalY(context.mouseY) * texture.height / (double) context.menu.height);

        this.pick(x, y);
    }

    public void pick(int x, int y)
    {
        Texture texture = this.framebuffer.getMainTexture();

        if (x < 0 || y < 0 || x >= texture.width || y >= texture.height)
        {
            this.index = 0;

            return;
        }

        int color = OpenGLTextures.readColor(texture.getTexture(), x, y);

        this.index = color >>> 24 == 255 ? (color >> 16 & 255) | (color & 0xFF00) | (color & 255) << 16 : 0;
    }

    public void unbind(StencilMap map)
    {
        this.unbind();

        this.setMap(map);
    }

    public void unbind()
    {
        this.framebuffer.unbind();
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
