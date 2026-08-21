package mchorse.bbs_mod.ui.framework.elements.input.gizmo.data;

import mchorse.bbs_mod.ui.framework.elements.input.gizmo.UIGizmoTransformEditor;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.ops.RotateKind;
import mchorse.bbs_mod.ui.utils.GizmoDrag;
import mchorse.bbs_mod.utils.Axis;
import mchorse.bbs_mod.utils.pose.Transform;

/**
 * The live gesture state of a single gizmo edit: which operation is running (mode), what it is
 * constrained to (axis/axis2, rotation flavour, the screen-space and uniform-scale flags), the drag
 * it manipulates, the cursor anchor and the cached start transform it composes onto. A single
 * instance lives on {@link UIGizmoTransformEditor}, which reads and mutates these fields directly and
 * exposes the needed ones through {@link GizmoContext}. Public mutable fields follow the same idiom
 * the rest of the transform code already uses (see {@link GizmoDragState}).
 *
 * <p>Extracting it keeps the element itself thin: the seven {@code enable…} starters all funnel
 * through {@link #begin} instead of each re-assigning the same block of fields, and the pure
 * queries over this state ({@link #isSphereRotate}, {@link #isViewRotate}, {@link #useRayDrag})
 * live here rather than on the widget.</p>
 */
public class GizmoEditSession
{
    /** Whether a gesture is currently live. */
    public boolean editing;

    /** The operation: 0 translate, 1 scale, 2 rotate. */
    public int mode;

    /** The primary axis constraint (and the optional second one for plane gestures). */
    public Axis axis = Axis.X;
    public Axis axis2;

    /** Which rotation flavour the active drag performs (axis ring / trackball / arcball / view). */
    public RotateKind rotateKind = RotateKind.AXIS;

    /** Screen-space (view-plane) translate: movement is along the camera's right/up axes. */
    public boolean translateScreen;

    /** Uniform (all-axes) scale: the cursor's on-screen distance to the projected origin is the lever. */
    public boolean scaleAll;

    /** Whether the gesture was started by a keybind (numeric input + accept/reject overlay ride on this). */
    public boolean hotkeyMode;

    /** Whether the active drag captured a valid start anchor this frame. */
    public boolean dragHasStart;

    /** The drag currently being manipulated (camera/gizmo geometry for the picking math). */
    public GizmoDrag drag;

    /** Last cursor position, the anchor for the cursor-delta fallback. */
    public int lastX;
    public int lastY;

    /** Trackball numeric target: {@link Axis#X} = horizontal (screen-up axis), {@link Axis#Y} = vertical (screen-right axis). */
    public Axis trackballAxis = Axis.X;

    /** The cached start transform the drag composes onto. */
    public final Transform cache = new Transform();

    /**
     * Arm the session for a new gesture, setting the constraint/flavour fields in one shot. The
     * caller anchors the drag afterwards (ray or sphere); {@link #dragHasStart} and
     * {@link #trackballAxis} are left untouched (the sphere starters reset the latter themselves).
     */
    public void begin(int mode, Axis axis, Axis axis2, RotateKind rotateKind,
        boolean translateScreen, boolean scaleAll, boolean hotkeyMode, GizmoDrag drag, int lastX, int lastY)
    {
        this.editing = true;
        this.mode = mode;
        this.axis = axis;
        this.axis2 = axis2;
        this.rotateKind = rotateKind;
        this.translateScreen = translateScreen;
        this.scaleAll = scaleAll;
        this.hotkeyMode = hotkeyMode;
        this.drag = drag;
        this.lastX = lastX;
        this.lastY = lastY;
    }

    /**
     * Clear the gesture-defining fields when an edit ends. Leaves {@link #axis}, {@link #mode},
     * {@link #lastX}/{@link #lastY}, {@link #trackballAxis} and {@link #cache} as they were, so the
     * next gesture resumes from the last constraint.
     */
    public void reset()
    {
        this.editing = false;
        this.axis2 = null;
        this.hotkeyMode = false;
        this.rotateKind = RotateKind.AXIS;
        this.translateScreen = false;
        this.scaleAll = false;
        this.drag = null;
        this.dragHasStart = false;
    }

    /** Whether the active rotation is one of the sphere's kinds (trackball or arcball). */
    public boolean isSphereRotate()
    {
        return this.rotateKind == RotateKind.TRACKBALL || this.rotateKind == RotateKind.ARCBALL;
    }

    public boolean isViewRotate()
    {
        return this.rotateKind == RotateKind.VIEW;
    }

    /**
     * Whether the gesture drives the gizmo by ray-casting the rendered handles rather than the
     * cursor-delta fallback: a live drag exists and the gesture isn't a plane/free rotation (which
     * the trackball still ray-drives).
     */
    public boolean useRayDrag()
    {
        return this.drag != null && (this.mode != 2 || this.axis2 == null || this.rotateKind == RotateKind.TRACKBALL);
    }
}
