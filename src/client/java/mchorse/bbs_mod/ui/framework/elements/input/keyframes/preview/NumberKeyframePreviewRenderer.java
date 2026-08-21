package mchorse.bbs_mod.ui.framework.elements.input.keyframes.preview;

/**
 * Preview for the numeric factories: the number formatted up to 3 decimal
 * places, followed by the factory's type suffix (F for float, D for double,
 * L for long, nothing for integer).
 */
public class NumberKeyframePreviewRenderer extends LabelKeyframePreviewRenderer<Number>
{
    private final String suffix;

    public NumberKeyframePreviewRenderer(String suffix)
    {
        this.suffix = suffix;
    }

    @Override
    protected String getLabel(Number value)
    {
        /* Integral values print exactly (a long can exceed double's precision) */
        String number = value instanceof Long || value instanceof Integer
            ? value.toString()
            : KeyframePreviewRenderers.formatNumber(value.doubleValue());

        return number + this.suffix;
    }
}
