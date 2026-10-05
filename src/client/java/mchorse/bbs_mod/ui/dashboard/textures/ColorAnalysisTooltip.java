package mchorse.bbs_mod.ui.dashboard.textures;

import com.github.bsideup.jabel.Desugar;
import java.util.Objects;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.textures.data.ColorAnalysis;
import mchorse.bbs_mod.ui.dashboard.textures.data.ColorAnalysis.Row;
import mchorse.bbs_mod.ui.dashboard.textures.data.ColorAnalysis.Statistics;
import mchorse.bbs_mod.ui.dashboard.textures.data.ColorAnalysis.Swatch;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.tooltips.ITooltip;
import mchorse.bbs_mod.ui.framework.tooltips.styles.TooltipStyle;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.Locale;

public class ColorAnalysisTooltip implements ITooltip
{
    private static final int BAR_HEIGHT = 12;
    private static final int PREVIOUS_COLOR = 0xff80bfff;
    private static final int NEXT_COLOR = 0xffffc46b;
    private static final String[] CHANNELS = {"H", "S", "V"};

    private final Row row;
    private final Swatch color;
    private final Color tempColor = new Color();

    private static String degrees(double value)
    {
        return Double.isNaN(value) ? "—" : Math.round(value) + "°";
    }

    private static String percent(double value)
    {
        return Double.isNaN(value) ? "—" : Math.round(value * 100) + "%";
    }

    private static String format(int channel, double value)
    {
        return channel == 0 ? degrees(value * 360) : percent(value);
    }

    private static double value(Swatch color, int channel)
    {
        return channel == 0 ? color.h / 360 : channel == 1 ? color.s : color.v;
    }

    private static String difference(Swatch color, Swatch neighbor, int channel)
    {
        if (neighbor == null)
        {
            return "—";
        }

        return channel == 0 ? degrees(ColorAnalysis.hueDelta(color.h, neighbor.h)) : percent(Math.abs(value(color, channel) - value(neighbor, channel)));
    }

    private static String distance(Swatch color, Swatch neighbor)
    {
        return neighbor == null ? "—" : String.format(Locale.ROOT, "%.1f%%", Math.sqrt(ColorAnalysis.distanceSquared(color, neighbor)) * 100);
    }

    private static int position(int x, int width, double value)
    {
        return x + (int) Math.round(MathUtils.clamp(value, 0, 1) * (width - 1));
    }

    private static String fit(FontRenderer font, String label, int width)
    {
        if (width <= 0)
        {
            return "";
        }

        return font.getWidth(label) > width ? font.limitToWidth(label, font.getWidth("...") <= width ? "..." : "", width) : label;
    }

    public ColorAnalysisTooltip(Row row, Swatch color)
    {
        this.row = row;
        this.color = color;
    }

    @Override
    public IKey getLabel()
    {
        return this.color == null ? UIKeys.TEXTURES_ANALYZER_COLORS.format(this.row.colors.size()) : UIKeys.TEXTURES_ANALYZER_COLOR.format(this.color.hex(), this.color.count);
    }

    @Override
    public void renderTooltip(UIContext context)
    {
        FontRenderer font = context.batcher.getFont();
        TooltipStyle style = TooltipStyle.get();
        Content content = this.createContent(style.getTextColor());
        int step = font.getHeight() + 4;
        int channelHeight = step * 2 + BAR_HEIGHT + 8;
        int width = Math.min(this.getContentWidth(font, content), Math.max(1, context.menu.width - 20));
        int height = step + content.channels.length * channelHeight + content.footer.length * step;
        Area area = this.getTooltipArea(context, width + 8, height + 4);
        int x = area.x + 4;
        int y = area.y + 4;

        style.renderBackground(context, area);
        context.batcher.text(fit(font, content.title, width), x, y, Colors.WHITE);
        y += step;

        for (Channel channel : content.channels)
        {
            this.renderChannel(context, content, channel, x, y, width, step);
            y += channelHeight;
        }

        for (TextLine line : content.footer)
        {
            this.renderTextLine(context, line, x, y, width);
            y += step;
        }
    }

    private Content createContent(int textColor)
    {
        if (this.row.colors.isEmpty())
        {
            return new Content(UIKeys.TEXTURES_ANALYZER_EMPTY_ROW.get(), null, null, null, new Channel[0], new TextLine[0]);
        }

        Statistics stats = new Statistics(this.row.colors);
        int index = this.row.colors.indexOf(this.color);
        Swatch previous = index > 0 ? this.row.colors.get(index - 1) : null;
        Swatch next = index >= 0 && index + 1 < this.row.colors.size() ? this.row.colors.get(index + 1) : null;
        Swatch reference = this.color == null ? this.row.colors.get(0) : this.color;
        Channel[] channels = {
            this.createChannel(0, stats.minH / 360, stats.maxH / 360, stats.hueSpan / 360, stats.shiftH / 360, previous, next, textColor),
            this.createChannel(1, stats.minS, stats.maxS, stats.maxS - stats.minS, stats.shiftS, previous, next, textColor),
            this.createChannel(2, stats.minV, stats.maxV, stats.maxV - stats.minV, stats.shiftV, previous, next, textColor)
        };

        return new Content(this.getLabel().get(), reference, previous, next, channels, this.createFooter(stats, previous, next, textColor));
    }

    private Channel createChannel(int channel, double minimum, double maximum, double span, double shift, Swatch previous, Swatch next, int textColor)
    {
        String label = CHANNELS[channel];
        String range = UIKeys.TEXTURES_ANALYZER_RANGE.format(format(channel, minimum) + " → " + format(channel, maximum)).get();
        TextLine detail;

        if (this.color == null)
        {
            String average = UIKeys.TEXTURES_ANALYZER_SHIFT.get() + ": " + format(channel, shift);

            detail = new TextLine(average, "", NEXT_COLOR, NEXT_COLOR);
        }
        else
        {
            label += " " + format(channel, value(this.color, channel));
            String before = UIKeys.TEXTURES_ANALYZER_PREVIOUS.get() + ": " + difference(this.color, previous, channel);
            String after = UIKeys.TEXTURES_ANALYZER_NEXT.get() + ": " + difference(this.color, next, channel);

            detail = new TextLine(before, after, PREVIOUS_COLOR, NEXT_COLOR);
        }

        TextLine heading = new TextLine(label, range, Colors.WHITE, textColor);

        return new Channel(channel, minimum, span, shift, heading, detail);
    }

    private TextLine[] createFooter(Statistics stats, Swatch previous, Swatch next, int textColor)
    {
        if (this.color != null)
        {
            String before = UIKeys.TEXTURES_ANALYZER_PREVIOUS.get() + ": " + distance(this.color, previous);
            String after = UIKeys.TEXTURES_ANALYZER_NEXT.get() + ": " + distance(this.color, next);

            return new TextLine[]{new TextLine(UIKeys.TEXTURES_ANALYZER_DISTANCE.get(), textColor), new TextLine(before, after, PREVIOUS_COLOR, NEXT_COLOR)};
        }

        String linearity = percent(stats.linearity);

        if (!Double.isNaN(stats.linearity))
        {
            IKey label = stats.linearity > 0.8 ? UIKeys.TEXTURES_ANALYZER_CONSISTENT : stats.linearity > 0.5 ? UIKeys.TEXTURES_ANALYZER_MOSTLY_LINEAR : UIKeys.TEXTURES_ANALYZER_SCATTERED;

            linearity += " (" + label.get() + ")";
        }

        String hueSpan = UIKeys.TEXTURES_ANALYZER_HUE_SPAN.format(degrees(stats.hueSpan)).get();
        String description = UIKeys.TEXTURES_ANALYZER_LINEARITY.format(linearity).get();

        return new TextLine[]{new TextLine(hueSpan, textColor), new TextLine(description, textColor)};
    }

    private int getContentWidth(FontRenderer font, Content content)
    {
        int width = Math.max(content.channels.length == 0 ? 0 : 240, font.getWidth(content.title));

        for (Channel channel : content.channels)
        {
            width = Math.max(width, channel.heading.getWidth(font));
            width = Math.max(width, channel.detail.getWidth(font));
        }

        for (TextLine line : content.footer)
        {
            width = Math.max(width, line.getWidth(font));
        }

        return width;
    }

    private Area getTooltipArea(UIContext context, int width, int height)
    {
        int mouseX = context.mouseX();
        int mouseY = context.mouseY();
        int x = mouseX + 8;
        int y = mouseY + 8;

        if (x + width > context.menu.width - 6)
        {
            x = mouseX - width - 8;
        }

        if (y + height > context.menu.height - 6)
        {
            y = mouseY - height - 8;
        }

        x = MathUtils.clamp(x, 6, Math.max(6, context.menu.width - width - 6));
        y = MathUtils.clamp(y, 6, Math.max(6, context.menu.height - height - 6));

        return new Area(x, y, width, height);
    }

    private void renderChannel(UIContext context, Content content, Channel channel, int x, int y, int width, int step)
    {
        int barY = y + step + 2;

        this.renderTextLine(context, channel.heading, x, y, width);
        this.renderBar(context.batcher, channel.index, content.reference, x, barY, width);
        this.renderRange(context.batcher, x, barY, width, channel.minimum, channel.span, channel.index == 0);

        if (this.color == null)
        {
            this.renderRowMarkers(context.batcher, channel, x, barY, width);
        }
        else
        {
            this.renderColorMarkers(context.batcher, content, channel.index, x, barY, width);
        }

        this.renderTextLine(context, channel.detail, x, barY + BAR_HEIGHT + 6, width);
    }

    private void renderRowMarkers(Batcher2D batcher, Channel channel, int x, int y, int width)
    {
        for (Swatch swatch : this.row.colors)
        {
            int px = position(x, width, value(swatch, channel.index));

            batcher.box(px, y + 5, px + 1, y + 7, 0x99ffffff);
        }

        if (!Double.isNaN(channel.shift))
        {
            this.renderShift(batcher, x, y + BAR_HEIGHT + 2, width, channel.minimum, channel.shift, channel.index == 0);
        }
    }

    private void renderColorMarkers(Batcher2D batcher, Content content, int channel, int x, int y, int width)
    {
        if (content.previous != null)
        {
            this.renderMarker(batcher, x, y, width, -1, value(content.previous, channel), PREVIOUS_COLOR);
        }

        if (content.next != null)
        {
            this.renderMarker(batcher, x, y, width, 1, value(content.next, channel), NEXT_COLOR);
        }

        this.renderMarker(batcher, x, y, width, 0, value(this.color, channel), Colors.WHITE);
    }

    private void renderTextLine(UIContext context, TextLine line, int x, int y, int width)
    {
        if (line.right == null)
        {
            context.batcher.text(fit(context.batcher.getFont(), line.left, width), x, y, line.leftColor);
        }
        else
        {
            this.renderLabels(context, line.left, line.right, x, y, width, line.leftColor, line.rightColor);
        }
    }

    private void renderLabels(UIContext context, String left, String right, int x, int y, int width, int leftColor, int rightColor)
    {
        FontRenderer font = context.batcher.getFont();
        int leftWidth = Math.min(font.getWidth(left), width);

        context.batcher.text(fit(font, left, leftWidth), x, y, leftColor);
        right = fit(font, right, width - leftWidth - 8);
        context.batcher.text(right, x + width - font.getWidth(right), y, rightColor);
    }

    private void renderBar(Batcher2D batcher, int channel, Swatch reference, int x, int y, int width)
    {
        if (channel == 0)
        {
            for (int i = 0; i < 6; i++)
            {
                float from = i / 6F;
                float to = (i + 1) / 6F;
                int left = Colors.HSVtoRGB(this.tempColor, from, 1F, 1F).getARGBColor();
                int right = Colors.HSVtoRGB(this.tempColor, to, 1F, 1F).getARGBColor();

                batcher.gradientHBox(x + width * from, y, x + width * to, y + BAR_HEIGHT, left, right);
            }
        }
        else
        {
            int left = channel == 1 ? Colors.WHITE : Colors.A100;
            int right = Colors.HSVtoRGB(this.tempColor, (float) (reference.h / 360), channel == 1 ? 1F : (float) reference.s, 1F).getARGBColor();

            batcher.gradientHBox(x, y, x + width, y + BAR_HEIGHT, left, right);
        }
    }

    private void renderRange(Batcher2D batcher, int x, int y, int width, double start, double span, boolean circular)
    {
        double end = start + span;
        boolean wraps = circular && end >= 1 - 1e-9;
        int from = position(x, width, start);
        int to = position(x, width, wraps ? end - 1 : end);

        if (wraps)
        {
            if (to + 1 < from)
            {
                batcher.box(to + 1, y, from, y + BAR_HEIGHT, Colors.A50);
            }
        }
        else
        {
            batcher.box(x, y, from, y + BAR_HEIGHT, Colors.A50);
            batcher.box(to + 1, y, x + width, y + BAR_HEIGHT, Colors.A50);
        }
    }

    private void renderShift(Batcher2D batcher, int x, int y, int width, double start, double span, boolean circular)
    {
        if (span <= 0)
        {
            return;
        }

        if (circular && (start < 0 || start >= 1))
        {
            start = (start % 1 + 1) % 1;
        }

        double end = start + span;
        boolean wraps = circular && end >= 1 - 1e-9;
        int from = position(x, width, start);
        int to = position(x, width, wraps ? end - 1 : end);
        int top = Colors.mulA(NEXT_COLOR, 0.65F);
        int bottom = Colors.mulA(NEXT_COLOR, 0.2F);

        if (wraps)
        {
            batcher.gradientVBox(from, y, x + width, y + 3, top, bottom);
            batcher.gradientVBox(x, y, to + 1, y + 3, top, bottom);
        }
        else
        {
            batcher.gradientVBox(from, y, to + 1, y + 3, top, bottom);
        }
    }

    private void renderMarker(Batcher2D batcher, int x, int y, int width, int edge, double value, int color)
    {
        int px = position(x, width, value);

        if (edge == 0)
        {
            int py = y + BAR_HEIGHT / 2;

            batcher.box(px - 3, py - 3, px + 3, py + 3, color);
            batcher.outline(px - 3, py - 3, px + 3, py + 3, Colors.A100);
        }
        else
        {
            batcher.outlinedIcon(edge < 0 ? Icons.ARROW_SMALL_DOWN : Icons.ARROW_SMALL_UP, px, edge < 0 ? y : y + BAR_HEIGHT, color, 0.5F, 0.5F);
        }
    }

    @Desugar
    private record Content(String title, Swatch reference, Swatch previous, Swatch next, Channel[] channels, TextLine[] footer)
    {

        @Override
        public int hashCode()
        {
            int hash = 0;

            hash = 31 * hash + Objects.hashCode(this.title);
            hash = 31 * hash + Objects.hashCode(this.reference);
            hash = 31 * hash + Objects.hashCode(this.previous);
            hash = 31 * hash + Objects.hashCode(this.next);
            hash = 31 * hash + Objects.hashCode(this.channels);
            hash = 31 * hash + Objects.hashCode(this.footer);

            return hash;
        }
    }

    @Desugar
    private record Channel(int index, double minimum, double span, double shift, TextLine heading, TextLine detail)
    {

        @Override
        public boolean equals(Object object)
        {
            if (this == object)
            {
                return true;
            }

            if (!(object instanceof Channel))
            {
                return false;
            }

            Channel other = (Channel) object;

            return this.index == other.index
                && Double.compare(this.minimum, other.minimum) == 0
                && Double.compare(this.span, other.span) == 0
                && Double.compare(this.shift, other.shift) == 0
                && Objects.equals(this.heading, other.heading)
                && Objects.equals(this.detail, other.detail);
        }
    }

    @Desugar
    private record TextLine(String left, String right, int leftColor, int rightColor)
    {
        private TextLine(String text, int color)
        {
            this(text, null, color, color);
        }

        private int getWidth(FontRenderer font)
        {
            return font.getWidth(this.left) + (this.right == null ? 0 : font.getWidth(this.right) + 12);
        }
    }
}
