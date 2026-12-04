package mchorse.bbs_mod.events.register;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.ui.forms.editors.UIFormEditor;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;

import java.util.function.Supplier;

/**
 * Posted right after BBS registered its own form editor panels (the first time
 * {@link UIFormEditor} is used).
 */
public class RegisterFormEditorsEvent
{
    public void register(Class<? extends Form> clazz, Supplier<UIForm> supplier)
    {
        UIFormEditor.register(clazz, supplier);
    }
}
