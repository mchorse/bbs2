package mchorse.bbs_mod.events.register;

import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.IFormRenderListener;

/**
 * Posted right after BBS registered its own form renderers (the first time
 * {@link FormUtilsClient} is used).
 */
public class RegisterFormRenderersEvent
{
    public <T extends Form> void register(Class<T> clazz, FormUtilsClient.IFormRendererFactory<T> factory)
    {
        FormUtilsClient.register(clazz, factory);
    }

    public void listener(IFormRenderListener listener)
    {
        FormUtilsClient.addRenderListener(listener);
    }
}
