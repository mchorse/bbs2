package mchorse.bbs_mod.ui.dashboard.textures;

import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.texture.TextureFilter;
import mchorse.bbs_mod.graphics.texture.TextureWrap;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.resources.Pixels;
import mchorse.bbs_mod.graphics.shaders.Uniform;
import mchorse.bbs_mod.graphics.shaders.ShaderProgram;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Pixel selection of a texture document, stored as a list of rectangles in document space,
 * plus an optional in-progress preview mask that a selection gesture is building.
 */
public class TextureSelection
{
    private int w;
    private int h;
    private List<Rect> rects = new ArrayList<>();
    private boolean[][] preview;
    private boolean previewSubtract;
    private long revision;

    private Texture maskTexture;
    private Pixels maskPixels;
    private boolean dirty = true;

    public long getRevision()
    {
        return this.revision;
    }

    public void resize(int w, int h)
    {
        if (this.w != w || this.h != h)
        {
            this.w = w;
            this.h = h;
            this.rects.clear();
            this.preview = null;
            this.invalidate();
        }
    }

    public boolean isEmpty()
    {
        return this.rects.isEmpty();
    }

    public boolean isVisible()
    {
        return !this.rects.isEmpty() || this.preview != null;
    }

    /**
     * Whether the document pixel is editable: everything is inside an empty selection.
     */
    public boolean isInside(int x, int y)
    {
        if (this.rects.isEmpty())
        {
            return true;
        }

        for (Rect rect : this.rects)
        {
            if (rect.isInside(x, y))
            {
                return true;
            }
        }

        return false;
    }

    public void clear()
    {
        if (this.isVisible())
        {
            this.rects.clear();
            this.preview = null;
            this.invalidate();
        }
    }

    public boolean[][] createMask()
    {
        return new boolean[this.w][this.h];
    }

    public boolean[][] toMask()
    {
        boolean[][] mask = this.createMask();

        for (Rect rect : this.rects)
        {
            for (int x = Math.max(0, rect.x1); x <= Math.min(this.w - 1, rect.x2); x++)
            {
                for (int y = Math.max(0, rect.y1); y <= Math.min(this.h - 1, rect.y2); y++)
                {
                    mask[x][y] = true;
                }
            }
        }

        return mask;
    }

    public State save()
    {
        return new State(this.w, this.h, this.rects);
    }

    public void restore(State state)
    {
        this.w = state.w;
        this.h = state.h;
        this.rects = state.copyRects();
        this.preview = null;
        this.invalidate();
    }

    public void set(boolean[][] mask)
    {
        this.rects = this.buildRects(mask);
        this.invalidate();
    }

    public void invert()
    {
        boolean[][] mask = this.toMask();

        for (int x = 0; x < this.w; x++)
        {
            for (int y = 0; y < this.h; y++)
            {
                mask[x][y] = !mask[x][y];
            }
        }

        this.set(mask);
    }

    public void apply(boolean[][] mask, boolean subtract)
    {
        boolean[][] merged = this.toMask();

        this.merge(merged, mask, !subtract);
        this.set(merged);
    }

    public void setPreview(boolean[][] mask, boolean subtract)
    {
        this.preview = mask;
        this.previewSubtract = subtract;
        this.invalidate();
    }

    private void merge(boolean[][] mask, boolean[][] other, boolean selected)
    {
        if (other == null)
        {
            return;
        }

        for (int x = 0; x < this.w; x++)
        {
            for (int y = 0; y < this.h; y++)
            {
                if (other[x][y])
                {
                    mask[x][y] = selected;
                }
            }
        }
    }

    private List<Rect> buildRects(boolean[][] mask)
    {
        List<Rect> result = new ArrayList<>();
        List<Rect> active = new ArrayList<>();

        for (int y = 0; y < this.h; y++)
        {
            List<Rect> next = new ArrayList<>();
            List<int[]> spans = new ArrayList<>();

            for (int x = 0; x < this.w; x++)
            {
                if (!mask[x][y])
                {
                    continue;
                }

                int start = x;

                while (x + 1 < this.w && mask[x + 1][y])
                {
                    x++;
                }

                spans.add(new int[] {start, x});
            }

            boolean[] used = new boolean[spans.size()];

            for (Rect rect : active)
            {
                int match = -1;

                for (int i = 0; i < spans.size(); i++)
                {
                    int[] span = spans.get(i);

                    if (!used[i] && rect.x1 == span[0] && rect.x2 == span[1])
                    {
                        match = i;
                        break;
                    }
                }

                if (match >= 0)
                {
                    rect.y2 = y;
                    next.add(rect);
                    used[match] = true;
                }
                else
                {
                    result.add(rect);
                }
            }

            for (int i = 0; i < spans.size(); i++)
            {
                if (!used[i])
                {
                    int[] span = spans.get(i);

                    next.add(new Rect(span[0], y, span[1], y));
                }
            }

            active = next;
        }

        result.addAll(active);

        return result;
    }

    private void invalidate()
    {
        this.dirty = true;
        this.revision++;
    }

    /**
     * Rebuild the GPU mask from the selection and the preview: white where selected, transparent
     * elsewhere. Runs only when the selection changed; the render just samples this texture.
     */
    private void updateTexture()
    {
        boolean[][] mask = this.toMask();

        this.merge(mask, this.preview, !this.previewSubtract);

        if (this.maskPixels == null || this.maskPixels.width != this.w || this.maskPixels.height != this.h)
        {
            if (this.maskPixels != null)
            {
                this.maskPixels.delete();
            }

            this.maskPixels = Pixels.fromSize(this.w, this.h);
        }

        Color color = new Color();

        for (int x = 0; x < this.w; x++)
        {
            for (int y = 0; y < this.h; y++)
            {
                float value = mask[x][y] ? 1F : 0F;

                color.set(value, value, value, value);
                this.maskPixels.setColor(x, y, color);
            }
        }

        if (this.maskTexture == null)
        {
            this.maskTexture = new Texture();
            this.maskTexture.bind();
            this.maskTexture.setFilter(TextureFilter.NEAREST);
            this.maskTexture.setWrap(TextureWrap.CLAMP_TO_EDGE);
        }

        this.maskPixels.rewindBuffer();
        this.maskTexture.bind();
        this.maskTexture.updateTexture(this.maskPixels);
    }

    /**
     * Draw the selection outline over the document area by sampling the mask texture in the
     * {@code selection} shader, which marks border texels with an animated marching-ants pattern.
     */
    public void render(UIContext context, int x, int y, int w, int h)
    {
        if (this.dirty)
        {
            this.updateTexture();
            this.dirty = false;
        }

        ShaderProgram shader = BBSShaders.getSelectionProgram();

        if (shader == null || this.maskTexture == null)
        {
            return;
        }

        Uniform phase = shader.getUniform("Phase");

        if (phase != null)
        {
            /* Only the parity matters for the marching ants, so toggle 0/1 (avoids float precision
             * loss from feeding a huge millisecond count into the shader). */
            phase.set((float) ((System.currentTimeMillis() / 150L) % 2L));
        }

        Uniform scale = shader.getUniform("Scale");

        if (scale != null)
        {
            /* Screen pixels per document pixel, so the shader can keep the outline a constant
             * on-screen size regardless of canvas size / zoom. */
            scale.set(w / (float) this.maskTexture.width);
        }

        context.batcher.texturedBox(
            () -> shader, this.maskTexture.id, Colors.WHITE,
            x, y, w, h,
            0, 0, this.maskTexture.width, this.maskTexture.height,
            this.maskTexture.width, this.maskTexture.height
        );
    }

    public void delete()
    {
        if (this.maskTexture != null)
        {
            this.maskTexture.delete();
            this.maskTexture = null;
        }

        if (this.maskPixels != null)
        {
            this.maskPixels.delete();
            this.maskPixels = null;
        }

        this.dirty = true;
    }

    private static class Rect
    {
        public int x1;
        public int y1;
        public int x2;
        public int y2;

        public Rect(int x1, int y1, int x2, int y2)
        {
            this.x1 = x1;
            this.y1 = y1;
            this.x2 = x2;
            this.y2 = y2;
        }

        public boolean isInside(int x, int y)
        {
            return x >= this.x1 && x <= this.x2 && y >= this.y1 && y <= this.y2;
        }

        public Rect copy()
        {
            return new Rect(this.x1, this.y1, this.x2, this.y2);
        }

        @Override
        public boolean equals(Object obj)
        {
            return obj instanceof Rect rect
                && this.x1 == rect.x1
                && this.y1 == rect.y1
                && this.x2 == rect.x2
                && this.y2 == rect.y2;
        }

        @Override
        public int hashCode()
        {
            return Objects.hash(this.x1, this.y1, this.x2, this.y2);
        }
    }

    public static class State
    {
        private final int w;
        private final int h;
        private final List<Rect> rects;

        private State(int w, int h, List<Rect> rects)
        {
            this.w = w;
            this.h = h;
            this.rects = new ArrayList<>();

            for (Rect rect : rects)
            {
                this.rects.add(rect.copy());
            }
        }

        private List<Rect> copyRects()
        {
            List<Rect> rects = new ArrayList<>();

            for (Rect rect : this.rects)
            {
                rects.add(rect.copy());
            }

            return rects;
        }

        @Override
        public boolean equals(Object obj)
        {
            return obj instanceof State state
                && this.w == state.w
                && this.h == state.h
                && this.rects.equals(state.rects);
        }

        @Override
        public int hashCode()
        {
            return Objects.hash(this.w, this.h, this.rects);
        }
    }
}
