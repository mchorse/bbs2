package mchorse.bbs_mod.ui.framework.elements.input.gizmo.ops;

import mchorse.bbs_mod.ui.framework.elements.input.gizmo.data.GizmoContext;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.data.GizmoDragState;

/**
 * One interactive transform gesture family (translate, scale, rotate) driven by cursor motion. A
 * gesture is a stateless-ish strategy over a {@link GizmoContext}: it anchors at a cursor position,
 * then maps subsequent motion onto the host's transform. Any start-state private to the family lives
 * on the gesture; state shared across families (or read by the renderer) lives in {@link GizmoDragState}.
 */
public interface GizmoGesture
{
    /**
     * Anchor the gesture at the cursor, capturing whatever start-state it needs and recording whether
     * the anchor is valid via {@link GizmoContext#setDragHasStart(boolean)}.
     */
    void begin(GizmoContext ctx, int mouseX, int mouseY);

    /** Map this frame's cursor position onto the transform. */
    void apply(GizmoContext ctx, int mouseX, int mouseY);
}
