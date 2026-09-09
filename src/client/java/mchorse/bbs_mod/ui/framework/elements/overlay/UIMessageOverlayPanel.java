package mchorse.bbs_mod.ui.framework.elements.overlay;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.elements.utils.UIText;

public class UIMessageOverlayPanel extends UIOverlayPanel
{
    public UIText message;

    protected boolean autoHeight = true;

    public UIMessageOverlayPanel(IKey title, IKey message)
    {
        super(title);

        this.message = new UIText().text(message).textAnchorX(0.5F);
        this.message.relative(this.content).x(0.5F).y(12).w(0.7F).anchorX(0.5F);

        this.content.add(this.message);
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
