package mchorse.bbs_mod.ui.film.clips.renderer;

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
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import org.joml.Matrix4f;
import org.joml.Vector2f;

public class UIClipRenderer <T extends Clip> implements IUIClipRenderer<T>
{
    private static final Color ENVELOPE_COLOR = new Color(0, 0, 0, 0.25F);

    /* Temporary objects */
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

    /**
     * Render envelope's preview (either through keyframes or simple)
     */
    private void renderEnvelope(UIContext context, Envelope envelope, int duration, int x1, int y1, int x2, int y2)
    {
        BufferBuilder builder = Tessellator.getInstance().getBuffer();
        Matrix4f matrix = context.batcher.getContext().getMatrices().peek().getPositionMatrix();

        builder.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);

        if (envelope.mode.get() == 3)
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

        BufferRenderer.drawWithGlobalProgram(builder.end());
    }

    /**
     * Render keyframe based envelope.
     */
    private void renderEnvelopesKeyframes(BufferBuilder builder, Matrix4f matrix, KeyframeChannel<Double> channel, int duration, int x1, int y1, int x2, int y2)
    {
        Keyframe<Double> prevKeyframe = null;
        int c = ENVELOPE_COLOR.getARGBColor();

        for (Keyframe<Double> keyframe : channel.getKeyframes())
        {
            if (prevKeyframe != null)
            {
                Vector2f point = this.calculateEnvelopePoint(vector, (int) keyframe.getTick(), keyframe.getValue().floatValue(), duration, x1, y1, x2, y2);
                Vector2f prevPoint = this.calculateEnvelopePoint(previous, (int) prevKeyframe.getTick(), prevKeyframe.getValue().floatValue(), duration, x1, y1, x2, y2);

                this.renderEnvelopeSegment(builder, matrix, prevPoint, point, y2, c);
            }

            prevKeyframe = keyframe;
        }

        /* Finish the end */
        if (prevKeyframe != null && prevKeyframe.getTick() < duration)
        {
            Vector2f point = this.calculateEnvelopePoint(vector, (int) prevKeyframe.getTick(), prevKeyframe.getValue().floatValue(), duration, x1, y1, x2, y2);

            builder.vertex(matrix, point.x, y2, 0F).color(c).next();
            builder.vertex(matrix, x2, point.y, 0F).color(c).next();
            builder.vertex(matrix, point.x, point.y, 0F).color(c).next();

            builder.vertex(matrix, x2, y2, 0F).color(c).next();
            builder.vertex(matrix, x2, point.y, 0F).color(c).next();
            builder.vertex(matrix, point.x, y2, 0F).color(c).next();
        }
    }

    /**
     * Render the simple (non-keyframe) envelope by sampling its {@link Envelope#factor} a handful
     * of times across the clip and filling the area under that curve. Coarse on purpose (see the
     * step count) so the preview reads as a chunky silhouette rather than a smooth, detailed shape.
     */
    protected void renderSimpleEnvelope(BufferBuilder builder, Matrix4f matrix, Envelope envelope, int duration, int x1, int y1, int x2, int y2)
    {
        int c = ENVELOPE_COLOR.getARGBColor();
        /* Fewer steps = chunkier curve. Tune the divisor/cap to taste. */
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
        builder.vertex(matrix, prevPoint.x, y2, 0F).color(color).next();
        builder.vertex(matrix, point.x, point.y, 0F).color(color).next();
        builder.vertex(matrix, prevPoint.x, prevPoint.y, 0F).color(color).next();

        builder.vertex(matrix, point.x, y2, 0F).color(color).next();
        builder.vertex(matrix, point.x, point.y, 0F).color(color).next();
        builder.vertex(matrix, prevPoint.x, y2, 0F).color(color).next();
    }

    protected Vector2f calculateEnvelopePoint(Vector2f vector, float tick, float value, int duration, int x1, int y1, int x2, int y2)
    {
        int width = x2 - x1;
        int height = y2 - y1;

        /* 1 - value due to higher numbers are lower on the screen */
        vector.x = MathUtils.clamp((tick / (float) duration) * width + x1, x1, x2);
        vector.y = (1 - MathUtils.clamp(value, 0, 1)) * height + y1;

        return vector;
    }

    @Override
    public String getDefaultLabel(UIClips clips, T clip)
    {
        Link type = clips.getFactory().getType(clip);
        return UIKeys.C_CLIP.get(type).get();
    }
}