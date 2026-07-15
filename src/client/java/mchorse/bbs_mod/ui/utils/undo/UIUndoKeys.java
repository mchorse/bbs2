package mchorse.bbs_mod.ui.utils.undo;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.model_editor.UIModelEditorPanel;
import mchorse.bbs_mod.ui.utils.UIUtils;

public class UIUndoKeys extends UIElement
{
    public UIUndoKeys(IUIUndoProvider panel, IKey category)
    {
        this.keys().ignoreFocus();
        this.keys().register(Keys.UNDO, () ->
        {
            panel.undo();
            UIUtils.playClick();
        }).category(category);
        this.keys().register(Keys.REDO, () ->
        {
            panel.redo();
            UIUtils.playClick();
        }).category(category);

        this.noCulling();
    }
}
