package mchorse.bbs_mod.ui.dashboard.debug;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.pose.Transform;

/**
 * Gizmo + stencil + Jacobian sandbox (dev). Two pickable blocks; G/S/R edits the selection.
 */
public class UIGizmoDebugPanel extends UIElement
{
    public final Transform[] transforms = {
        new Transform(),
        new Transform()
    };

    public final UIPropTransform transformEditor = new UIPropTransform();
    public final UIGizmoDebugRenderer renderer;

    private final UILabel selectionLabel;

    public UIGizmoDebugPanel()
    {
        super();

        this.transforms[1].translate.set(2F, 0F, 0F);

        this.renderer = new UIGizmoDebugRenderer(this.transformEditor, this.transforms);
        this.renderer.full(this);
        this.renderer.onSelectionChanged(this::refreshSelectionLabel);

        this.transformEditor.setTransform(this.transforms[0]);
        this.transformEditor.enableHotkeys();
        this.transformEditor.hotkeyDrag(this.renderer::buildGizmoDrag);

        UILabel title = UI.label(IKey.constant("Gizmo debug"));
        UILabel hint = UI.label(IKey.constant("Click block · G/S/R · Q · F8 · Alt")).color(Colors.GRAY);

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

        UIElement sidebarBg = new UIElement()
        {
            @Override
            public void render(UIContext context)
            {
                this.area.render(context.batcher, BBSColors.a50());

                super.render(context);
            }
        };
        sidebarBg.relative(this).x(1F, -190).y(0).w(190).h(1F);
        sidebar.full(sidebarBg);
        sidebarBg.add(sidebar);

        this.add(this.renderer, sidebarBg);
    }

    private void refreshSelectionLabel(int index)
    {
        String name = index == 0 ? "grass" : "oak log";

        this.selectionLabel.label = IKey.constant("Selected: " + (index + 1) + " (" + name + ")");
    }
}
