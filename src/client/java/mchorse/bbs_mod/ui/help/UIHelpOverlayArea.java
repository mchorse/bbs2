package mchorse.bbs_mod.ui.help;

import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.utils.EventPropagation;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.tooltips.styles.TooltipStyle;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.utils.MathUtils;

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

            String label = hovered.entry.title.get();
            FontRenderer font = context.batcher.getFont();
            int w = font.getWidth(label) + 20;
            int h = 16;
            int x = context.mouseX - w / 2;
            int y = context.mouseY - h / 2 - 10;

            x = MathUtils.clamp(x, 3, context.menu.width - w - 3);
            y = MathUtils.clamp(y, 3, context.menu.height - h - 3);

            Area shared = Area.SHARED;

            shared.set(x, y, w, h);
            TooltipStyle.DARK.renderBackground(context, shared);
            context.batcher.icon(hovered.entry.icon, shared.x + 8, shared.my(), 0.5F, 0.5F);
            context.batcher.text(label, shared.x + 18, shared.my(font.getHeight() + 1));
        }

        super.render(context);
    }
}