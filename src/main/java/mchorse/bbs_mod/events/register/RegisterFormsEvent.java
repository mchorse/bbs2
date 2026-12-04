package mchorse.bbs_mod.events.register;

import mchorse.bbs_mod.forms.FormArchitect;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.resources.Link;

/**
 * Posted on both sides right after BBS registered its own forms, before any film,
 * morph or model block is read.
 */
public class RegisterFormsEvent
{
    public final FormArchitect forms;

    public RegisterFormsEvent(FormArchitect forms)
    {
        this.forms = forms;
    }

    public void register(Link id, Class<? extends Form> clazz)
    {
        this.forms.register(id, clazz, null);
    }
}
