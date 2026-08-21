package mchorse.bbs_mod.ui.help;

import mchorse.bbs_mod.ui.framework.elements.UIElement;

/**
 * A help entry resolved against a concrete element currently present on the
 * screen. The element is used for highlighting its area.
 */
public class UIHelpTarget
{
    public final UIElement element;
    public final UIHelpEntry entry;
    public final int depth;

    public UIHelpTarget(UIElement element, UIHelpEntry entry, int depth)
    {
        this.element = element;
        this.entry = entry;
        this.depth = depth;
    }
}
