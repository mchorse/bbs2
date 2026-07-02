package mchorse.bbs_mod.ui.help;

/**
 * Marker interface for UI elements that block the help system's tree traversal.
 *
 * When {@link UIHelp} scans a menu's element tree for elements with attached help
 * keys, it doesn't descend into children of elements implementing this interface
 * (the blocker element itself can still provide a help key). This is used by
 * screen-covering elements like the form palette, the texture picker and overlay
 * panels, whose internals shouldn't be offered while they cover the actual editor.
 */
public interface IUIHelpBlocker
{}
