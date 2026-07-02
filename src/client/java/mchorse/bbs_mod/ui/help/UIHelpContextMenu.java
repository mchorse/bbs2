package mchorse.bbs_mod.ui.help;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.context.UIContextMenu;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIList;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.List;
import java.util.function.Consumer;

/**
 * Context menu listing currently available help entries. Hovering an option
 * dims the screen around the corresponding element (see
 * {@link UIHelp#renderHighlight(UIContext, mchorse.bbs_mod.ui.framework.elements.UIElement)}),
 * and picking it opens the help card overlay.
 */
public class UIHelpContextMenu extends UIContextMenu
{
    public UIList<UIHelpTarget> targets;

    private UIHelpTarget picked;

    public UIHelpContextMenu(List<UIHelpTarget> targets)
    {
        super();

        this.targets = new UIHelpTargetList((l) -> this.picked = l.get(0));
        this.targets.add(targets);
        this.targets.cancelScrollEdge().full(this);
        this.add(this.targets);
    }

    @Override
    public boolean isEmpty()
    {
        return this.targets.getList().isEmpty();
    }

    @Override
    public void setMouse(UIContext context)
    {
        FontRenderer font = context.batcher.getFont();
        int w = 100;

        for (UIHelpTarget target : this.targets.getList())
        {
            w = Math.max(28 + font.getWidth(target.entry.title.get()), w);
        }

        this.set(context.mouseX(), context.mouseY(), w, 0).h(this.targets.scroll.scrollSize).maxH(context.menu.height - 10).bounds(context.menu.overlay, 5);
    }

    @Override
    public boolean subMouseReleased(UIContext context)
    {
        if (this.picked != null)
        {
            UIHelpTarget picked = this.picked;

            this.removeFromParent();
            UIHelpOverlayPanel.open(context, picked);

            return true;
        }

        return super.subMouseReleased(context);
    }

    private UIHelpTarget getHovered(UIContext context)
    {
        if (!this.targets.area.isInside(context))
        {
            return null;
        }

        int index = this.targets.scroll.getIndex(context.mouseX, context.mouseY);
        List<UIHelpTarget> list = this.targets.getList();

        return index >= 0 && index < list.size() ? list.get(index) : null;
    }

    @Override
    protected void renderBackground(UIContext context)
    {
        UIHelpTarget hovered = this.getHovered(context);

        if (hovered != null)
        {
            UIHelp.renderHighlight(context, hovered.element);
        }

        super.renderBackground(context);
    }

    public static class UIHelpTargetList extends UIList<UIHelpTarget>
    {
        public UIHelpTargetList(Consumer<List<UIHelpTarget>> callback)
        {
            super(callback);
        }

        @Override
        public void renderListElement(UIContext context, UIHelpTarget element, int i, int x, int y, boolean hover, boolean selected)
        {
            FontRenderer font = context.batcher.getFont();
            int h = this.scroll.scrollItemSize;

            if (hover)
            {
                context.batcher.box(x, y, x + this.area.w, y + h, Colors.A50 | BBSSettings.primaryColor.get());
            }

            context.batcher.icon(Icons.HELP, x + 2, y + h / 2, 0, 0.5F);
            context.batcher.text(element.entry.title.get(), x + 22, y + (h - font.getHeight()) / 2 + 1, Colors.WHITE, false);
        }
    }
}
