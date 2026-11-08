package mchorse.bbs_mod.fonts;

import org.lwjgl.stb.STBTTFontinfo;
import org.lwjgl.stb.STBTTVertex;
import org.lwjgl.stb.STBTruetype;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;

/**
 * Signed distance field of one glyph, built from its outline.
 *
 * <p>stb_truetype's own SDF skips cubic curves, and CFF fonts (most .otf files) are made of
 * nothing else. Curves are flattened to lines here, so both outline types work.</p>
 */
public class GlyphSDF
{
    /** Longest line, in pixels, that a curve is split into. */
    private static final float CURVE_STEP = 1.5F;
    private static final int MAX_CURVE_STEPS = 64;

    /** Off-heap, freed by {@link #delete()}. */
    public final ByteBuffer pixels;
    public final int width;
    public final int height;

    /** Offset of the bitmap's top left corner from the pen position on the baseline. */
    public final int x;
    public final int y;

    /**
     * Returns null for a glyph without an outline (a space).
     */
    public static GlyphSDF generate(STBTTFontinfo info, int glyph, float scale, int spread, int onEdge)
    {
        int x0;
        int y0;
        int x1;
        int y1;

        try (MemoryStack stack = MemoryStack.stackPush())
        {
            IntBuffer bx0 = stack.mallocInt(1);
            IntBuffer by0 = stack.mallocInt(1);
            IntBuffer bx1 = stack.mallocInt(1);
            IntBuffer by1 = stack.mallocInt(1);

            STBTruetype.stbtt_GetGlyphBitmapBox(info, glyph, scale, scale, bx0, by0, bx1, by1);

            x0 = bx0.get(0);
            y0 = by0.get(0);
            x1 = bx1.get(0);
            y1 = by1.get(0);
        }

        if (x1 <= x0 || y1 <= y0)
        {
            return null;
        }

        Segments segments = flatten(info, glyph, scale);

        if (segments.size == 0)
        {
            return null;
        }

        int width = x1 - x0 + spread * 2;
        int height = y1 - y0 + spread * 2;
        int left = x0 - spread;
        int top = y0 - spread;
        float distanceScale = (float) onEdge / spread;
        float[] crossings = new float[segments.size];
        int[] directions = new int[segments.size];
        ByteBuffer pixels = MemoryUtil.memAlloc(width * height);

        for (int y = 0; y < height; y++)
        {
            float sy = top + y + 0.5F;
            int count = 0;

            for (int i = 0; i < segments.size; i++)
            {
                int o = i * 4;
                float ay = segments.data[o + 1];
                float by = segments.data[o + 3];

                if ((ay <= sy && by > sy) || (by <= sy && ay > sy))
                {
                    float ax = segments.data[o];
                    float bx = segments.data[o + 2];
                    float crossing = ax + (sy - ay) / (by - ay) * (bx - ax);
                    int direction = by > ay ? 1 : -1;
                    int j = count++;

                    while (j > 0 && crossings[j - 1] > crossing)
                    {
                        crossings[j] = crossings[j - 1];
                        directions[j] = directions[j - 1];
                        j -= 1;
                    }

                    crossings[j] = crossing;
                    directions[j] = direction;
                }
            }

            /* Nonzero winding of a ray cast to the right: start with every crossing, drop the ones left behind */
            int winding = 0;
            int next = 0;

            for (int i = 0; i < count; i++)
            {
                winding += directions[i];
            }

            for (int x = 0; x < width; x++)
            {
                float sx = left + x + 0.5F;

                while (next < count && crossings[next] <= sx)
                {
                    winding -= directions[next];
                    next += 1;
                }

                float distance = (float) Math.sqrt(getDistanceSq(segments, sx, sy, spread + 1));
                float value = onEdge + (winding != 0 ? distance : -distance) * distanceScale;

                pixels.put(y * width + x, (byte) Math.max(0, Math.min(255, Math.round(value))));
            }
        }

        return new GlyphSDF(pixels, width, height, left, top);
    }

    private static float getDistanceSq(Segments segments, float px, float py, float limit)
    {
        float best = limit * limit;

        for (int i = 0; i < segments.size; i++)
        {
            int o = i * 4;
            float ax = segments.data[o];
            float ay = segments.data[o + 1];
            float bx = segments.data[o + 2];
            float by = segments.data[o + 3];

            if (
                Math.min(ax, bx) - px > limit ||
                px - Math.max(ax, bx) > limit ||
                Math.min(ay, by) - py > limit ||
                py - Math.max(ay, by) > limit
            ) {
                continue;
            }

            float dx = bx - ax;
            float dy = by - ay;
            float length = dx * dx + dy * dy;
            float t = length > 0F ? ((px - ax) * dx + (py - ay) * dy) / length : 0F;

            t = Math.max(0F, Math.min(1F, t));

            float qx = ax + dx * t - px;
            float qy = ay + dy * t - py;

            best = Math.min(best, qx * qx + qy * qy);
        }

        return best;
    }

    /**
     * Outline in bitmap pixels with Y pointing down, as one closed polyline per contour.
     */
    private static Segments flatten(STBTTFontinfo info, int glyph, float scale)
    {
        Segments segments = new Segments();
        STBTTVertex.Buffer shape = STBTruetype.stbtt_GetGlyphShape(info, glyph);

        if (shape == null)
        {
            return segments;
        }

        try
        {
            float px = 0F;
            float py = 0F;
            float startX = 0F;
            float startY = 0F;
            boolean open = false;

            for (int i = 0; i < shape.remaining(); i++)
            {
                STBTTVertex vertex = shape.get(i);
                float x = vertex.x() * scale;
                float y = -vertex.y() * scale;
                byte type = vertex.type();

                if (type == STBTruetype.STBTT_vmove)
                {
                    if (open)
                    {
                        segments.add(px, py, startX, startY);
                    }

                    startX = x;
                    startY = y;
                    open = true;
                }
                else if (type == STBTruetype.STBTT_vline)
                {
                    segments.add(px, py, x, y);
                }
                else if (type == STBTruetype.STBTT_vcurve)
                {
                    segments.addQuadratic(px, py, vertex.cx() * scale, -vertex.cy() * scale, x, y);
                }
                else if (type == STBTruetype.STBTT_vcubic)
                {
                    segments.addCubic(px, py, vertex.cx() * scale, -vertex.cy() * scale, vertex.cx1() * scale, -vertex.cy1() * scale, x, y);
                }

                px = x;
                py = y;
            }

            if (open)
            {
                segments.add(px, py, startX, startY);
            }
        }
        finally
        {
            STBTruetype.stbtt_FreeShape(info, shape);
        }

        return segments;
    }

    private static int getSteps(float length)
    {
        return Math.max(1, Math.min(MAX_CURVE_STEPS, (int) Math.ceil(length / CURVE_STEP)));
    }

    private GlyphSDF(ByteBuffer pixels, int width, int height, int x, int y)
    {
        this.pixels = pixels;
        this.width = width;
        this.height = height;
        this.x = x;
        this.y = y;
    }

    public void delete()
    {
        MemoryUtil.memFree(this.pixels);
    }

    private static class Segments
    {
        public float[] data = new float[64];
        public int size;

        public void add(float ax, float ay, float bx, float by)
        {
            if (ax == bx && ay == by)
            {
                return;
            }

            if ((this.size + 1) * 4 > this.data.length)
            {
                float[] data = new float[this.data.length * 2];

                System.arraycopy(this.data, 0, data, 0, this.size * 4);
                this.data = data;
            }

            int o = this.size * 4;

            this.data[o] = ax;
            this.data[o + 1] = ay;
            this.data[o + 2] = bx;
            this.data[o + 3] = by;
            this.size += 1;
        }

        public void addQuadratic(float ax, float ay, float cx, float cy, float bx, float by)
        {
            int steps = getSteps((float) (Math.hypot(cx - ax, cy - ay) + Math.hypot(bx - cx, by - cy)));
            float px = ax;
            float py = ay;

            for (int i = 1; i <= steps; i++)
            {
                float t = i / (float) steps;
                float u = 1F - t;
                float x = u * u * ax + 2F * u * t * cx + t * t * bx;
                float y = u * u * ay + 2F * u * t * cy + t * t * by;

                this.add(px, py, x, y);

                px = x;
                py = y;
            }
        }

        public void addCubic(float ax, float ay, float c1x, float c1y, float c2x, float c2y, float bx, float by)
        {
            int steps = getSteps((float) (Math.hypot(c1x - ax, c1y - ay) + Math.hypot(c2x - c1x, c2y - c1y) + Math.hypot(bx - c2x, by - c2y)));
            float px = ax;
            float py = ay;

            for (int i = 1; i <= steps; i++)
            {
                float t = i / (float) steps;
                float u = 1F - t;
                float x = u * u * u * ax + 3F * u * u * t * c1x + 3F * u * t * t * c2x + t * t * t * bx;
                float y = u * u * u * ay + 3F * u * u * t * c1y + 3F * u * t * t * c2y + t * t * t * by;

                this.add(px, py, x, y);

                px = x;
                py = y;
            }
        }
    }
}
