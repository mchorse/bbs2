package mchorse.bbs_mod.ui.utils.presets;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.context.UISimpleBarContextMenu;
import mchorse.bbs_mod.ui.utils.icons.Icons;

public class UIPresetContextMenu
{
    public final UIIcon copy;
    public final UIIcon paste;
    public final UIIcon presets;

    private final UICopyPasteController controller;
    private final UISimpleBarContextMenu menu;
    private final int mouseX;
    private final int mouseY;

    public static UIPresetContextMenu attach(UISimpleBarContextMenu menu, UICopyPasteController controller)
    {
        return attach(menu, controller, 0, 0);
    }

    public static UIPresetContextMenu attach(UISimpleBarContextMenu menu, UICopyPasteController controller, int mouseX, int mouseY)
    {
        UIPresetContextMenu preset = new UIPresetContextMenu(menu, controller, mouseX, mouseY);

        menu.icons(preset.copy, preset.paste, preset.presets);

        return preset;
    }

    private UIPresetContextMenu(UISimpleBarContextMenu menu, UICopyPasteController controller, int mouseX, int mouseY)
    {
        this.menu = menu;
        this.controller = controller;
        this.mouseX = mouseX;
        this.mouseY = mouseY;

        this.copy = new UIIcon(Icons.COPY, (b) -> this.copy());
        this.copy.setEnabled(controller.canCopy());
        this.paste = new UIIcon(Icons.PASTE, (b) -> this.paste());
        this.paste.setEnabled(controller.canPaste());
        this.presets = new UIIcon(Icons.MORE, (b) -> this.openPresets());
        this.presets.setEnabled(controller.canPreviewPresets());
        this.presets.tooltip(UIKeys.GENERAL_PRESETS);
    }

    public UIPresetContextMenu labels(IKey copy, IKey paste)
    {
        this.copy.tooltip(copy);
        this.paste.tooltip(paste);

        return this;
    }

    private void copy()
    {
        this.controller.copy();
        this.menu.removeFromParent();
    }

    private void paste()
    {
        this.controller.paste(this.mouseX, this.mouseY);
        this.menu.removeFromParent();
    }

    private void openPresets()
    {
        this.controller.openPresets(this.menu.getContext(), this.mouseX, this.mouseY);
        this.menu.removeFromParent();
    }
}
