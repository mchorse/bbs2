package mchorse.bbs_mod.ui.framework.elements.context;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.utils.UI;

public class UISimpleBarContextMenu extends UISimpleContextMenu
{
    public static final int BAR_HEIGHT = 21;

    public final UIElement row;

    public UISimpleBarContextMenu()
    {
        super();

        this.row = UI.row(0);
        this.row.relative(this).row().resize();
        this.actions.y(BAR_HEIGHT).h(1F, -BAR_HEIGHT);
        this.add(this.row);
    }

    public UISimpleBarContextMenu icons(UIIcon... icons)
    {
        for (UIIcon icon : icons)
        {
            this.row.add(icon);
        }

        this.row.resize();

        return this;
    }

    public boolean hasBarIcons()
    {
        return !this.row.getChildren().isEmpty();
    }

    @Override
    public boolean isEmpty()
    {
        return !this.hasBarIcons() && super.isEmpty();
    }

    @Override
    public void setMouse(UIContext context)
    {
        super.setMouse(context);

        this.w(Math.max(60, this.getFlex().w.offset));
        this.h(this.getFlex().h.offset + BAR_HEIGHT);
    }

    @Override
    protected void renderBackground(UIContext context)
    {
        super.renderBackground(context);

        context.batcher.box(this.area.x + 2, this.area.y + BAR_HEIGHT - 1, this.area.ex() - 2, this.area.y + BAR_HEIGHT, BBSColors.a100());
    }
}
