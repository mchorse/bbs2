package mchorse.bbs_mod.ui.framework.elements.input.keyframes.preview;

import mchorse.bbs_mod.utils.colors.Colors;

public class BooleanKeyframePreviewRenderer extends LabelKeyframePreviewRenderer<Boolean>
{
    @Override
    protected String getLabel(Boolean value)
    {
        return value ? "True" : "False";
    }

    @Override
    protected int getColor(Boolean value)
    {
        return Colors.opaque(value ? Colors.GREEN : Colors.RED);
    }
}
