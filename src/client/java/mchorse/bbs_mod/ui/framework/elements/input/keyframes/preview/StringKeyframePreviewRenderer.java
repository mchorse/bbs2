package mchorse.bbs_mod.ui.framework.elements.input.keyframes.preview;

public class StringKeyframePreviewRenderer extends LabelKeyframePreviewRenderer<String>
{
    public static final int MAX_LENGTH = 80;

    @Override
    protected String getLabel(String value)
    {
        return value.length() > MAX_LENGTH ? value.substring(0, MAX_LENGTH) : value;
    }
}
