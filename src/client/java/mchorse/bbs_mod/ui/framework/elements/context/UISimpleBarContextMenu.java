package mchorse.bbs_mod.ui.framework.elements.context;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.utils.Pair;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class UISimpleBarContextMenu extends UISimpleContextMenu
{
    public static final int BAR_HEIGHT = 21;

    /** Priority for icons that are not part of a special group (copy, paste, presets, extras). */
    public static final int DEFAULT_PRIORITY = -1;

    public final UIElement row;

    private final List<Pair<UIIcon, Integer>> entries = new ArrayList<>();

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
            this.entries.add(new Pair<>(icon, DEFAULT_PRIORITY));
        }

        this.rebuild();

        return this;
    }

    public UIIcon icon(Icon icon, Runnable runnable)
    {
        return this.icon(icon, DEFAULT_PRIORITY, runnable);
    }

    public UIIcon icon(Icon icon, int priority, Runnable runnable)
    {
        UIIcon button = new UIIcon(icon, (b) ->
        {
            if (runnable != null)
            {
                runnable.run();
            }

            this.removeFromParent();
        });

        this.entries.add(new Pair<>(button, priority));
        this.rebuild();

        return button;
    }

    private void rebuild()
    {
        this.entries.sort(Comparator.comparingInt((Pair<UIIcon, Integer> entry) -> entry.b).reversed());
        this.row.removeAll();

        for (Pair<UIIcon, Integer> entry : this.entries)
        {
            this.row.add(entry.a);
        }

        this.row.resize();
    }

    public boolean hasBarIcons()
    {
        return !this.entries.isEmpty();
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
            this.actions.setVisible(false);
            this.actions.y(0).h(0);

            int w = Math.max(20, this.entries.size() * 20);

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
