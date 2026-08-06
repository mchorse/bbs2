package mchorse.bbs_mod.ui.help;

import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.utils.EventPropagation;
import mchorse.bbs_mod.ui.utils.Area;

import java.util.ArrayList;
import java.util.List;

public class UIHelpOverlayArea extends UIElement
{
    private UIHelp.Scan scan;

    public UIHelpOverlayArea()
    {
        this.eventPropagataion(EventPropagation.BLOCK);
    }

    public void setScan(UIHelp.Scan scan)
    {
        this.scan = scan;
    }

    private UIHelpTarget getHovered(UIContext context)
    {
        List<UIHelpTarget> elements = new ArrayList<>();

        for (UIHelpTarget target : this.scan.getTargets())
        {
            Area.SHARED.copy(target.element.area);
            Area.SHARED.offset(1);

            if (Area.SHARED.isInside(context))
            {
                elements.add(target);
            }
        }

        if (!elements.isEmpty())
        {
            elements.sort((a, b) -> b.depth - a.depth);

            return elements.get(0);
        }

        return null;
    }

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        UIHelpTarget hovered = this.getHovered(context);

        this.removeFromParent();

        if (hovered != null)
        {
            UIHelpOverlayPanel.open(context, hovered);

            return true;
        }

        return super.subMouseClicked(context);
    }

    @Override
    public void render(UIContext context)
    {
        UIHelpTarget hovered = this.getHovered(context);

        if (hovered != null)
        {
            UIHelp.renderHighlight(context, hovered.element);
        }

        super.render(context);
    }
}