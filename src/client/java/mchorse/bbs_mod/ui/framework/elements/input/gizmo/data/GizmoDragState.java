package mchorse.bbs_mod.ui.framework.elements.input.gizmo.data;

import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.ops.GizmoGesture;
import org.joml.Matrix3f;
import org.joml.Vector2f;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * Per-drag scratch shared across the gizmo gesture families (and read by the gizmo renderer): the
 * basis and anchor a live drag captures at its start. A single instance lives on {@link UIPropTransform}
 * and is handed to each {@link GizmoGesture} through the {@link GizmoContext}. Public mutable fields
 * follow the same idiom the rest of the transform code already uses.
 */
public class GizmoDragState
{
    /**
     * World-space direction (with scale) for one unit of drag along each gizmo handle. Columns
     * correspond to the axis being dragged; used to project the cursor's world delta onto the handle.
     */
    public final Matrix3f dragWorldBasis = new Matrix3f();

    /**
     * The same handle directions expressed in {@code transform.translate} units (the world basis
     * pushed through the inverse translate Jacobian). Together with {@link #dragWorldBasis} it maps
     * world cursor motion onto the change of {@code transform.translate}, whatever units it is in.
     */
    public final Matrix3f dragTranslateBasis = new Matrix3f();

    /** Normal of the plane the cursor ray intersects for the active drag. */
    public final Vector3f dragPlaneNormal = new Vector3f();

    /** World-space point where the drag began (cursor ray ∩ the drag plane). */
    public final Vector3d dragStartHit = new Vector3d();

    /** Projected gizmo origin in viewport pixels, captured at drag start (all-axes scale, rotation rings). */
    public final Vector2f dragScreenCenter = new Vector2f();

    /* Rotation scratch shared with the numeric-apply path and the gizmo renderer's drag feedback. */

    /** World-space direction of the active rotation handle, captured at drag start. */
    public final Vector3f dragAxisDir = new Vector3f();

    /** Axis the rotation composes about, in the bone's parent frame, captured at drag start. */
    public final Vector3f rotateParentAxis = new Vector3f();

    /** Original unit ring direction (perpendicular to the rotation axis) at the very start of the drag. */
    public final Vector3f initialDragRingVec = new Vector3f();

    /** Total signed degrees swept so far this rotation drag (feeds the pie preview and the snap). */
    public float accumulatedRotateDeg;

    /** Screen right/up axes in the bone's parent frame, captured at sphere-drag start (shared with numeric input). */
    public final Vector3f trackballRightLocal = new Vector3f();
    public final Vector3f trackballUpLocal = new Vector3f();
}
