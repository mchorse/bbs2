package mchorse.bbs_mod.ui.framework.elements.input.keyframes.preview;

import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.tooltips.styles.TooltipStyle;

/**
 * Base for previews that are a single line of text: subclasses supply the label
 * (and optionally its color) and the measuring/drawing is shared.
 */
public abstract class LabelKeyframePreviewRenderer <T> implements IKeyframePreviewRenderer<T>
{
    protected abstract String getLabel(T value);

    protected int getColor(T value)
    {
        return TooltipStyle.get().getTextColor();
    }

    @Override
    public int getWidth(UIContext context, T value)
    {
        return context.batcher.getFont().getWidth(this.getLabel(value));
    }

    @Override
    public int getHeight(UIContext context, T value)
    {
        return context.batcher.getFont().getHeight();
    }

    @Override
    public void render(UIContext context, T value, int x, int y)
    {
        context.batcher.text(this.getLabel(value), x, y, this.getColor(value));
    }
}
