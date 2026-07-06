package mchorse.bbs_mod.ui.framework.elements.input;

import mchorse.bbs_mod.settings.values.IValueNotifier;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.panels.UIDashboardPanels;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.UIGizmoTransformEditor;
import mchorse.bbs_mod.ui.utils.GizmoDrag;
import mchorse.bbs_mod.ui.utils.TransformSpace;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.function.Supplier;

/**
 * The full transform widget: the numeric trackpad rows (from {@link UITransform})
 * plus a spaces bar (parent / local / world), sitting on top of the gizmo drag
 * controller ({@link UIGizmoTransformEditor}). This is what editor sidebars
 * embed. Hosts that only need the gizmo, with no numeric UI, use the bare
 * controller directly instead of this widget.
 */
public class UIPropTransform extends UITransform
{
    /* The spaces bar: one square icon per editing space, the active one carries
     * the dashboard-style primary highlight. */
    private UIElement spacesBar;
    private UIIcon spaceParent;
    private UIIcon spaceLocal;
    private UIIcon spaceWorld;
    private boolean spacesBarBackground;

    public UIPropTransform()
    {
        this.spaceParent = new UIIcon(Icons.ALL_DIRECTIONS, (b) -> this.setSpace(TransformSpace.PARENT));
        this.spaceParent.tooltip(UIKeys.TRANSFORMS_CONTEXT_SWITCH_GLOBAL);
        this.spaceLocal = new UIIcon(Icons.MINIMIZE, (b) -> this.setSpace(TransformSpace.LOCAL));
        this.spaceLocal.tooltip(UIKeys.TRANSFORMS_CONTEXT_SWITCH_LOCAL);
        this.spaceWorld = new UIIcon(Icons.GLOBE, (b) -> this.setSpace(TransformSpace.WORLD));
        this.spaceWorld.tooltip(UIKeys.TRANSFORMS_CONTEXT_SWITCH_WORLD);

        this.spacesBar = new UIElement();
        this.spacesBar.h(UIConstants.CONTROL_HEIGHT).row(0).resize();
        this.spacesBar.add(this.spaceParent, this.spaceLocal, this.spaceWorld);

        this.prepend(this.spacesBar);
        this.h(4 * UIConstants.CONTROL_HEIGHT);
    }

    /** Give the spaces bar a backdrop — for hosts where the panel floats over the preview. */
    public UIPropTransform barBackground()
    {
        this.spacesBarBackground = true;

        return this;
    }

    /* Covariant overrides so the fluent builders keep the widget type for host chains. */

    @Override
    public UIPropTransform callbacks(Supplier<IValueNotifier> notifier)
    {
        super.callbacks(notifier);

        return this;
    }

    @Override
    public UIPropTransform callbacks(Runnable pre, Runnable post)
    {
        super.callbacks(pre, post);

        return this;
    }

    @Override
    public UIPropTransform hotkeyDrag(Supplier<GizmoDrag> supplier)
    {
        super.hotkeyDrag(supplier);

        return this;
    }

    @Override
    public UIPropTransform editStart(Runnable callback)
    {
        super.editStart(callback);

        return this;
    }

    @Override
    public UIPropTransform enableHotkeys()
    {
        super.enableHotkeys();

        return this;
    }

    @Override
    public UIPropTransform enableHotkeys(Supplier<Boolean> enabled)
    {
        super.enableHotkeys(enabled);

        /* The cycle-space hotkey lives here rather than on the bare controller,
         * next to the spaces bar that shows which space is active. */
        this.keys().register(Keys.TRANSFORMATIONS_TOGGLE_SPACE, () ->
        {
            this.toggleSpace();
            UIUtils.playClick();
        }).strict().active(enabled).category(UIKeys.TRANSFORMS_KEYS_CATEGORY);

        return this;
    }

    private UIIcon activeSpaceIcon()
    {
        TransformSpace space = this.getSpace();

        if (space == TransformSpace.LOCAL) return this.spaceLocal;
        if (space == TransformSpace.WORLD) return this.spaceWorld;

        return this.spaceParent;
    }

    @Override
    public void render(UIContext context)
    {
        if (this.spacesBarBackground)
        {
            this.spacesBar.area.render(context.batcher, Colors.A50);
        }

        UIDashboardPanels.renderHighlight(context.batcher, this.activeSpaceIcon().area, Direction.BOTTOM);

        super.render(context);
    }
}
