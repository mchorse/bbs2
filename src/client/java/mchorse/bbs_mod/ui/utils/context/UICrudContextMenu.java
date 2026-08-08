package mchorse.bbs_mod.ui.utils.context;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.context.UISimpleBarContextMenu;
import mchorse.bbs_mod.ui.utils.icons.Icons;

/**
 * Add / dupe / remove icons that attach onto a {@link UISimpleBarContextMenu}
 * bar. Each method is optional; only call the ones the menu needs.
 */
public class UICrudContextMenu
{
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
        this.add = this.menu.icon(Icons.ADD, runnable);
        this.add.tooltip(tooltip);

        return this;
    }

    public UICrudContextMenu dupe(IKey tooltip, Runnable runnable)
    {
        this.dupe = this.menu.icon(Icons.DUPE, runnable);
        this.dupe.tooltip(tooltip);

        return this;
    }

    public UICrudContextMenu remove(IKey tooltip, Runnable runnable)
    {
        this.remove = this.menu.icon(Icons.REMOVE, runnable);
        this.remove.tooltip(tooltip);

        return this;
    }
}
