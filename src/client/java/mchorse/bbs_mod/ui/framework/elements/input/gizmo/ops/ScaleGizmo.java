package mchorse.bbs_mod.ui.framework.elements.input.gizmo.ops;

import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.data.GizmoContext;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.data.GizmoDragState;
import mchorse.bbs_mod.ui.utils.GizmoDrag;
import mchorse.bbs_mod.utils.Axis;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * The scale gizmo family: dragging a handle scales the object by the ratio of the cursor's projection
 * onto that handle now versus at anchor time (axis/plane constrained), while the uniform all-axes
 * scale uses the cursor's on-screen distance to the gizmo origin as its lever. The shared basis/anchor
 * live in {@link GizmoDragState}; the start scale and the all-axes lever are private here.
 */
public class ScaleGizmo implements GizmoGesture
{
    /** Scale at the moment the drag anchored — the "1.0" the ratio multiplies. */
    private final Vector3f dragStartScale = new Vector3f();
    /** Cursor's pixel distance to the projected gizmo origin at the start of an all-axes scale. */
    private float scaleAllStartDist;

    @Override
    public void begin(GizmoContext ctx, int mouseX, int mouseY)
    {
        if (ctx.isAllAxesScale())
        {
            this.beginAll(ctx, mouseX, mouseY);
        }
        else
        {
            this.beginAxis(ctx, mouseX, mouseY);
        }
    }

    @Override
    public void apply(GizmoContext ctx, int mouseX, int mouseY)
    {
        if (ctx.isAllAxesScale())
        {
            this.applyAll(ctx, mouseX, mouseY);

            return;
        }

        GizmoDrag drag = ctx.getDrag();
        GizmoDragState state = ctx.dragState();
        Vector3d hit = new Vector3d();

        if (!drag.intersectPlane(mouseX, mouseY, state.dragPlaneNormal, hit))
        {
            return;
        }

        this.applyAxis(ctx, hit);
    }

    /**
     * Anchor a scale drag on a plane that contains the picked axis and faces the camera. The cursor's
     * projection onto that axis at start defines the "1.0" lever for the ratio computed in {@link #applyAxis}.
     */
    private void beginAxis(GizmoContext ctx, int mouseX, int mouseY)
    {
        GizmoDrag drag = ctx.getDrag();
        GizmoDragState state = ctx.dragState();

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

        if (!drag.intersectPlane(mouseX, mouseY, state.dragPlaneNormal, state.dragStartHit))
        {
            ctx.setDragHasStart(false);

            return;
        }

        this.dragStartScale.set(ctx.getTransform().scale);
        ctx.setDragHasStart(true);
    }

    /**
     * Anchor a uniform (all-axes) scale: the lever is the cursor's on-screen distance to the projected
     * gizmo origin, so the gesture reads the same from any camera angle. A cursor wrap re-invokes this,
     * re-anchoring the lever at the current distance and scale, so the ratio continues seamlessly.
     */
    private void beginAll(GizmoContext ctx, int mouseX, int mouseY)
    {
        GizmoDrag drag = ctx.getDrag();
        GizmoDragState state = ctx.dragState();

        if (!drag.projectToScreen(drag.gizmoOrigin, state.dragScreenCenter))
        {
            ctx.setDragHasStart(false);

            return;
        }

        float dx = mouseX - state.dragScreenCenter.x;
        float dy = mouseY - state.dragScreenCenter.y;
        float dist = (float) Math.sqrt(dx * dx + dy * dy);

        /* Grabbing at the pivot itself leaves no lever to divide by. */
        if (dist < 1F)
        {
            ctx.setDragHasStart(false);

            return;
        }

        this.scaleAllStartDist = dist;
        this.dragStartScale.set(ctx.getTransform().scale);
        ctx.setDragHasStart(true);
    }

    /**
     * Scale by the ratio of cursor-to-origin distances along the active axis. The lever picked at drag
     * start defines 1.0; pulling further multiplies the scale, dragging closer shrinks it. Falls back to
     * an additive delta if the starting projection is too small to safely divide by.
     */
    private void applyAxis(GizmoContext ctx, Vector3d hit)
    {
        Axis axis = ctx.getAxis();
        Axis axis2 = ctx.getAxis2();
        boolean all = Window.isCtrlPressed() && ctx.ctrlScalesAllAxes();
        Vector3f s = new Vector3f(this.dragStartScale);

        this.applyScaleAxis(ctx, hit, axis, all, s);

        if (axis2 != null)
        {
            this.applyScaleAxis(ctx, hit, axis2, all, s);
        }

        if (ctx.isSnappingScale())
        {
            if (all || axis == Axis.X || axis2 == Axis.X) s.x = (float) ctx.snapScaleGrid(s.x);
            if (all || axis == Axis.Y || axis2 == Axis.Y) s.y = (float) ctx.snapScaleGrid(s.y);
            if (all || axis == Axis.Z || axis2 == Axis.Z) s.z = (float) ctx.snapScaleGrid(s.z);
        }

        ctx.setS(null, s.x, s.y, s.z);
    }

    private void applyScaleAxis(GizmoContext ctx, Vector3d hit, Axis currentAxis, boolean all, Vector3f s)
    {
        GizmoDrag drag = ctx.getDrag();
        GizmoDragState state = ctx.dragState();

        Vector3f axisDir = state.dragWorldBasis.getColumn(currentAxis.ordinal(), new Vector3f());

        if (axisDir.lengthSquared() < 1.0E-8F)
        {
            return;
        }

        axisDir.normalize();

        double rx = hit.x - drag.gizmoOrigin.x;
        double ry = hit.y - drag.gizmoOrigin.y;
        double rz = hit.z - drag.gizmoOrigin.z;
        float currentProj = (float) (rx * axisDir.x + ry * axisDir.y + rz * axisDir.z);

        double srx = state.dragStartHit.x - drag.gizmoOrigin.x;
        double sry = state.dragStartHit.y - drag.gizmoOrigin.y;
        double srz = state.dragStartHit.z - drag.gizmoOrigin.z;
        float startProj = (float) (srx * axisDir.x + sry * axisDir.y + srz * axisDir.z);

        float delta = currentProj - startProj;

        if (Math.abs(startProj) < 1.0E-4F)
        {
            if (all || currentAxis == Axis.X) s.x += delta;
            if (all || currentAxis == Axis.Y) s.y += delta;
            if (all || currentAxis == Axis.Z) s.z += delta;
        }
        else
        {
            float ratio = currentProj / startProj;

            if (all || currentAxis == Axis.X) s.x *= ratio;
            if (all || currentAxis == Axis.Y) s.y *= ratio;
            if (all || currentAxis == Axis.Z) s.z *= ratio;
        }
    }

    /**
     * Scale every axis by the ratio of the cursor's current distance to the projected gizmo origin over
     * the distance at anchor time — pull away to grow, drag toward the pivot to shrink.
     */
    private void applyAll(GizmoContext ctx, int mouseX, int mouseY)
    {
        GizmoDragState state = ctx.dragState();

        float dx = mouseX - state.dragScreenCenter.x;
        float dy = mouseY - state.dragScreenCenter.y;
        float ratio = (float) Math.sqrt(dx * dx + dy * dy) / this.scaleAllStartDist;

        Vector3f s = new Vector3f(this.dragStartScale).mul(ratio);

        if (ctx.isSnappingScale())
        {
            s.x = (float) ctx.snapScaleGrid(s.x);
            s.y = (float) ctx.snapScaleGrid(s.y);
            s.z = (float) ctx.snapScaleGrid(s.z);
        }

        ctx.setS(null, s.x, s.y, s.z);
    }
}
