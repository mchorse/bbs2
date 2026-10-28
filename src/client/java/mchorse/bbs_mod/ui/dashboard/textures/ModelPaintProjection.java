package mchorse.bbs_mod.ui.dashboard.textures;

import com.github.bsideup.jabel.Desugar;
import java.util.Objects;

import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.graphics.Framebuffer;
import mchorse.bbs_mod.graphics.RenderStates;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.texture.TextureFilter;
import mchorse.bbs_mod.graphics.texture.TextureFormat;
import mchorse.bbs_mod.graphics.texture.TextureWrap;
import mchorse.bbs_mod.ui.dashboard.textures.tools.TextureBrush;
import mchorse.bbs_mod.ui.dashboard.textures.tools.TextureStrokeShape;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.resources.Pixels;
import mchorse.bbs_mod.graphics.shaders.ShaderProgram;
import org.joml.Vector2i;
import org.lwjgl.opengl.GL11;
import mchorse.bbs_mod.utils.NativeBufferStack;
import mchorse.bbs_mod.utils.NativeBuffers;

import java.nio.FloatBuffer;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Consumer;

public class ModelPaintProjection
{
    private Framebuffer surface;
    private Texture brushMask;
    private Pixels brushPixels;
    private final MirrorPreview mirrorPreview = new MirrorPreview();
    private FloatBuffer samples;
    private final Set<Long> painted = new HashSet<>();
    private final Set<MirrorStamp> mirrored = new HashSet<>();
    private final Map<Integer, Float> brushStrengths = new HashMap<>();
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
        try (NativeBufferStack stack = NativeBufferStack.stackPush())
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
        try (NativeBufferStack stack = NativeBufferStack.stackPush())
        {
            FloatBuffer pixel = stack.mallocFloat(4);

            return this.readPixel(x, y, viewWidth, viewHeight, pixel) ? Math.round(pixel.get(3)) : 0;
        }
    }

    public int getPrimitiveId(double x, double y, int viewWidth, int viewHeight)
    {
        try (NativeBufferStack stack = NativeBufferStack.stackPush())
        {
            FloatBuffer pixel = stack.mallocFloat(4);

            return this.readPixel(x, y, viewWidth, viewHeight, pixel) ? Math.round(pixel.get(2)) - 1 : -1;
        }
    }

    public MirrorBrush getMirroredBrush(double x, double y, int viewWidth, int viewHeight, BiFunction<Integer, Integer, ModelPaintMirror.Face> faces)
    {
        try (NativeBufferStack stack = NativeBufferStack.stackPush())
        {
            FloatBuffer pixel = stack.mallocFloat(4);

            if (!this.readPixel(x, y, viewWidth, viewHeight, pixel) || pixel.get(3) < 0.5F || pixel.get(2) < 0.5F)
            {
                return null;
            }

            ModelPaintMirror.Face face = faces.apply(Math.round(pixel.get(3)), Math.round(pixel.get(2)) - 1);

            return face == null ? null : new MirrorBrush(face, (int) Math.floor(pixel.get(0)), (int) Math.floor(pixel.get(1)));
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
        RenderStates.readPixels(this.screenX(x, viewWidth), this.screenY(y, viewHeight), 1, 1, GL11.GL_RGBA, GL11.GL_FLOAT, NativeBuffers.memAddress(pixel));

        return true;
    }

    public void resetStroke()
    {
        this.previousHit = null;
    }

    public int paint(UITextureEditor editor, TextureBrush brush, double fromX, double fromY, double toX, double toY, int viewWidth, int viewHeight, BiFunction<Integer, Integer, ModelPaintMirror.Face> faces)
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
        this.mirrored.clear();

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

            ModelPaintMirror.Face face = faces == null ? null : faces.apply(Math.round(draw), Math.round(primitive) - 1);
            StrokeHit hit = new StrokeHit(tx, ty, (int) Math.floor(u), (int) Math.floor(v), primitive, draw, face);

            if (this.previousHit != null && hit.connects(this.previousHit))
            {
                int distance = Math.max(Math.abs(tx - this.previousHit.x), Math.abs(ty - this.previousHit.y));

                for (int j = 1; j <= distance; j++)
                {
                    int bx = (int) Math.round(this.previousHit.x + (tx - this.previousHit.x) * j / (double) distance);
                    int by = (int) Math.round(this.previousHit.y + (ty - this.previousHit.y) * j / (double) distance);
                    this.paintBrush(editor, brush, bx, by, hit);
                }
            }
            else
            {
                this.paintBrush(editor, brush, tx, ty, hit);
            }

            this.previousHit = hit;
            lastDrawId = Math.round(draw);
        }

        editor.flushStroke();

        return lastDrawId;
    }

    private void paintBrush(UITextureEditor editor, TextureBrush brush, int x, int y, StrokeHit hit)
    {
        boolean source = this.painted.add(((long) x << 32) | (y & 0xffffffffL));
        MirrorBrush mirror = hit.face == null ? null : new MirrorBrush(hit.face, hit.tileX, hit.tileY);

        if (mirror != null && this.mirrored.add(new MirrorStamp(x, y, mirror)))
        {
            this.collectBrush(editor, brush, x, y, mirror, source, false);

            for (Map.Entry<Integer, Float> entry : this.brushStrengths.entrySet())
            {
                int index = entry.getKey();

                editor.paintPixel(index % this.textureWidth, index / this.textureWidth, entry.getValue());
            }
        }
        else if (source)
        {
            editor.paintBrush(brush, x, y);
        }
    }

    private void collectBrush(UITextureEditor editor, TextureBrush brush, int x, int y, MirrorBrush mirror, boolean includeSource, boolean preview)
    {
        this.brushStrengths.clear();

        if (includeSource)
        {
            int left = brush.getLeft();
            int right = brush.getRight();

            for (int py = Math.max(0, y - left); py <= Math.min(this.textureHeight - 1, y + right); py++)
            {
                for (int px = Math.max(0, x - left); px <= Math.min(this.textureWidth - 1, x + right); px++)
                {
                    float strength = !preview || editor.canPreviewPixel(px, py) ? brush.getStrengthAt(px, py, x, y) : 0F;

                    if (strength > 0F)
                    {
                        this.brushStrengths.put(py * this.textureWidth + px, strength);
                    }
                }
            }
        }

        mirror.face.visitBrush(x, y, mirror.tileX, mirror.tileY, brush.getSize(), this.textureWidth, this.textureHeight, (px, py, sx, sy) ->
        {
            float strength = brush.getStrengthAt(sx, sy, x, y);

            if (strength > 0F && (!preview || editor.canPreviewPixel(px, py)))
            {
                this.brushStrengths.merge(py * this.textureWidth + px, strength, Math::max);
            }
        });
    }

    private void readSurface(int x, int y, int width, int height)
    {
        int count = width * height * 4;

        if (this.samples == null || this.samples.capacity() < count)
        {
            NativeBuffers.memFree(this.samples);
            this.samples = NativeBuffers.memAllocFloat(count);
        }

        this.samples.clear();
        this.surface.bind();
        RenderStates.readPixels(x, y, width, height, GL11.GL_RGBA, GL11.GL_FLOAT, NativeBuffers.memAddress(this.samples));
    }

    public void invalidatePreview()
    {
        this.previewKey = null;
    }

    public void preview(UITextureEditor editor, TextureBrush brush, Color color, Vector2i pixel, MirrorBrush mirror, Consumer<ShaderProgram> draw)
    {
        BrushPreviewKey key = new BrushPreviewKey(editor, editor.getPixels(), editor.getBrushPreviewRevision(), pixel.x, pixel.y, brush.getSize(), brush.getSoftness(), brush.getShape(), editor.isAlphaLockEnabled(), editor.isEditing(), editor.getActiveOffsetX(), editor.getActiveOffsetY(), mirror);

        if (!key.equals(this.previewKey))
        {
            this.updateBrushMask(editor, brush, pixel, mirror);
            this.previewKey = key;
        }

        ShaderProgram shader = BBSShaders.getTextureModelBrush();
        shader.addSampler("BrushMask", this.brushMask.id);
        shader.addSampler("SurfaceDepth", this.surface.textures.get(1).id);
        shader.getUniform("TextureSize").set((float) this.textureWidth, (float) this.textureHeight);
        shader.getUniform("BrushOrigin").set((float) this.brushX, (float) this.brushY);
        shader.getUniform("BrushColor").set(color.r, color.g, color.b, color.a);
        draw.accept(shader);
        this.mirrorPreview.render(shader, draw);
    }

    private void updateBrushMask(UITextureEditor editor, TextureBrush brush, Vector2i pixel, MirrorBrush mirror)
    {
        int left = brush.getLeft();
        int right = brush.getRight();
        this.brushX = Math.max(0, pixel.x - left);
        this.brushY = Math.max(0, pixel.y - left);
        int width = Math.min(this.textureWidth, pixel.x + right + 1) - this.brushX;
        int height = Math.min(this.textureHeight, pixel.y + right + 1) - this.brushY;

        if (mirror != null)
        {
            this.collectBrush(editor, brush, pixel.x, pixel.y, mirror, true, true);
        }
        else
        {
            this.brushStrengths.clear();
        }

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
                float strength = mirror == null ? this.getPreviewStrength(editor, brush, this.brushX + x, this.brushY + y, pixel) : this.brushStrengths.getOrDefault((this.brushY + y) * this.textureWidth + this.brushX + x, 0F);
                strength = strength > 0F ? Math.max(1F / 255F, strength) : 0F;
                this.brushPixels.setColor(x, y, color.set(strength, strength, strength, 1F));

                if (mirror != null)
                {
                    this.brushStrengths.remove((this.brushY + y) * this.textureWidth + this.brushX + x);
                }
            }
        }

        if (this.brushMask == null)
        {
            this.brushMask = texture(TextureFormat.RGBA_U8, width, height);
        }

        this.brushMask.bind();
        this.brushPixels.rewindBuffer();
        this.brushMask.updateTexture(this.brushPixels);
        this.mirrorPreview.update(this.brushStrengths, this.textureWidth);
    }

    private float getPreviewStrength(UITextureEditor editor, TextureBrush brush, int x, int y, Vector2i center)
    {
        return editor.canPreviewPixel(x, y) ? brush.getStrengthAt(x, y, center.x, center.y) : 0F;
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

        NativeBuffers.memFree(this.samples);
        this.samples = null;
        this.mirrorPreview.delete();
        this.painted.clear();
        this.mirrored.clear();
        this.brushStrengths.clear();
        this.invalidatePreview();
        this.resetStroke();
    }

    @Desugar
    public record MirrorBrush(ModelPaintMirror.Face face, int tileX, int tileY)
    {}

    @Desugar
    private record MirrorStamp(int x, int y, MirrorBrush mirror)
    {}

    @Desugar
    private record BrushPreviewKey(UITextureEditor editor, Pixels pixels, long revision, int x, int y, int size, float softness, TextureStrokeShape shape, boolean alphaLock, boolean editing, int offsetX, int offsetY, MirrorBrush mirror)
    {

        @Override
        public boolean equals(Object object)
        {
            if (this == object)
            {
                return true;
            }

            if (!(object instanceof BrushPreviewKey))
            {
                return false;
            }

            BrushPreviewKey other = (BrushPreviewKey) object;

            return Objects.equals(this.editor, other.editor)
                && Objects.equals(this.pixels, other.pixels)
                && this.revision == other.revision
                && this.x == other.x
                && this.y == other.y
                && this.size == other.size
                && Float.compare(this.softness, other.softness) == 0
                && Objects.equals(this.shape, other.shape)
                && this.alphaLock == other.alphaLock
                && this.editing == other.editing
                && this.offsetX == other.offsetX
                && this.offsetY == other.offsetY
                && Objects.equals(this.mirror, other.mirror);
        }
    }

    @Desugar
    private record StrokeHit(int x, int y, int tileX, int tileY, float primitive, float draw, ModelPaintMirror.Face face)
    {
        public boolean connects(StrokeHit other)
        {
            return this.primitive == other.primitive && this.draw == other.draw && this.tileX == other.tileX && this.tileY == other.tileY;
        }

        @Override
        public boolean equals(Object object)
        {
            if (this == object)
            {
                return true;
            }

            if (!(object instanceof StrokeHit))
            {
                return false;
            }

            StrokeHit other = (StrokeHit) object;

            return this.x == other.x
                && this.y == other.y
                && this.tileX == other.tileX
                && this.tileY == other.tileY
                && Float.compare(this.primitive, other.primitive) == 0
                && Float.compare(this.draw, other.draw) == 0
                && Objects.equals(this.face, other.face);
        }
    }

    private static class MirrorPreview
    {
        private Texture mask;
        private Pixels pixels;
        private int x;
        private int y;
        private boolean active;

        public void update(Map<Integer, Float> strengths, int textureWidth)
        {
            this.active = !strengths.isEmpty();

            if (!this.active)
            {
                return;
            }

            this.x = Integer.MAX_VALUE;
            this.y = Integer.MAX_VALUE;
            int endX = 0;
            int endY = 0;

            for (int index : strengths.keySet())
            {
                int x = index % textureWidth;
                int y = index / textureWidth;

                this.x = Math.min(this.x, x);
                this.y = Math.min(this.y, y);
                endX = Math.max(endX, x + 1);
                endY = Math.max(endY, y + 1);
            }

            int width = endX - this.x;
            int height = endY - this.y;

            if (this.pixels == null || this.pixels.width != width || this.pixels.height != height)
            {
                if (this.pixels != null)
                {
                    this.pixels.delete();
                }

                this.pixels = Pixels.fromSize(width, height);
            }

            Color color = new Color();

            for (int y = 0; y < height; y++)
            {
                for (int x = 0; x < width; x++)
                {
                    float strength = strengths.getOrDefault((this.y + y) * textureWidth + this.x + x, 0F);

                    strength = strength > 0F ? Math.max(1F / 255F, strength) : 0F;
                    this.pixels.setColor(x, y, color.set(strength, strength, strength, 1F));
                }
            }

            if (this.mask == null)
            {
                this.mask = texture(TextureFormat.RGBA_U8, width, height);
            }

            this.mask.bind();
            this.pixels.rewindBuffer();
            this.mask.updateTexture(this.pixels);
        }

        public void render(ShaderProgram shader, Consumer<ShaderProgram> draw)
        {
            if (this.active)
            {
                shader.addSampler("BrushMask", this.mask.id);
                shader.getUniform("BrushOrigin").set((float) this.x, (float) this.y);
                draw.accept(shader);
            }
        }

        public void delete()
        {
            if (this.mask != null)
            {
                this.mask.delete();
                this.mask = null;
            }

            if (this.pixels != null)
            {
                this.pixels.delete();
                this.pixels = null;
            }

            this.active = false;
        }
    }
}
