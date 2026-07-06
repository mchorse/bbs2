package mchorse.bbs_mod.ui.framework.elements.input.gizmo.ops;

import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.data.GizmoContext;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.data.GizmoDragState;
import mchorse.bbs_mod.ui.utils.GizmoDrag;
import mchorse.bbs_mod.utils.Axis;
import mchorse.bbs_mod.utils.pose.Transform;
import org.joml.Matrix3f;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * The translate gizmo family: dragging the object along the gizmo handles (axis or plane constrained),
 * the camera-facing screen-space grab, and the mouse-wheel depth push during that grab. The shared
 * basis/anchor live in {@link GizmoDragState}; the translate-only screen Jacobian and start position
 * are private here.
 */
public class TranslateGizmo implements GizmoGesture
{
    /** Fraction of the camera-to-gizmo distance the object moves in depth per wheel notch
     *  during a screen-space grab (Alt divides it by 5, Ctrl multiplies it by 5). */
    private static final float DEPTH_WHEEL_FACTOR = 0.05F;

    /** World→translate map (inverse of the translate Jacobian) captured for the active screen-space
     *  grab, so the mouse-wheel depth move can convert a world step into {@code transform.translate}. */
    private final Matrix3f dragScreenInverseJacobian = new Matrix3f();
    private final Vector3f dragStartTranslate = new Vector3f();

    @Override
    public void begin(GizmoContext ctx, int mouseX, int mouseY)
    {
        if (ctx.isScreenTranslate())
        {
            this.beginScreen(ctx, mouseX, mouseY);

            return;
        }

        GizmoDrag drag = ctx.getDrag();
        GizmoDragState state = ctx.dragState();

        /* The handles drag along the axes the gizmo is rendered with — the
         * viewport orients those by the active space (parent frame in GLOBAL,
         * the bone's own frame in LOCAL), so the math here is space-agnostic.
         * Pushing them through the inverse Jacobian recovers the matching
         * change in translate-space, whatever units translate is in. */
        Matrix3f inverse = new Matrix3f(drag.translateJacobian);

        if (Math.abs(inverse.determinant()) < 1.0E-8F)
        {
            inverse.identity();
        }
        else
        {
            inverse.invert();
        }

        state.dragTranslateBasis.set(inverse).mul(drag.gizmoWorldAxes);
        state.dragWorldBasis.set(drag.gizmoWorldAxes);

        Axis axis = ctx.getAxis();
        Axis axis2 = ctx.getAxis2();

        if (axis2 == null)
        {
            drag.planeNormalForAxis(mouseX, mouseY, state.dragWorldBasis, axis, state.dragPlaneNormal);
        }
        else
        {
            drag.planeNormalForPlane(state.dragWorldBasis, axis, axis2, state.dragPlaneNormal);
        }

        this.dragStartTranslate.set(ctx.getTransform().translate);
        ctx.setDragHasStart(drag.intersectPlane(mouseX, mouseY, state.dragPlaneNormal, state.dragStartHit));
    }

    /**
     * Anchor a screen-space translate. The drag plane is the one facing the camera (normal = camera
     * forward), and the two move directions are the camera's world right/up axes recovered from the
     * rotation-only view matrix. Pushed through the inverse translate Jacobian they map cursor motion
     * in the view plane straight onto {@code transform.translate}, regardless of the local/global
     * toggle (screen space is camera-relative by definition). {@link #apply} then addresses those two
     * camera directions as {@code axis = X}, {@code axis2 = Y}.
     */
    private void beginScreen(GizmoContext ctx, int mouseX, int mouseY)
    {
        GizmoDrag drag = ctx.getDrag();
        GizmoDragState state = ctx.dragState();

        Matrix3f invView = drag.view.get3x3(new Matrix3f());

        if (Math.abs(invView.determinant()) < 1.0E-8F)
        {
            ctx.setDragHasStart(false);

            return;
        }

        invView.invert();

        Vector3f right = invView.getColumn(0, new Vector3f());
        Vector3f up = invView.getColumn(1, new Vector3f());
        Vector3f forward = invView.getColumn(2, new Vector3f());

        if (right.lengthSquared() < 1.0E-8F || up.lengthSquared() < 1.0E-8F || forward.lengthSquared() < 1.0E-8F)
        {
            ctx.setDragHasStart(false);

            return;
        }

        right.normalize();
        up.normalize();
        forward.normalize();

        Matrix3f cameraBasis = new Matrix3f();

        cameraBasis.setColumn(0, right);
        cameraBasis.setColumn(1, up);
        cameraBasis.setColumn(2, forward);

        Matrix3f inverse = new Matrix3f(drag.translateJacobian);

        if (Math.abs(inverse.determinant()) < 1.0E-8F)
        {
            inverse.identity();
        }
        else
        {
            inverse.invert();
        }

        state.dragTranslateBasis.set(inverse).mul(cameraBasis);
        this.dragScreenInverseJacobian.set(inverse);
        state.dragWorldBasis.set(cameraBasis);
        state.dragPlaneNormal.set(forward);

        this.dragStartTranslate.set(ctx.getTransform().translate);
        ctx.setDragHasStart(drag.intersectPlane(mouseX, mouseY, state.dragPlaneNormal, state.dragStartHit));
    }

    @Override
    public void apply(GizmoContext ctx, int mouseX, int mouseY)
    {
        GizmoDrag drag = ctx.getDrag();
        GizmoDragState state = ctx.dragState();
        Vector3d hit = new Vector3d();

        if (!drag.intersectPlane(mouseX, mouseY, state.dragPlaneNormal, hit))
        {
            return;
        }

        Vector3f delta = new Vector3f(
            (float) (hit.x - state.dragStartHit.x),
            (float) (hit.y - state.dragStartHit.y),
            (float) (hit.z - state.dragStartHit.z)
        );

        Vector3f result = new Vector3f();

        this.accumulateAlongAxis(ctx, delta, ctx.getAxis(), result);

        if (ctx.getAxis2() != null)
        {
            this.accumulateAlongAxis(ctx, delta, ctx.getAxis2(), result);
        }

        ctx.setT(null,
            this.dragStartTranslate.x + result.x,
            this.dragStartTranslate.y + result.y,
            this.dragStartTranslate.z + result.z
        );
    }

    private void accumulateAlongAxis(GizmoContext ctx, Vector3f delta, Axis axis, Vector3f out)
    {
        GizmoDragState state = ctx.dragState();
        Vector3f worldAxis = new Vector3f();

        state.dragWorldBasis.getColumn(axis.ordinal(), worldAxis);

        float lenSq = worldAxis.lengthSquared();

        if (lenSq < 1.0E-12F)
        {
            return;
        }

        float t = worldAxis.dot(delta) / lenSq;

        Vector3f translateAxis = new Vector3f();

        state.dragTranslateBasis.getColumn(axis.ordinal(), translateAxis);

        /* Snap the distance moved along the handle in translate units, so the
         * step means the same thing whatever frame the handle works in. */
        if (ctx.isSnappingTranslate())
        {
            float length = translateAxis.length();

            if (length > 1.0E-8F)
            {
                t = (float) (ctx.snapTranslateGrid(t * length) / length);
            }
        }

        out.add(translateAxis.mul(t));
    }

    /**
     * Push the object toward or away from the camera with the mouse wheel during a screen-space grab.
     * One notch scales its distance from the camera by a fraction (Alt divides the step by 5 for fine
     * control, Ctrl multiplies it by 5 for coarse).
     *
     * <p>The object moves along its own camera-to-object ray, so its on-screen position is preserved
     * (only the depth/size changes) — moving along the camera forward axis instead would drift the
     * object across the screen. The drag plane is slid with the object and re-anchored, so the in-plane
     * drag keeps tracking the cursor at the new depth without the perspective mismatch that otherwise
     * makes it overshoot/lag.
     *
     * @return {@code true} when the wheel was consumed as depth (i.e. a screen-space grab is live), so
     *         callers can fall back to their default scroll handling.
     */
    public boolean scrollDepth(GizmoContext ctx, UIContext context)
    {
        if (!ctx.isEditing() || !ctx.isScreenTranslate() || !ctx.hasDragStart() || ctx.getTransform() == null)
        {
            return false;
        }

        /* Re-acquire the drag from the freshly rendered gizmo (as if the grab were just
         * triggered): its origin is then the object's authoritative current world
         * position, instead of a snapshot reconstruction that drifts. Rebuild the
         * screen-drag basis/anchors on it so the depth ray and the in-plane plane stay
         * aligned with where the object actually is. */
        GizmoDrag drag = ctx.refreshDrag();

        if (drag == null)
        {
            return true;
        }

        this.beginScreen(ctx, context.mouseX, context.mouseY);

        GizmoDragState state = ctx.dragState();
        Transform transform = ctx.getTransform();

        Vector3d ray = new Vector3d(drag.gizmoOrigin).sub(drag.cameraOrigin);
        double distance = ray.length();

        if (distance < 1.0E-4)
        {
            return true;
        }

        ray.div(distance);

        float step = GizmoContext.applyStepModifiers((float) (context.mouseWheel * distance * DEPTH_WHEEL_FACTOR));

        /* Move along the camera->object ray (preserves screen position), in translate units. */
        Vector3f translateStep = this.dragScreenInverseJacobian.transform(
            new Vector3f((float) (ray.x * step), (float) (ray.y * step), (float) (ray.z * step))
        );

        ctx.setT(null,
            transform.translate.x + translateStep.x,
            transform.translate.y + translateStep.y,
            transform.translate.z + translateStep.z
        );

        /* Slide the drag plane to the new depth and re-anchor so the in-plane drag continues. */
        drag.gizmoOrigin.add(ray.x * step, ray.y * step, ray.z * step);
        this.dragStartTranslate.set(transform.translate);
        drag.intersectPlane(context.mouseX, context.mouseY, state.dragPlaneNormal, state.dragStartHit);

        ctx.setTransform(transform);

        return true;
    }
}
