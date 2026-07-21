package mchorse.bbs_mod.ui.utils.undo;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.framework.elements.UIElement;

public class UIUndoKeys extends UIElement
{
    public UIUndoKeys(IUIUndoProvider panel, IKey category)
    {
        this.keys().ignoreFocus();

        /* The provider plays the click feedback only when an undo/redo actually
         * happened, so pressing the key at the end of the history stays silent */
        this.keys().register(Keys.UNDO, panel::undo).category(category);
        this.keys().register(Keys.REDO, panel::redo).category(category);

        this.noCulling();
    }
}
