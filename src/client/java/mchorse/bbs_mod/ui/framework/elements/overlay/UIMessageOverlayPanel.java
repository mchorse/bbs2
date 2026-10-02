package mchorse.bbs_mod.ui.framework.elements.overlay;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.elements.utils.UIText;
import mchorse.bbs_mod.ui.utils.UIConstants;

public class UIMessageOverlayPanel extends UIOverlayPanel
{
    public UIText message;

    protected boolean autoHeight = true;

    public UIMessageOverlayPanel(IKey title, IKey message)
    {
        super(title);

        this.message = new UIText().text(message).textAnchorX(0.5F);
        this.message.relative(this.content).xy(UIConstants.SCROLL_PADDING, UIConstants.SCROLL_PADDING).w(1F, -UIConstants.SCROLL_PADDING * 2);

        this.content.add(this.message);
    }

    public UIMessageOverlayPanel autoHeight(boolean autoHeight)
    {
        this.autoHeight = autoHeight;

        return this;
    }

    @Override
    public void applyDefaultSize()
    {
        super.applyDefaultSize();

        if (this.autoHeight)
        {
            this.w(280);
        }
    }

    @Override
    public void resize()
    {
        super.resize();

        if (this.autoHeight)
        {
            this.fitMessageHeight(this.message);
        }
    }
}
