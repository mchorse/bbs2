package mchorse.bbs_mod.ui.framework.elements.input.keyframes.preview;

import mchorse.bbs_mod.forms.forms.utils.Anchor;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.tooltips.styles.TooltipStyle;

public class AnchorKeyframePreviewRenderer implements IKeyframePreviewRenderer<Anchor>
{
    private static final int ROW_GAP = 4;

    private final TransformKeyframePreviewRenderer transform = new TransformKeyframePreviewRenderer();

    private String getLabel(Anchor value)
    {
        String actor = String.valueOf(value.replay);

        return value.attachment.isEmpty() ? actor : actor + " (" + value.attachment + ")";
    }

    @Override
    public int getWidth(UIContext context, Anchor value)
    {
        int width = this.transform.getWidth(context, value.transform);

        return value.replay < 0 ? width : Math.max(width, context.batcher.getFont().getWidth(this.getLabel(value)));
    }

    @Override
    public int getHeight(UIContext context, Anchor value)
    {
        int height = this.transform.getHeight(context, value.transform);

        if (value.replay >= 0)
        {
            int fontHeight = context.batcher.getFont().getHeight();

            height += fontHeight + ROW_GAP + fontHeight / 2;
        }

        return height;
    }

    @Override
    public void render(UIContext context, Anchor value, int x, int y)
    {
        if (value.replay >= 0)
        {
            context.batcher.text(this.getLabel(value), x, y, TooltipStyle.get().getTextColor());

            y += context.batcher.getFont().getHeight() + ROW_GAP;
        }

        this.transform.render(context, value.transform, x, y);
    }
}
