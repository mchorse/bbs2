package mchorse.bbs_mod.ui.film.clips.renderer;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexFormat;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.clips.ClipFactoryData;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.UIClips;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Envelope;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.interps.Interpolation;
import mchorse.bbs_mod.utils.interps.Lerps;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import org.joml.Matrix4f;
import org.joml.Vector2f;

public class UIClipRenderer <T extends Clip> implements IUIClipRenderer<T>
{
    private static final Color ENVELOPE_COLOR = new Color(0, 0, 0, 0.25F);

    private static Vector2f vector = new Vector2f();
    private static Vector2f previous = new Vector2f();

    @Override
    public void renderClip(UIContext context, UIClips clips, T clip, Area area, boolean selected, boolean current)
    {
        int y = area.y;
        int h = area.h;

        int left = area.x;
        int right = area.ex();

        if (current)
        {
            int color = BBSSettings.primaryColor.get();

            context.batcher.dropShadow(left + 2, y + 2, right - 2, y + h - 2, 8, Colors.A75 + color, color);
        }

        ClipFactoryData data = clips.getFactory().getData(clip);
        int color = Colors.A100 | data.color;

        if (clip.enabled.get())
        {
            this.renderBackground(context, color, clip, area, selected, current);
        }
        else
        {
            context.batcher.iconArea(Icons.DISABLED, color, left, y, (right - left), h);
        }

        context.batcher.outline(left, y, right, y + h, selected ? Colors.WHITE : Colors.A50);

        if (right - left > 10 && clip.envelope.enabled.get())
        {
            this.renderEnvelope(context, clip.envelope, clip.duration.get(), left + 1, y + 1, right - 1, y + h - 1);
        }

        FontRenderer font = context.batcher.getFont();
        String label = font.limitToWidth(clips.getClipDisplayName(clip), right - 6 - left);

        boolean alignTop = h >= 28;
        int labelY = alignTop ? y + 3 : y + (h - font.getHeight()) / 2;
        float iconAnchorY = alignTop ? 0F : 0.5F;
        int iconY = alignTop ? y + 3 : y + h / 2;

        if (right - left >= 20)
        {
            context.batcher.icon(data.icon, Colors.mulA(Colors.mulRGB(Colors.WHITE, 0.75F), 0.5F), right - 2, iconY, 1F, iconAnchorY);
        }

        if (!label.isEmpty())
        {
            context.batcher.textShadow(label, left + 5, labelY);
        }
    }

    protected void renderBackground(UIContext context, int color, T clip, Area area, boolean selected, boolean current)
    {
        context.batcher.box(area.x, area.y, area.ex(), area.ey(), color);
    }

    private void renderEnvelope(UIContext context, Envelope envelope, int duration, int x1, int y1, int x2, int y2)
    {
        BufferBuilder builder = context.batcher.beginColorBatch(VertexFormat.Mode.TRIANGLES);
        Matrix4f matrix = context.batcher.getMatrix();

        if (envelope.mode.get() == Envelope.MODE_FACTOR)
        {
            if (envelope.factor.isAnimated())
            {
                this.renderEnvelopesKeyframes(builder, matrix, envelope.factor.getTrack(), duration, x1, y1, x2, y2);
            }
        }
        else
        {
            this.renderSimpleEnvelope(builder, matrix, envelope, duration, x1, y1, x2, y2);
        }

        context.batcher.flushColorBatch(builder);
    }

    private void renderEnvelopesKeyframes(BufferBuilder builder, Matrix4f matrix, KeyframeChannel<Double> channel, int duration, int x1, int y1, int x2, int y2)
    {
        Keyframe<Double> prevKeyframe = null;
        int c = ENVELOPE_COLOR.getARGBColor();

        for (Keyframe<Double> keyframe : channel.getKeyframes())
        {
            if (prevKeyframe != null)
            {
                int tick = (int) keyframe.getTick();
                int prevTick = (int) prevKeyframe.getTick();
                float value = keyframe.getValue().floatValue();
                float prevValue = prevKeyframe.getValue().floatValue();
                Interpolation interp = prevKeyframe.getInterpolation();

                int steps = (int) MathUtils.clamp((this.getX(tick, duration, x1, x2) - this.getX(prevTick, duration, x1, x2)) / 4, 4, 128);

                for (int i = 0; i < steps; i++)
                {
                    float a1 = i / (float) steps;
                    float a2 = (i + 1) / (float) steps;

                    float t1 = Lerps.lerp(prevTick, tick, a1);
                    float t2 = Lerps.lerp(prevTick, tick, a2);
                    float v1 = interp.interpolate(prevValue, value, a1);
                    float v2 = interp.interpolate(prevValue, value, a2);
                    Vector2f prevPoint = this.calculateEnvelopePoint(previous, t1, v1, duration, x1, y1, x2, y2);
                    Vector2f nextPoint = this.calculateEnvelopePoint(vector, t2, v2, duration, x1, y1, x2, y2);

                    this.renderEnvelopeSegment(builder, matrix, prevPoint, nextPoint, y2, c);
                }
            }

            prevKeyframe = keyframe;
        }

        /* Finish the end */
        if (prevKeyframe != null && prevKeyframe.getTick() < duration)
        {
            Vector2f point = this.calculateEnvelopePoint(vector, (int) prevKeyframe.getTick(), prevKeyframe.getValue().floatValue(), duration, x1, y1, x2, y2);

            builder.vertex(matrix, point.x, y2, 0F).color(c).endVertex();
            builder.vertex(matrix, x2, point.y, 0F).color(c).endVertex();
            builder.vertex(matrix, point.x, point.y, 0F).color(c).endVertex();

            builder.vertex(matrix, x2, y2, 0F).color(c).endVertex();
            builder.vertex(matrix, x2, point.y, 0F).color(c).endVertex();
            builder.vertex(matrix, point.x, y2, 0F).color(c).endVertex();
        }
    }

    protected void renderSimpleEnvelope(BufferBuilder builder, Matrix4f matrix, Envelope envelope, int duration, int x1, int y1, int x2, int y2)
    {
        int c = ENVELOPE_COLOR.getARGBColor();
        int steps = MathUtils.clamp((x2 - x1) / 4, 4, 128);

        this.calculateEnvelopePoint(previous, 0F, envelope.factor(duration, 0F), duration, x1, y1, x2, y2);

        for (int i = 1; i <= steps; i++)
        {
            float tick = duration * (i / (float) steps);

            this.calculateEnvelopePoint(vector, tick, envelope.factor(duration, tick), duration, x1, y1, x2, y2);
            this.renderEnvelopeSegment(builder, matrix, previous, vector, y2, c);
            previous.set(vector);
        }
    }

    private void renderEnvelopeSegment(BufferBuilder builder, Matrix4f matrix, Vector2f prevPoint, Vector2f point, int y2, int color)
    {
        builder.vertex(matrix, prevPoint.x, y2, 0F).color(color).endVertex();
        builder.vertex(matrix, point.x, point.y, 0F).color(color).endVertex();
        builder.vertex(matrix, prevPoint.x, prevPoint.y, 0F).color(color).endVertex();

        builder.vertex(matrix, point.x, y2, 0F).color(color).endVertex();
        builder.vertex(matrix, point.x, point.y, 0F).color(color).endVertex();
        builder.vertex(matrix, prevPoint.x, y2, 0F).color(color).endVertex();
    }

    protected Vector2f calculateEnvelopePoint(Vector2f vector, float tick, float value, int duration, int x1, int y1, int x2, int y2)
    {
        vector.x = this.getX(tick, duration, x1, x2);
        vector.y = this.getY(value, y1, y2);

        return vector;
    }

    protected float getX(float tick, int duration, int x1, int x2)
    {
        return MathUtils.clamp((tick / (float) duration) * (x2 - x1) + x1, x1, x2);
    }

    protected float getY(float value, int y1, int y2)
    {
        return (1 - MathUtils.clamp(value, 0, 1)) * (y2 - y1) + y1;
    }

    @Override
    public String getDefaultLabel(UIClips clips, T clip)
    {
        Link type = clips.getFactory().getType(clip);

        return UIKeys.C_CLIP.get(type).get();
    }
}