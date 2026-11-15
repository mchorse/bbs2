package mchorse.bbs_mod.ui.framework.elements.input.gizmo.data;

import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.ops.GizmoGesture;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.ops.RotateKind;
import mchorse.bbs_mod.ui.utils.GizmoDrag;
import mchorse.bbs_mod.ui.utils.TransformSpace;
import mchorse.bbs_mod.utils.Axis;
import mchorse.bbs_mod.utils.pose.Transform;
import org.joml.Vector3f;

/**
 * The narrow surface a gizmo gesture ({@link GizmoGesture}) is allowed to touch on its host editor:
 * the live drag and transform, the active axis constraint, the apply hooks and the shared drag
 * scratch. {@link UIPropTransform} implements it; a gesture never sees the rest of the editor.
 */
public interface GizmoContext
{
    /** Per-drag scratch shared across gesture families. */
    GizmoDragState dragState();

    /** The drag currently being manipulated (camera/gizmo geometry for the picking math). */
    GizmoDrag getDrag();

    /** Re-acquire the drag from the host's hotkey supplier (assigning it), or the current one if none. */
    GizmoDrag refreshDrag();

    Transform getTransform();

    Axis getAxis();

    Axis getAxis2();

    boolean isEditing();

    boolean isScreenTranslate();

    /** Whether the active drag captured a valid start anchor this frame. */
    boolean hasDragStart();

    /** Record whether the active drag anchored validly (drives the apply/dispatch guards). */
    void setDragHasStart(boolean value);

    /** Whether the uniform (all-axes) scale gesture is active rather than an axis/plane scale. */
    boolean isAllAxesScale();

    /** Whether holding Ctrl during a scale drag coerces it to all axes (off in the model editor). */
    boolean ctrlScalesAllAxes();

    void setT(Axis axis, double x, double y, double z);

    void setS(Axis axis, double x, double y, double z);

    void setTransform(Transform transform);

    /** Whether translate snapping is currently enabled (the snap toggle). */
    boolean isSnappingTranslate();

    /** Snap a distance in translate units onto the configured translate grid. */
    double snapTranslateGrid(double value);

    /** Whether scale snapping is currently enabled (the snap toggle). */
    boolean isSnappingScale();

    /** Snap a scale factor onto the configured scale grid. */
    double snapScaleGrid(double value);

    /** Which rotation flavour the active drag performs (axis ring / trackball / arcball / view). */
    RotateKind getRotateKind();

    /** Whether the active rotation is a sphere drag (trackball or arcball). */
    boolean isSphereRotate();

    /** The active editing space (world / parent / local). */
    TransformSpace getSpace();

    /** The cached start transform the drag composes onto. */
    Transform getCache();

    void setR(Axis axis, double x, double y, double z);

    /** The rotation (radians) the viewport shows for a stored rotation, see {@link GizmoDrag#gain}. */
    Vector3f compositeRotate(Vector3f stored);

    /** The scale the viewport shows for a stored scale, see {@link GizmoDrag#gain}. */
    Vector3f compositeScale(Vector3f stored);

    /** Write a composite rotation (degrees) as the stored value that shows it. */
    void setCompositeR(double x, double y, double z);

    /** Write a composite scale as the stored value that shows it. */
    void setCompositeS(double x, double y, double z);

    /** Compose a turn of {@code degrees} about a fixed parent-frame axis onto the cached start orientation. */
    void applyAxisRotation(double degrees, Vector3f parentAxis);

    /** Snap a rotation angle onto the configured grid when axis-ring snapping is active, else return it. */
    double snapGizmoValue(double value);

    /** Alt makes a wheel/gizmo step fine (÷5), Ctrl makes it coarse (×5); both or neither leave it as-is. */
    static float applyStepModifiers(float step)
    {
        if (Window.isAltPressed()) step /= 5F;
        if (Window.isCtrlPressed()) step *= 5F;

        return step;
    }
}
