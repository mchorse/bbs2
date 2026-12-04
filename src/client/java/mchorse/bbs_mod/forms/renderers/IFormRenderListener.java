package mchorse.bbs_mod.forms.renderers;

import mchorse.bbs_mod.forms.forms.Form;

/**
 * Listens to every form render of {@link mchorse.bbs_mod.forms.FormUtilsClient#render(Form, FormRenderingContext)}.
 * Both methods are called for each form with a renderer, nested forms (body parts) included,
 * so they pair up like a stack. {@link #afterRender} is called even when the renderer failed.
 */
public interface IFormRenderListener
{
    public default void beforeRender(Form form, FormRenderingContext context)
    {}

    public default void afterRender(Form form, FormRenderingContext context)
    {}
}
