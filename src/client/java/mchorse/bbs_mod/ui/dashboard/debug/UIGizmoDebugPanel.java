package mchorse.bbs_mod.ui.dashboard.debug;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.dashboard.panels.UIDashboardPanel;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.pose.Transform;

/**
 * Development-only sandbox for the gizmo + stencil + Jacobian pipeline.
 *
 * <p>Two pickable blocks (grass + oak log), each with its own transform. Click a
 * block to select it; G/S/R and the gizmo edit the selection. Q cycles space,
 * F8 toggles axes, Alt hides the gizmo.</p>
 */
public class UIGizmoDebugPanel extends UIDashboardPanel
{
    public final Transform[] transforms = {
        new Transform(),
        new Transform()
    };

    public final UIPropTransform transformEditor = new UIPropTransform();
    public final UIGizmoDebugRenderer renderer;

    private final UILabel selectionLabel;

    public UIGizmoDebugPanel(UIDashboard dashboard)
    {
        super(dashboard);

        /* Offset the second block so both are visible and easy to click. */
        this.transforms[1].translate.set(2F, 0F, 0F);

        this.renderer = new UIGizmoDebugRenderer(this.transformEditor, this.transforms);
        this.renderer.full(this);
        this.renderer.onSelectionChanged(this::refreshSelectionLabel);

        this.transformEditor.setTransform(this.transforms[0]);
        this.transformEditor.enableHotkeys();
        this.transformEditor.hotkeyDrag(this.renderer::buildGizmoDrag);

        UILabel title = UI.label(IKey.constant("Gizmo debug (dev)"));
        UILabel hint = UI.label(IKey.constant("Click block to select · G/S/R · Q · F8 · Alt")).color(Colors.GRAY);

        this.selectionLabel = UI.label(IKey.constant("")).color(Colors.LIGHTER_GRAY);
        this.refreshSelectionLabel(0);

        UIScrollView sidebar = UI.scrollView(
            UIConstants.MARGIN,
            UIConstants.SCROLL_PADDING,
            title,
            hint,
            this.selectionLabel,
            this.transformEditor
        );
        sidebar.scroll.cancelScrolling();

        this.add(this.renderer);
    }

    private void refreshSelectionLabel(int index)
    {
        String name = index == 0 ? "grass" : "oak log";

        this.selectionLabel.label = IKey.constant("Selected: " + (index + 1) + " (" + name + ")");
    }
}
