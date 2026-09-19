package mchorse.bbs_mod.ui.dashboard.textures;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.graphics.Framebuffer;
import mchorse.bbs_mod.graphics.RenderStates;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.texture.TextureFilter;
import mchorse.bbs_mod.graphics.texture.TextureFormat;
import mchorse.bbs_mod.graphics.texture.TextureWrap;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.resources.Pixels;
import net.minecraft.client.gl.ShaderProgram;
import org.joml.Vector2i;
import org.lwjgl.opengl.GL11;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.nio.FloatBuffer;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;

public class ModelPaintProjection
{
    private Framebuffer surface;
    private Texture brushMask;
    private Pixels brushPixels;
    private FloatBuffer samples;
    private final Set<Long> painted = new HashSet<>();
    private int width;
    private int height;
    private int textureWidth;
    private int textureHeight;
    private int brushX;
    private int brushY;
    private BrushPreviewKey previewKey;
    private StrokeHit previousHit;

    private static Texture texture(TextureFormat format, int width, int height)
    {
        Texture texture = new Texture();
        texture.setFormat(format);
        texture.setFilter(TextureFilter.NEAREST);
        texture.setWrap(TextureWrap.CLAMP_TO_EDGE);
        texture.setSize(width, height);

        return texture;
    }

    public void resize(int width, int height, int textureWidth, int textureHeight)
    {
        if (this.surface == null)
        {
            this.surface = new Framebuffer().deleteTextures();
            this.surface.attach(texture(TextureFormat.RGBA_F32, width, height));
            this.surface.attach(texture(TextureFormat.DEPTH_F24, width, height));
        }
        else if (this.width != width || this.height != height)
        {
            this.surface.resize(width, height);
        }

        if (this.textureWidth != textureWidth || this.textureHeight != textureHeight)
        {
            this.invalidatePreview();
            this.resetStroke();
        }

        this.width = width;
        this.height = height;
        this.textureWidth = textureWidth;
        this.textureHeight = textureHeight;
    }

    public void pick(Runnable draw)
    {
        this.surface.applyClear();
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        draw.run();
    }

    public Vector2i hover(double x, double y, int viewWidth, int viewHeight)
    {
        try (MemoryStack stack = MemoryStack.stackPush())
        {
            FloatBuffer pixel = stack.mallocFloat(4);

            if (!this.readPixel(x, y, viewWidth, viewHeight, pixel) || pixel.get(3) < 0.5F || pixel.get(2) < 0.5F)
            {
                return null;
            }

            int tx = ProjectedBrush.texturePixel(pixel.get(0), this.textureWidth);
            int ty = ProjectedBrush.texturePixel(pixel.get(1), this.textureHeight);

            return tx < 0 || ty < 0 ? null : new Vector2i(tx, ty);
        }
    }

    public boolean isOverModel(double x, double y, int viewWidth, int viewHeight)
    {
        return this.getDrawId(x, y, viewWidth, viewHeight) > 0;
    }

    public int getDrawId(double x, double y, int viewWidth, int viewHeight)
    {
        try (MemoryStack stack = MemoryStack.stackPush())
        {
            FloatBuffer pixel = stack.mallocFloat(4);

            return this.readPixel(x, y, viewWidth, viewHeight, pixel) ? Math.round(pixel.get(3)) : 0;
        }
    }

    public int getPrimitiveId(double x, double y, int viewWidth, int viewHeight)
    {
        try (MemoryStack stack = MemoryStack.stackPush())
        {
            FloatBuffer pixel = stack.mallocFloat(4);

            return this.readPixel(x, y, viewWidth, viewHeight, pixel) ? Math.round(pixel.get(2)) - 1 : -1;
        }
    }

    private int screenX(double x, int viewWidth)
    {
        return Math.max(0, Math.min(this.width - 1, (int) ((x + 0.5) * this.width / viewWidth)));
    }

    private int screenY(double y, int viewHeight)
    {
        return Math.max(0, Math.min(this.height - 1, this.height - 1 - (int) ((y + 0.5) * this.height / viewHeight)));
    }

    private boolean readPixel(double x, double y, int viewWidth, int viewHeight, FloatBuffer pixel)
    {
        if (this.surface == null || x < 0 || y < 0 || x >= viewWidth || y >= viewHeight)
        {
            return false;
        }

        this.surface.bind();
        RenderStates.readPixels(this.screenX(x, viewWidth), this.screenY(y, viewHeight), 1, 1, GL11.GL_RGBA, GL11.GL_FLOAT, MemoryUtil.memAddress(pixel));

        return true;
    }

    public void resetStroke()
    {
        this.previousHit = null;
    }

    public int paint(UITextureEditor editor, double fromX, double fromY, double toX, double toY, int viewWidth, int viewHeight)
    {
        int startX = this.screenX(fromX, viewWidth);
        int startY = this.screenY(fromY, viewHeight);
        int endX = this.screenX(toX, viewWidth);
        int endY = this.screenY(toY, viewHeight);
        int x = Math.min(startX, endX);
        int y = Math.min(startY, endY);
        int width = Math.abs(endX - startX) + 1;
        int height = Math.abs(endY - startY) + 1;
        int steps = Math.max(width, height) - 1;
        int lastDrawId = 0;

        this.readSurface(x, y, width, height);
        this.painted.clear();

        for (int i = 0; i <= steps; i++)
        {
            double t = steps == 0 ? 0D : i / (double) steps;
            int px = (int) Math.round(startX + (endX - startX) * t);
            int py = (int) Math.round(startY + (endY - startY) * t);
            int index = ((py - y) * width + px - x) * 4;
            float u = this.samples.get(index);
            float v = this.samples.get(index + 1);
            float primitive = this.samples.get(index + 2);
            float draw = this.samples.get(index + 3);
            int tx = ProjectedBrush.texturePixel(u, this.textureWidth);
            int ty = ProjectedBrush.texturePixel(v, this.textureHeight);

            if (draw < 0.5F || primitive < 0.5F || tx < 0 || ty < 0)
            {
                this.resetStroke();
                continue;
            }

            StrokeHit hit = new StrokeHit(tx, ty, (int) Math.floor(u), (int) Math.floor(v), primitive, draw);

            if (this.previousHit != null && hit.connects(this.previousHit))
            {
                int distance = Math.max(Math.abs(tx - this.previousHit.x), Math.abs(ty - this.previousHit.y));

                for (int j = 1; j <= distance; j++)
                {
                    int bx = (int) Math.round(this.previousHit.x + (tx - this.previousHit.x) * j / (double) distance);
                    int by = (int) Math.round(this.previousHit.y + (ty - this.previousHit.y) * j / (double) distance);
                    this.paintBrush(editor, bx, by);
                }
            }
            else
            {
                this.paintBrush(editor, tx, ty);
            }

            this.previousHit = hit;
            lastDrawId = Math.round(draw);
        }

        editor.flushStroke();

        return lastDrawId;
    }

    private void paintBrush(UITextureEditor editor, int x, int y)
    {
        if (this.painted.add(((long) x << 32) | (y & 0xffffffffL)))
        {
            editor.paintBrush(x, y);
        }
    }

    private void readSurface(int x, int y, int width, int height)
    {
        int count = width * height * 4;

        if (this.samples == null || this.samples.capacity() < count)
        {
            MemoryUtil.memFree(this.samples);
            this.samples = MemoryUtil.memAllocFloat(count);
        }

        this.samples.clear();
        this.surface.bind();
        RenderStates.readPixels(x, y, width, height, GL11.GL_RGBA, GL11.GL_FLOAT, MemoryUtil.memAddress(this.samples));
    }

    public void invalidatePreview()
    {
        this.previewKey = null;
    }

    public void preview(UITextureEditor editor, Vector2i pixel, Consumer<ShaderProgram> draw)
    {
        BrushPreviewKey key = new BrushPreviewKey(editor, editor.getPixels(), editor.getBrushPreviewRevision(), pixel.x, pixel.y, editor.getBrushSize(), editor.getBrushSoftness(), editor.getActiveStrokeShape(), editor.isAlphaLockEnabled(), editor.isEditing(), editor.getActiveOffsetX(), editor.getActiveOffsetY());

        if (!key.equals(this.previewKey))
        {
            this.updateBrushMask(editor, pixel);
            this.previewKey = key;
        }

        ShaderProgram shader = BBSShaders.getTextureModelBrush();
        Color color = editor.getActiveDrawColor();
        shader.addSampler("BrushMask", this.brushMask.id);
        shader.addSampler("SurfaceDepth", this.surface.textures.get(1).id);
        shader.getUniform("TextureSize").set((float) this.textureWidth, (float) this.textureHeight);
        shader.getUniform("BrushOrigin").set((float) this.brushX, (float) this.brushY);
        shader.getUniform("BrushColor").set(color.r, color.g, color.b, color.a);
        draw.accept(shader);
    }

    private void updateBrushMask(UITextureEditor editor, Vector2i pixel)
    {
        int left = (editor.getBrushSize() - 1) / 2;
        int right = editor.getBrushSize() / 2;
        this.brushX = Math.max(0, pixel.x - left);
        this.brushY = Math.max(0, pixel.y - left);
        int width = Math.min(this.textureWidth, pixel.x + right + 1) - this.brushX;
        int height = Math.min(this.textureHeight, pixel.y + right + 1) - this.brushY;

        if (this.brushPixels == null || this.brushPixels.width != width || this.brushPixels.height != height)
        {
            if (this.brushPixels != null)
            {
                this.brushPixels.delete();
            }

            this.brushPixels = Pixels.fromSize(width, height);
        }

        Color color = new Color();

        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
            {
                float strength = editor.getBrushPreviewStrength(this.brushX + x, this.brushY + y, pixel.x, pixel.y);
                strength = strength > 0F ? Math.max(1F / 255F, strength) : 0F;
                this.brushPixels.setColor(x, y, color.set(strength, strength, strength, 1F));
            }
        }

        if (this.brushMask == null)
        {
            this.brushMask = texture(TextureFormat.RGBA_U8, width, height);
        }

        this.brushMask.bind();
        this.brushPixels.rewindBuffer();
        this.brushMask.updateTexture(this.brushPixels);
    }

    public void delete()
    {
        if (this.surface != null)
        {
            this.surface.delete();
            this.surface = null;
        }

        if (this.brushMask != null)
        {
            this.brushMask.delete();
            this.brushMask = null;
        }

        if (this.brushPixels != null)
        {
            this.brushPixels.delete();
            this.brushPixels = null;
        }

        MemoryUtil.memFree(this.samples);
        this.samples = null;
        this.painted.clear();
        this.invalidatePreview();
        this.resetStroke();
    }

    private record BrushPreviewKey(UITextureEditor editor, Pixels pixels, long revision, int x, int y, int size, float softness, TextureStrokeShape shape, boolean alphaLock, boolean editing, int offsetX, int offsetY)
    {}

    private record StrokeHit(int x, int y, int tileX, int tileY, float primitive, float draw)
    {
        public boolean connects(StrokeHit other)
        {
            return this.primitive == other.primitive && this.draw == other.draw && this.tileX == other.tileX && this.tileY == other.tileY;
        }
    }
}
