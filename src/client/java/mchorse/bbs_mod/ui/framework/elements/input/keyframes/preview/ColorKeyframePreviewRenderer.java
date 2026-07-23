package mchorse.bbs_mod.ui.framework.elements.input.keyframes.preview;

import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.tooltips.styles.TooltipStyle;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;

/**
 * Preview for color keyframes: a small swatch of the color next to its
 * lowercase hex form (e.g. #ff8822).
 */
public class ColorKeyframePreviewRenderer implements IKeyframePreviewRenderer<Color>
{
    public static final int SWATCH = 9;

    private static final int GAP = 4;

    @Override
    public int getWidth(UIContext context, Color value)
    {
        return SWATCH + GAP + context.batcher.getFont().getWidth(value.stringify());
    }

    @Override
    public int getHeight(UIContext context, Color value)
    {
        return Math.max(SWATCH, context.batcher.getFont().getHeight());
    }

    @Override
    public void render(UIContext context, Color value, int x, int y)
    {
        FontRenderer font = context.batcher.getFont();
        int h = this.getHeight(context, value);
        int swatchY = y + (h - SWATCH) / 2;

        context.batcher.box(x, swatchY, x + SWATCH, swatchY + SWATCH, Colors.opaque(value.getRGBColor()));
        context.batcher.text(value.stringify(), x + SWATCH + GAP, y + (h - font.getHeight()) / 2, TooltipStyle.get().getTextColor());
    }
}
