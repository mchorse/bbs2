package mchorse.bbs_mod.ui.framework.elements.context;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.icons.Icon;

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

    public UIIcon icon(Icon icon, Runnable runnable)
    {
        UIIcon button = new UIIcon(icon, (b) ->
        {
            if (runnable != null)
            {
                runnable.run();
            }

            this.removeFromParent();
        });

        this.icons(button);

        return button;
    }

    public boolean hasBarIcons()
    {
        return !this.row.getChildren().isEmpty();
    }

    public boolean hasActions()
    {
        return !this.actions.getList().isEmpty();
    }

    @Override
    public boolean isEmpty()
    {
        return !this.hasBarIcons() && super.isEmpty();
    }

    @Override
    public void setMouse(UIContext context)
    {
        if (this.hasActions())
        {
            this.actions.setVisible(true);
            this.actions.y(BAR_HEIGHT).h(1F, -BAR_HEIGHT);
            super.setMouse(context);
            this.w(Math.max(60, this.getFlex().w.offset));
            this.h(this.getFlex().h.offset + BAR_HEIGHT);
        }
        else
        {
            /* bar only: no list area under the icons */
            this.actions.setVisible(false);
            this.actions.y(0).h(0);

            int w = Math.max(20, this.row.getChildren().size() * 20);

            this.set(context.mouseX(), context.mouseY(), w, BAR_HEIGHT)
                .maxH(context.menu.height - 10)
                .bounds(context.menu.overlay, 5);
        }
    }

    @Override
    protected void renderBackground(UIContext context)
    {
        super.renderBackground(context);

        if (this.hasActions())
        {
            context.batcher.box(this.area.x + 2, this.area.y + BAR_HEIGHT - 1, this.area.ex() - 2, this.area.y + BAR_HEIGHT, BBSColors.a100());
        }
    }
}
