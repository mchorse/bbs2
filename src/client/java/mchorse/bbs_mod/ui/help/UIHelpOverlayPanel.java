package mchorse.bbs_mod.ui.help;

import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.utils.UIText;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.UIUtils;

/**
 * Help card: a small overlay panel with an abridged description of an element
 * and a button that opens the full guide link. It's placed on the opposite side
 * of the screen from the helped element, and the underlying overlay keeps the
 * element highlighted while the card is open.
 */
public class UIHelpOverlayPanel extends UIOverlayPanel
{
    public UIText description;
    public UIButton guide;

    public static void open(UIContext context, UIHelpTarget target)
    {
        UIHelpOverlayPanel panel = new UIHelpOverlayPanel(target.entry);
        UIOverlay overlay = new UIHelpOverlay(target.element);

        /* Place the card on the opposite side of the helped element */
        if (target.element.area.mx() < context.menu.viewport.mx())
        {
            panel.relative(overlay).x(1F, -10).y(0.5F).w(240).anchor(1F, 0.5F).bounds(overlay, 0);
        }
        else
        {
            panel.relative(overlay).x(10).y(0.5F).w(240).anchor(0F, 0.5F).bounds(overlay, 0);
        }

        UIOverlay.setupPanel(context, overlay, panel);
    }

    public UIHelpOverlayPanel(UIHelpEntry entry)
    {
        super(entry.title);

        this.description = new UIText().text(entry.description);
        this.description.relative(this.content).xy(UIConstants.SCROLL_PADDING, UIConstants.SCROLL_PADDING).w(1F, -UIConstants.SCROLL_PADDING * 2);

        this.guide = new UIButton(UIKeys.HELP_OPEN_GUIDE, (b) -> UIUtils.openWebLink(entry.url));
        this.guide.relative(this.content).x(UIConstants.SCROLL_PADDING).y(1F, -UIConstants.SCROLL_PADDING).w(1F, -UIConstants.SCROLL_PADDING * 2).anchorY(1F);
        this.guide.setEnabled(entry.hasUrl());

        this.content.add(this.description, this.guide);
    }

    @Override
    public void resize()
    {
        super.resize();

        this.fitMessageHeight(this.description);
    }

    public static class UIHelpOverlay extends UIOverlay
    {
        private UIElement target;

        public UIHelpOverlay(UIElement target)
        {
            super();

            this.target = target;
            this.noBackground();
        }

        @Override
        public void render(UIContext context)
        {
            UIHelp.renderHighlight(context, this.target);

            super.render(context);
        }
    }
}
