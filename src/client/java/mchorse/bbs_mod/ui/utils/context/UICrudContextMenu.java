package mchorse.bbs_mod.ui.utils.context;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.context.UISimpleBarContextMenu;
import mchorse.bbs_mod.ui.utils.icons.Icons;

public class UICrudContextMenu
{
    public static final int TOP_INDEX = 100;

    public UIIcon add;
    public UIIcon dupe;
    public UIIcon remove;

    private final UISimpleBarContextMenu menu;

    private UICrudContextMenu(UISimpleBarContextMenu menu)
    {
        this.menu = menu;
    }

    public static UICrudContextMenu attach(UISimpleBarContextMenu menu)
    {
        return new UICrudContextMenu(menu);
    }

    public UICrudContextMenu add(IKey tooltip, Runnable runnable)
    {
        this.add = this.menu.icon(Icons.ADD, TOP_INDEX, runnable);
        this.add.tooltip(tooltip);

        return this;
    }

    public UICrudContextMenu dupe(IKey tooltip, Runnable runnable)
    {
        this.dupe = this.menu.icon(Icons.DUPE, TOP_INDEX - 1, runnable);
        this.dupe.tooltip(tooltip);

        return this;
    }

    public UICrudContextMenu remove(IKey tooltip, Runnable runnable)
    {
        this.remove = this.menu.icon(Icons.REMOVE, TOP_INDEX - 2, runnable);
        this.remove.tooltip(tooltip);

        return this;
    }
}
