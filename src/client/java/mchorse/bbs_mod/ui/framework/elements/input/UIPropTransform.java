package mchorse.bbs_mod.ui.framework.elements.input;

import mchorse.bbs_mod.settings.values.IValueNotifier;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.UIGizmoTransformEditor;
import mchorse.bbs_mod.ui.utils.GizmoDrag;
import mchorse.bbs_mod.ui.utils.UIUtils;

import java.util.function.Supplier;

/**
 * The full transform widget: the numeric trackpad rows (from {@link UITransform})
 * sitting on top of the gizmo drag controller ({@link UIGizmoTransformEditor}).
 * This is what editor sidebars embed. Hosts that only need the gizmo, with no
 * numeric UI, use the bare controller directly instead of this widget.
 *
 * The editing space (parent / local / world) has no on-screen switch here; it is
 * cycled with the {@link Keys#TRANSFORMATIONS_TOGGLE_SPACE} hotkey and shared
 * through {@link UIGizmoTransformEditor#getSpace()}.
 */
public class UIPropTransform extends UITransform
{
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
    public UIPropTransform editEnd(Runnable callback)
    {
        super.editEnd(callback);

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

        /* The cycle-space hotkey lives on the full widget rather than on the bare
         * controller, alongside the other numeric-panel hotkeys. */
        this.keys().register(Keys.TRANSFORMATIONS_TOGGLE_SPACE, () ->
        {
            this.toggleSpace();
            UIUtils.playClick();
        }).strict().active(enabled).category(UIKeys.TRANSFORMS_KEYS_CATEGORY);

        return this;
    }
}
