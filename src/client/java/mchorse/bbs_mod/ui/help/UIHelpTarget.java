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

    public UIHelpTarget(UIElement element, UIHelpEntry entry)
    {
        this.element = element;
        this.entry = entry;
    }
}
