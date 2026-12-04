package mchorse.bbs_mod.audio;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.texture.TextureFilter;
import mchorse.bbs_mod.graphics.texture.TextureWrap;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.resources.Pixels;

import java.util.ArrayList;
import java.util.List;

public class Waveform
{
    private static final int EDITOR_PEAK_RATE = 1000;
    private static final int EDITOR_PEAK_MAX = 500000;

    public float[] average;
    public float[] maximum;

    private List<Texture> sprites = new ArrayList<>();
    private int w;
    private int h;
    private int pixelsPerSecond;
    private float duration;
    private final float[] range = new float[2];

    public void generate(Wave data, ColorCodes colorCodes, int pixelsPerSecond, int height)
    {
        if (data.getBytesPerSample() != 2)
        {
            throw new IllegalStateException("Waveform generation doesn't support non 16-bit audio data!");
        }

        this.populate(data, pixelsPerSecond, height);
        this.render(colorCodes);
    }

    public void render(ColorCodes colorCodes)
    {
        this.delete();

        int maxTextureSize = RenderSystem.maxSupportedTextureSize() / 2;
        int count = (int) Math.ceil(this.w / (double) maxTextureSize);
        int offset = 0;
        float time = 0;
        ColorCode code = colorCodes == null ? null : colorCodes.at(time);
        Color tmp = new Color();

        for (int t = 0; t < count; t++)
        {
            Texture texture = new Texture();
            int width = Math.min(this.w - offset, maxTextureSize);

            Pixels pixels = Pixels.fromSize(width, this.h);

            for (int i = offset, j = 0, c = Math.min(offset + width, this.average.length); i < c; i++, j++)
            {
                float average = this.average[i];
                float maximum = this.maximum[i];

                int maxHeight = (int) (maximum * this.h);
                int avgHeight = (int) (average * (this.h - 1)) + 1;

                int color = Colors.WHITE;
                boolean background = false;

                if (code != null && !code.isInside(time)) code = null;
                if (code == null && colorCodes != null) code = colorCodes.at(time);
                if (code != null)
                {
                    color = Colors.setA(code.color, 1F);
                    background = true;
                }

                if (avgHeight > 0)
                {
                    if (background)
                    {
                        tmp.set(color);

                        for (int k = 0; k < this.h; k++)
                        {
                            tmp.a = 0.125F + 0.25F * (k / (float) this.h);

                            pixels.setColor(j, k, tmp);
                        }
                    }

                    pixels.drawRect(j, this.h / 2 - maxHeight / 2, 1, maxHeight, color);
                    pixels.drawRect(j, this.h / 2 - avgHeight / 2, 1, avgHeight, Colors.mulRGB(color, 0.8F));
                }

                time += 1 / (float) this.pixelsPerSecond;
            }

            pixels.rewindBuffer();

            texture.bind();
            texture.uploadTexture(pixels);
            texture.setFilter(TextureFilter.NEAREST);
            texture.setWrapS(TextureWrap.CLAMP_TO_BORDER);
            texture.unbind();

            this.sprites.add(texture);

            offset += maxTextureSize;
        }
    }

    public void populateEditor(Wave data, int height)
    {
        float duration = data.getDuration();
        int rate = EDITOR_PEAK_RATE;

        if (duration > 0F && duration * rate > EDITOR_PEAK_MAX)
        {
            rate = Math.max(20, (int) (EDITOR_PEAK_MAX / duration));
        }

        this.populate(data, rate, height);
    }

    public void renderView(Batcher2D batcher, Wave wave, int color, int x, int y, int w, int h, float startTime, float endTime)
    {
        if (w <= 0 || h <= 0 || this.average == null || this.w <= 0 || endTime <= startTime)
        {
            return;
        }

        int mid = y + h / 2;
        int avgColor = Colors.mulRGB(color, 0.8F);
        float dt = (endTime - startTime) / w;
        float bin = this.pixelsPerSecond > 0 ? 1F / this.pixelsPerSecond : dt;

        for (int i = 0; i < w; i++)
        {
            float t0 = startTime + i * dt;
            float t1 = t0 + dt;

            if (t1 <= 0F || t0 >= this.duration)
            {
                continue;
            }

            t0 = Math.max(0F, t0);
            t1 = Math.min(this.duration, t1);

            if (wave != null && dt <= bin * 2F)
            {
                this.sampleWave(wave, t0, t1, this.range);
            }
            else
            {
                this.samplePeaks(t0, t1, this.range);
            }

            int maxHeight = (int) (this.range[1] * h);
            int avgHeight = (int) (this.range[0] * (h - 1)) + 1;
            int cx = x + i;

            if (maxHeight > 0)
            {
                batcher.box(cx, mid - maxHeight / 2, cx + 1, mid + maxHeight / 2 + 1, color);
            }

            if (avgHeight > 0)
            {
                batcher.box(cx, mid - avgHeight / 2, cx + 1, mid + avgHeight / 2 + 1, avgColor);
            }
        }
    }

    private void samplePeaks(float t0, float t1, float[] out)
    {
        int b0 = Math.max(0, (int) (t0 * this.pixelsPerSecond));
        int b1 = Math.min(this.w, (int) Math.ceil(t1 * this.pixelsPerSecond));

        if (b1 <= b0)
        {
            b0 = Math.min(b0, this.w - 1);
            b1 = b0 + 1;
        }

        float average = 0F;
        float maximum = 0F;
        int count = 0;

        for (int i = b0; i < b1; i++)
        {
            average += this.average[i];
            maximum = Math.max(maximum, this.maximum[i]);
            count++;
        }

        out[0] = count > 0 ? average / count : 0F;
        out[1] = maximum;
    }

    private void sampleWave(Wave data, float t0, float t1, float[] out)
    {
        int frame = data.numChannels * data.getBytesPerSample();
        int start = (int) (t0 * data.sampleRate) * frame;
        int end = (int) Math.ceil(t1 * data.sampleRate) * frame;

        start = Math.max(0, Math.min(start, data.data.length));
        end = Math.max(0, Math.min(end, data.data.length));

        if (end <= start + 1)
        {
            end = Math.min(data.data.length, start + frame);
        }

        float average = 0F;
        float maximum = 0F;
        int count = 0;
        int step = 2 * data.numChannels;

        for (int j = start; j + 1 < end; j += step)
        {
            byte a = data.data[j];
            byte b = data.data[j + 1];
            float sample = a + (b << 8);

            maximum = Math.max(maximum, Math.abs(sample));
            average += Math.abs(sample);
            count++;
        }

        if (count == 0)
        {
            out[0] = 0F;
            out[1] = 0F;

            return;
        }

        out[0] = average / count / (0xffff / 2);
        out[1] = maximum / (0xffff / 2);
    }

    public void populate(Wave data, int pixelsPerSecond, int height)
    {
        this.pixelsPerSecond = pixelsPerSecond;
        this.w = (int) (data.getDuration() * pixelsPerSecond);
        this.h = height;
        this.average = new float[this.w];
        this.maximum = new float[this.w];

        int frame = data.numChannels * data.getBytesPerSample();
        int step = 2 * data.numChannels;

        for (int i = 0; i < this.w; i ++)
        {
            /* Bounds come from the column's time, not from a fixed per-column sample count:
             * truncating sampleRate / pixelsPerSecond (e.g. 44100 / 1000) made peaks drift */
            long start = (long) i * data.sampleRate / pixelsPerSecond * frame;
            long end = Math.min((long) (i + 1) * data.sampleRate / pixelsPerSecond * frame, data.data.length);
            int count = 0;
            float average = 0;
            float maximum = 0;

            for (int j = (int) start; j + 1 < end; j += step)
            {
                byte a = data.data[j];
                byte b = data.data[j + 1];
                float sample = a + (b << 8);

                maximum = Math.max(maximum, Math.abs(sample));
                average += Math.abs(sample);
                count++;
            }

            average = count > 0 ? average / count : 0F;
            average /= 0xffff / 2;
            maximum /= 0xffff / 2;

            this.average[i] = average;
            this.maximum[i] = maximum;
        }

        this.duration = data.getDuration();
    }

    public void delete()
    {
        for (Texture sprite : this.sprites)
        {
            sprite.delete();
        }

        this.sprites.clear();
    }

    public boolean isCreated()
    {
        return !this.sprites.isEmpty();
    }

    public int getPixelsPerSecond()
    {
        return this.pixelsPerSecond;
    }

    public int getWidth()
    {
        return this.w;
    }

    public int getHeight()
    {
        return this.h;
    }

    public float getDuration()
    {
        return this.duration;
    }

    public List<Texture> getSprites()
    {
        return this.sprites;
    }

    /**
     * Draw the waveform out of multiple sprites of desired cropped region
     */
    public void render(Batcher2D batcher, int color, int x, int y, int w, int h, float startTime, float endTime)
    {
        float pixelsPerSecond = w / (endTime - startTime);
        float xOffset = x - (startTime * pixelsPerSecond);
        float timeOffset = 0F;

        batcher.clip(x, y, w, h, 0, 0);

        for (Texture sprite : this.sprites)
        {
            float duration = sprite.width / (float) this.pixelsPerSecond;
            float timeEnd = timeOffset + duration;

            float spriteW = duration * pixelsPerSecond;
            float u1 = 0F;
            float u2 = sprite.width;

            if (timeOffset >= endTime)
            {
                break;
            }

            batcher.texturedBox(sprite, color, xOffset, y, spriteW, h, u1, 0, u2, sprite.height, sprite.width, sprite.height);

            timeOffset = timeEnd;
            xOffset += spriteW;
        }

        batcher.unclip(0, 0);
    }
}