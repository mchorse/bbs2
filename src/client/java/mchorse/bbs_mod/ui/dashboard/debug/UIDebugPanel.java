package mchorse.bbs_mod.ui.dashboard.debug;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.dashboard.panels.UIDashboardPanel;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIPanelBase;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;

/**
 * Development-only dashboard host: {@link UIPanelBase} switches between the gizmo
 * sandbox, the dockable-layout sandbox, and the form-in-scroll sandbox.
 */
public class UIDebugPanel extends UIDashboardPanel
{
    public final UIPanelBase<UIElement> tabs;
    public final UIGizmoDebugPanel gizmo;
    public final UIDockDebugPanel dock;
    public final UIFormScrollDebugPanel formScroll;

    public UIDebugPanel(UIDashboard dashboard)
    {
        super(dashboard);

        this.gizmo = new UIGizmoDebugPanel();
        this.dock = new UIDockDebugPanel();
        this.formScroll = new UIFormScrollDebugPanel();

        this.tabs = new UIPanelBase<>(Direction.TOP)
        {
            @Override
            protected void renderBackground(UIContext context, int x, int y, int w, int h)
            {
                context.batcher.box(x, y, x + w, y + h, BBSColors.a50());
            }
        };
        this.tabs.full(this);
        this.tabs.registerPanel(this.gizmo, IKey.constant("Gizmo"), Icons.ALL_DIRECTIONS);
        this.tabs.registerPanel(this.dock, IKey.constant("Dock layout"), Icons.LAYOUT);
        this.tabs.registerPanel(this.formScroll, IKey.constant("Form scroll"), Icons.BLOCK);
        this.tabs.setPanel(this.gizmo);

        this.add(this.tabs);
    }
}
