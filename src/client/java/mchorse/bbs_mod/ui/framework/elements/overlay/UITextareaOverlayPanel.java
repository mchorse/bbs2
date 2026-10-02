package mchorse.bbs_mod.ui.framework.elements.overlay;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextarea;

import java.util.function.Consumer;
import mchorse.bbs_mod.ui.utils.UIConstants;

public class UITextareaOverlayPanel extends UIMessageBarOverlayPanel
{
    public UITextarea text;

    public Consumer<String> callback;

    public UITextareaOverlayPanel(IKey title, IKey message)
    {
        this(title, message, null);
    }

    public UITextareaOverlayPanel(IKey title, IKey message, Consumer<String> callback)
    {
        super(title, message);

        this.autoHeight = false;
        this.callback = callback;
        this.text = new UITextarea(null).background();
        this.text.relative(this.message).w(1F).y(1F, UIConstants.SCROLL_PADDING).hTo(this.bar.area, -UIConstants.SCROLL_PADDING);

        this.content.add(this.text);
    }

    @Override
    protected void onAdd(UIElement parent)
    {
        super.onAdd(parent);

        parent.getContext().focus(this.text);
    }

    @Override
    public void confirm()
    {
        super.confirm();

        if (this.callback != null)
        {
            this.callback.accept(this.text.getText());
        }
    }
}
