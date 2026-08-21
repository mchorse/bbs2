package mchorse.bbs_mod.ui.dashboard.panels;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.dashboard.panels.overlay.UICRUDOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icons;

public abstract class UICRUDDashboardPanel extends UISidebarDashboardPanel
{
    public UIIcon openOverlay;

    public final UICRUDOverlayPanel overlay;

    public UICRUDDashboardPanel(UIDashboard dashboard)
    {
        super(dashboard);

        this.overlay = this.createOverlayPanel();
        this.openOverlay = new UIIcon(Icons.MORE, (b) -> this.openListOverlay());

        this.iconBar.prepend(this.openOverlay);

        this.keys().register(Keys.OPEN_DATA_MANAGER, () ->
        {
            this.openDataManager();
            UIUtils.playClick();
        });
    }

    public void openListOverlay()
    {
        UIOverlay.addOverlay(this.getContext(), this.overlay);
    }

    protected void openDataManager()
    {
        /* Open the list overlay directly rather than simulating a click on
         * openOverlay: subclasses (film, particle, model editor) pull that icon
         * out of the sidebar, leaving it un-laid-out, so clickItself() would
         * miss its zeroed area and the N keybind would do nothing. */
        if (this.getContext() != null)
        {
            this.openListOverlay();
        }
    }

    protected abstract UICRUDOverlayPanel createOverlayPanel();

    protected abstract IKey getTitle();

    public abstract void pickData(String id);
}