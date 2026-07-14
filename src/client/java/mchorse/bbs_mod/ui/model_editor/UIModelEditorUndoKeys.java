package mchorse.bbs_mod.ui.model_editor;

import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.utils.UIUtils;

/**
 * Invisible overlay that captures Ctrl+Z / Ctrl+Y for the model editor's
 * undo/redo, so they fire regardless of which sidebar field is focused
 * (mirrors the film editor's undo keys).
 */
public class UIModelEditorUndoKeys extends UIElement
{
    public UIModelEditorUndoKeys(UIModelEditorPanel panel)
    {
        this.keys().ignoreFocus();
        this.keys().register(Keys.UNDO, () ->
        {
            panel.undo();
            UIUtils.playClick();
        }).category(UIKeys.MODEL_EDITOR_TITLE);
        this.keys().register(Keys.REDO, () ->
        {
            panel.redo();
            UIUtils.playClick();
        }).category(UIKeys.MODEL_EDITOR_TITLE);

        this.noCulling();
    }
}
