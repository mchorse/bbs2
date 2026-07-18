package mchorse.bbs_mod.ui.framework.elements.input.gizmo.ops;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.data.GizmoContext;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.data.GizmoDragState;
import mchorse.bbs_mod.ui.utils.Gizmo;
import mchorse.bbs_mod.ui.utils.GizmoDrag;
import mchorse.bbs_mod.ui.utils.TransformSpace;
import mchorse.bbs_mod.utils.Axis;
import mchorse.bbs_mod.utils.MathUtils;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector2f;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * The rotate gizmo family and its four flavours ({@link RotateKind}): the per-axis screen ring, the
 * Blender-style trackball, the grip-a-point arcball, and the view-plane ring. {@link #begin}/{@link
 * #apply} dispatch on the host's active {@link RotateKind}. The renderer-facing and numeric-shared
 * scratch (axis dir, parent axis, accumulated sweep, screen right/up) lives in {@link GizmoDragState};
 * the per-flavour anchor state (trackball offsets, arcball arc, screen angle) is private here.
 */
public class RotateGizmo implements GizmoGesture
{
    /** Base degrees of view-axis roll per mouse-wheel notch while sphere-dragging. */
    private static final float TRACKBALL_WHEEL_DEG = 5F;

    /** Previous cursor angle (radians) around the projected gizmo center, unwrapped each frame. */
    private float dragLastScreenAngle;
    /** Maps screen-space angular motion to a rotation about the ring axis (+1 or -1). */
    private float dragRotateSign = 1F;

    /** View axis (toward the camera) in the bone's parent frame — the wheel rolls about this. */
    private final Vector3f trackballViewLocal = new Vector3f();
    /** Previous cursor position, for the trackball's frame-to-frame mouse delta. */
    private int trackballLastX;
    private int trackballLastY;
    /** Net cursor offset (pixels) since the trackball drag began, carried across cursor wraps, so a
     *  looping drag returns to the exact starting rotation instead of accumulating roll drift. */
    private float trackballAccumX;
    private float trackballAccumY;
    /** Accumulated wheel-driven view-axis roll (degrees) for the current sphere drag. */
    private float trackballRollDeg;

    /** World-space unit axis from the sphere centre toward the camera, captured at arcball start. */
    private final Vector3f arcballViewWorld = new Vector3f();
    /** World→parent-frame rotation captured at arcball start (constant for the drag). */
    private final Matrix3f arcballParentInverse = new Matrix3f();
    /** Grab direction on the ball (parent frame) at the current anchor. */
    private final Vector3f arcballStartLocal = new Vector3f();
    /** Cursor's current direction on the ball (parent frame). */
    private final Vector3f arcballCurrentLocal = new Vector3f();
    /** Arc segments folded in by re-anchors (cursor wraps), parent frame. */
    private final Quaternionf arcballAccum = new Quaternionf();
    /** World-space radius of the rendered sphere, captured at arcball start. */
    private float arcballRadius;
    /** Whether the arcball anchor state is valid (guards the re-anchor fold). */
    private boolean arcballAnchored;

    @Override
    public void begin(GizmoContext ctx, int mouseX, int mouseY)
    {
        switch (ctx.getRotateKind())
        {
            case TRACKBALL: this.beginTrackball(ctx, mouseX, mouseY); break;
            case ARCBALL:   this.beginArcball(ctx, mouseX, mouseY); break;
            case VIEW:      this.beginView(ctx, mouseX, mouseY); break;
            default:        this.beginRing(ctx, mouseX, mouseY); break;
        }
    }

    @Override
    public void apply(GizmoContext ctx, int mouseX, int mouseY)
    {
        switch (ctx.getRotateKind())
        {
            case TRACKBALL: this.applyTrackball(ctx, mouseX, mouseY); break;
            case ARCBALL:   this.applyArcball(ctx, mouseX, mouseY); break;
            case VIEW:      this.applyView(ctx, mouseX, mouseY); break;
            default:        this.applyRing(ctx, mouseX, mouseY); break;
        }
    }

    /** Clear the sphere-drag accumulators, called when a fresh rotation gesture is armed or ends. */
    public void resetSphere()
    {
        this.trackballAccumX = 0F;
        this.trackballAccumY = 0F;
        this.trackballRollDeg = 0F;
        this.arcballAccum.identity();
        this.arcballAnchored = false;
    }

    /**
     * Mouse-wheel roll while sphere-dragging: each notch rolls the object about the view axis (toward
     * the camera), Alt for fine (÷5) and Ctrl for coarse (×5). Returns whether the wheel was consumed.
     */
    public boolean scrollRoll(GizmoContext ctx, UIContext context)
    {
        if (!ctx.isEditing() || !ctx.isSphereRotate() || !ctx.hasDragStart() || ctx.getTransform() == null)
        {
            return false;
        }

        float step = GizmoContext.applyStepModifiers((float) (context.mouseWheel * TRACKBALL_WHEEL_DEG));

        this.trackballRollDeg += step;

        if (ctx.getRotateKind() == RotateKind.ARCBALL) this.updateArcball(ctx);
        else this.updateTrackball(ctx);

        return true;
    }

    /* ---------- Axis / screen ring ---------- */

    private void applyRing(GizmoContext ctx, int mouseX, int mouseY)
    {
        GizmoDragState state = ctx.dragState();
        float current = this.screenAngle(ctx, mouseX, mouseY);
        float delta = current - this.dragLastScreenAngle;

        /* Unwrap across the ±180° seam so a small motion there registers as a
         * small step instead of a near-full turn the other way. */
        if (delta > MathUtils.PI) delta -= MathUtils.PI * 2F;
        else if (delta < -MathUtils.PI) delta += MathUtils.PI * 2F;

        this.dragLastScreenAngle = current;

        float angleDeg = MathUtils.toDeg(delta) * this.dragRotateSign;

        state.accumulatedRotateDeg += angleDeg;

        /* Every space composes the whole accumulated sweep about the grabbed ring's parent-frame axis
         * on top of the cached start orientation. The snap lands on whole degrees of the sweep, since
         * after the decomposition no single euler channel corresponds to it. */
        ctx.applyAxisRotation(ctx.snapGizmoValue(state.accumulatedRotateDeg), state.rotateParentAxis);
    }

    private void beginRing(GizmoContext ctx, int mouseX, int mouseY)
    {
        GizmoDrag drag = ctx.getDrag();
        GizmoDragState state = ctx.dragState();
        Axis axis = ctx.getAxis();

        /* Every space composes the sweep about the ring the user actually grabbed, so the rendered
         * gizmo axis is the right one by definition — LOCAL, PARENT or WORLD alike. */
        Vector3f axisDir = drag.gizmoWorldAxes.getColumn(axis.ordinal(), new Vector3f());

        if (axisDir.lengthSquared() < 1.0E-8F)
        {
            ctx.setDragHasStart(false);

            return;
        }

        axisDir.normalize();
        state.dragAxisDir.set(axisDir);

        /* Screen-space ring rotation pivots around the gizmo origin projected to the viewport. If it
         * can't be projected (behind the camera) there's nothing sensible to orbit around, so bail. */
        if (!drag.projectToScreen(drag.gizmoOrigin, state.dragScreenCenter))
        {
            ctx.setDragHasStart(false);

            return;
        }

        this.dragLastScreenAngle = this.screenAngle(ctx, mouseX, mouseY);

        /* A positive rotation about +axis shows up as an increasing screen angle (atan2 with Y down)
         * when the axis points into the screen, and a decreasing one when it points back at the camera. */
        Vector3f intoScreen = new Vector3f(
            (float) (drag.gizmoOrigin.x - drag.cameraOrigin.x),
            (float) (drag.gizmoOrigin.y - drag.cameraOrigin.y),
            (float) (drag.gizmoOrigin.z - drag.cameraOrigin.z)
        );

        this.dragRotateSign = Math.signum(axisDir.dot(intoScreen));

        if (this.dragRotateSign == 0F)
        {
            this.dragRotateSign = 1F;
        }

        state.initialDragRingVec.set(this.computeStartRingVec(ctx, mouseX, mouseY, axisDir));
        state.accumulatedRotateDeg = 0;

        Matrix3f parentInverse = this.computeParentInverse(ctx, ctx.getTransform().rotate);

        if (parentInverse == null)
        {
            ctx.setDragHasStart(false);

            return;
        }

        parentInverse.transform(axisDir, state.rotateParentAxis);

        if (state.rotateParentAxis.lengthSquared() < 1.0E-8F)
        {
            ctx.setDragHasStart(false);

            return;
        }

        state.rotateParentAxis.normalize();

        /* PARENT space turns about the parent frame's own axes, which in that frame ARE the canonical
         * basis vectors at any pose — so snap to the exact axis and drop the numeric round-trip, whose
         * ~1-2° tilt explodes into X/Z runaway at the gimbal pole. Sign kept from the rendered axis so a
         * cubic model's Ry(180) flip doesn't invert the X/Z drag direction. */
        if (ctx.getSpace() == TransformSpace.PARENT)
        {
            Vector3f canonical = new Vector3f(
                axis == Axis.X ? 1F : 0F,
                axis == Axis.Y ? 1F : 0F,
                axis == Axis.Z ? 1F : 0F
            );

            if (state.rotateParentAxis.dot(canonical) < 0F)
            {
                canonical.negate();
            }

            state.rotateParentAxis.set(canonical);
        }
        else if (ctx.getSpace() == TransformSpace.LOCAL)
        {
            /* LOCAL turns about the bone's OWN axes: the canonical basis vector carried into the parent
             * frame by the bone's start rotation. At rest that's canonical; for a turned bone it follows
             * the bone. Exact, unlike the numeric estimate whose tilt blows X/Z up at the pole. */
            Vector3f boneAxis = new Matrix3f()
                .rotationZ(ctx.getCache().rotate.z)
                .rotateY(ctx.getCache().rotate.y)
                .rotateX(ctx.getCache().rotate.x)
                .transform(new Vector3f(
                    axis == Axis.X ? 1F : 0F,
                    axis == Axis.Y ? 1F : 0F,
                    axis == Axis.Z ? 1F : 0F
                ));

            if (boneAxis.lengthSquared() > 1.0E-8F)
            {
                boneAxis.normalize();

                if (state.rotateParentAxis.dot(boneAxis) < 0F)
                {
                    boneAxis.negate();
                }

                state.rotateParentAxis.set(boneAxis);
            }
        }

        /* Freeze the ring at this orientation so it stays put while we drag. */
        Gizmo.INSTANCE.bakeRotation();

        ctx.setDragHasStart(true);
    }

    /**
     * Cursor angle (radians) around the projected gizmo center, in the viewport pixel convention (Y
     * down) so it lines up with {@link GizmoDrag#projectToScreen}.
     */
    private float screenAngle(GizmoContext ctx, int mouseX, int mouseY)
    {
        Vector2f center = ctx.dragState().dragScreenCenter;

        return (float) Math.atan2(mouseY - center.y, mouseX - center.x);
    }

    /**
     * World-space ring direction (perpendicular to the rotation axis) at the drag start. Only feeds the
     * rotation pie preview, so a perpendicular fallback is fine when the ray runs parallel to the ring.
     */
    private Vector3f computeStartRingVec(GizmoContext ctx, int mouseX, int mouseY, Vector3f axisDir)
    {
        GizmoDrag drag = ctx.getDrag();
        Vector3f ring = new Vector3f();
        Vector3d hit = new Vector3d();

        if (drag.intersectPlane(mouseX, mouseY, axisDir, hit))
        {
            ring.set(
                (float) (hit.x - drag.gizmoOrigin.x),
                (float) (hit.y - drag.gizmoOrigin.y),
                (float) (hit.z - drag.gizmoOrigin.z)
            );

            float along = ring.dot(axisDir);

            ring.sub(new Vector3f(axisDir).mul(along));
        }

        if (ring.lengthSquared() < 1.0E-8F)
        {
            Vector3f fallback = Math.abs(axisDir.y) < 0.9F ? new Vector3f(0F, 1F, 0F) : new Vector3f(1F, 0F, 0F);

            axisDir.cross(fallback, ring);
        }

        return ring.normalize();
    }

    /**
     * World-direction → bone-parent-frame map captured at drag start: {@code parent^-1 = startEulerAxes
     * * rotateAxes^-1}. {@code rotateAxes} already folds in the parent and any model flips, so this
     * recovers the pure parent rotation. Returns {@code null} when {@code rotateAxes} is degenerate.
     */
    private Matrix3f computeParentInverse(GizmoContext ctx, Vector3f sourceRadians)
    {
        Matrix3f rotateAxesInverse = new Matrix3f(ctx.getDrag().rotateAxes);

        if (Math.abs(rotateAxesInverse.determinant()) < 1.0E-4F)
        {
            return null;
        }

        return GizmoRotationMath.eulerAxes(sourceRadians).mul(rotateAxesInverse.invert());
    }

    /* ---------- Trackball ---------- */

    /**
     * Anchor a trackball drag. The turn is driven purely by cursor motion (Blender-style), so all we
     * capture is the screen's right/up axes mapped once into the bone's parent frame (constant for the
     * drag) and the starting cursor position.
     */
    private void beginTrackball(GizmoContext ctx, int mouseX, int mouseY)
    {
        GizmoDrag drag = ctx.getDrag();
        GizmoDragState state = ctx.dragState();

        /* Axes come from the cached start orientation, not the live one, so the screen right/up
         * directions stay fixed for the whole drag and a cursor wrap re-anchors idempotently. */
        Matrix3f parentInverse = this.computeParentInverse(ctx, ctx.getCache().rotate);

        if (parentInverse == null)
        {
            ctx.setDragHasStart(false);

            return;
        }

        Matrix3f invView = drag.view.get3x3(new Matrix3f()).invert();

        parentInverse.transform(invView.getColumn(0, new Vector3f()).normalize(), state.trackballRightLocal);
        parentInverse.transform(invView.getColumn(1, new Vector3f()).normalize(), state.trackballUpLocal);
        parentInverse.transform(invView.getColumn(2, new Vector3f()).normalize(), this.trackballViewLocal);

        if (state.trackballRightLocal.lengthSquared() < 1.0E-8F || state.trackballUpLocal.lengthSquared() < 1.0E-8F)
        {
            ctx.setDragHasStart(false);

            return;
        }

        state.trackballRightLocal.normalize();
        state.trackballUpLocal.normalize();
        this.trackballViewLocal.normalize();
        this.trackballLastX = mouseX;
        this.trackballLastY = mouseY;
        ctx.setDragHasStart(true);
    }

    private void applyTrackball(GizmoContext ctx, int mouseX, int mouseY)
    {
        int dx = mouseX - this.trackballLastX;
        int dy = mouseY - this.trackballLastY;

        this.trackballLastX = mouseX;
        this.trackballLastY = mouseY;

        if (dx == 0 && dy == 0)
        {
            return;
        }

        /* Track the net cursor offset since the drag began (telescoping the per-frame deltas keeps it
         * correct across cursor wraps). */
        this.trackballAccumX += dx;
        this.trackballAccumY += dy;

        this.updateTrackball(ctx);
    }

    /**
     * Rebuild the trackball rotation from the FIXED start orientation plus the absolute cursor offset
     * (yaw/pitch) and the wheel-driven roll, rather than nudging the previous frame's result. Because
     * the outcome is a pure function of those accumulated amounts — and addition commutes, unlike
     * rotation composition — a back-and-forth drag returns to the exact starting rotation.
     */
    private void updateTrackball(GizmoContext ctx)
    {
        GizmoDragState state = ctx.dragState();
        Vector3f source = ctx.getCache().rotate;

        Matrix3f startRotation = new Matrix3f()
            .rotationZ(source.z)
            .rotateY(source.y)
            .rotateX(source.x);

        float sensitivity = BBSSettings.trackballSensitivity.get();
        float yaw = MathUtils.toRad(this.trackballAccumX * sensitivity);
        float pitch = MathUtils.toRad(this.trackballAccumY * sensitivity);
        float roll = MathUtils.toRad(this.trackballRollDeg);

        Matrix3f rotation = new Matrix3f()
            .rotation(roll, this.trackballViewLocal)
            .rotate(yaw, state.trackballUpLocal.x, state.trackballUpLocal.y, state.trackballUpLocal.z)
            .rotate(pitch, state.trackballRightLocal.x, state.trackballRightLocal.y, state.trackballRightLocal.z)
            .mul(startRotation);

        /* The Euler branch is picked against the drag-start angles, NOT the live ones: the live values
         * are this gesture's own previous output, and re-referencing them makes the branch choice
         * path-dependent — sweeping near the Y=±90 pole winds X/Z up in ±180 pairs and a closed drag
         * lands on ±360 instead of the start values. Anchored to the fixed start, equal orientations
         * always map to equal angles, so a loop returns to the exact starting numbers. */
        Vector3f euler = GizmoRotationMath.continuousEulerZYXDeg(rotation, source);

        ctx.setR(null, euler.x, euler.y, euler.z);
    }

    /* ---------- Arcball ---------- */

    /**
     * Anchor an arcball drag: capture the sphere's world placement, the world→parent map and the grab
     * direction under the cursor. A cursor wrap re-invokes this; the arc swept so far is folded into
     * {@link #arcballAccum} first, so the fresh anchor continues from the current orientation.
     */
    private void beginArcball(GizmoContext ctx, int mouseX, int mouseY)
    {
        GizmoDrag drag = ctx.getDrag();
        GizmoDragState state = ctx.dragState();

        if (this.arcballAnchored)
        {
            this.arcballAccum.premul(new Quaternionf().rotationTo(this.arcballStartLocal, this.arcballCurrentLocal));
            this.arcballAnchored = false;
        }

        Matrix3f parentInverse = this.computeParentInverse(ctx, ctx.getCache().rotate);
        float radius = Gizmo.INSTANCE.getSphereWorldRadius();

        if (parentInverse == null || radius <= 0F)
        {
            ctx.setDragHasStart(false);

            return;
        }

        Vector3f view = new Vector3f(
            (float) (drag.cameraOrigin.x - drag.gizmoOrigin.x),
            (float) (drag.cameraOrigin.y - drag.gizmoOrigin.y),
            (float) (drag.cameraOrigin.z - drag.gizmoOrigin.z)
        );

        if (view.lengthSquared() < 1.0E-8F)
        {
            ctx.setDragHasStart(false);

            return;
        }

        this.arcballViewWorld.set(view.normalize());
        this.arcballRadius = radius;
        this.arcballParentInverse.set(parentInverse);

        /* Screen axes in the parent frame, for the typed-angle input and the wheel roll — captured
         * exactly like the trackball's. */
        Matrix3f invView = drag.view.get3x3(new Matrix3f()).invert();

        parentInverse.transform(invView.getColumn(0, new Vector3f()).normalize(), state.trackballRightLocal);
        parentInverse.transform(invView.getColumn(1, new Vector3f()).normalize(), state.trackballUpLocal);
        parentInverse.transform(invView.getColumn(2, new Vector3f()).normalize(), this.trackballViewLocal);

        if (state.trackballRightLocal.lengthSquared() < 1.0E-8F || state.trackballUpLocal.lengthSquared() < 1.0E-8F)
        {
            ctx.setDragHasStart(false);

            return;
        }

        state.trackballRightLocal.normalize();
        state.trackballUpLocal.normalize();
        this.trackballViewLocal.normalize();

        Vector3f grab = this.mapArcball(ctx, mouseX, mouseY, new Vector3f());

        if (grab == null)
        {
            ctx.setDragHasStart(false);

            return;
        }

        this.arcballParentInverse.transform(grab, this.arcballStartLocal).normalize();
        this.arcballCurrentLocal.set(this.arcballStartLocal);
        this.arcballAnchored = true;
        ctx.setDragHasStart(true);
    }

    /**
     * Map the cursor to a unit direction from the sphere's centre, in world space. Inside the ball the
     * offset lifts onto the sphere's surface, outside it follows Bell's hyperbola, so the turn degrades
     * into a view-axis roll smoothly. Returns {@code null} when the ray misses the plane entirely.
     */
    private Vector3f mapArcball(GizmoContext ctx, int mouseX, int mouseY, Vector3f out)
    {
        GizmoDrag drag = ctx.getDrag();
        Vector3d hit = new Vector3d();

        if (!drag.intersectPlane(mouseX, mouseY, this.arcballViewWorld, hit))
        {
            return null;
        }

        float px = (float) (hit.x - drag.gizmoOrigin.x);
        float py = (float) (hit.y - drag.gizmoOrigin.y);
        float pz = (float) (hit.z - drag.gizmoOrigin.z);
        float r = this.arcballRadius;
        float dSq = px * px + py * py + pz * pz;
        float z = dSq < r * r / 2F
            ? (float) Math.sqrt(r * r - dSq)
            : r * r / (2F * (float) Math.sqrt(dSq));

        out.set(this.arcballViewWorld).mul(z).add(px, py, pz);

        return out.normalize();
    }

    private void applyArcball(GizmoContext ctx, int mouseX, int mouseY)
    {
        Vector3f current = this.mapArcball(ctx, mouseX, mouseY, new Vector3f());

        if (current == null)
        {
            return;
        }

        this.arcballParentInverse.transform(current, this.arcballCurrentLocal).normalize();
        this.updateArcball(ctx);
    }

    /**
     * Rebuild the arcball rotation from the cached start orientation plus the single shortest arc from
     * the anchored grab direction to the current one (the folded {@link #arcballAccum} segments and the
     * wheel roll on top). Backtracking the drag restores the exact starting rotation.
     */
    private void updateArcball(GizmoContext ctx)
    {
        Vector3f source = ctx.getCache().rotate;

        Matrix3f startRotation = new Matrix3f()
            .rotationZ(source.z)
            .rotateY(source.y)
            .rotateX(source.x);

        Quaternionf arc = new Quaternionf()
            .rotationTo(this.arcballStartLocal, this.arcballCurrentLocal)
            .mul(this.arcballAccum);

        Matrix3f rotation = new Matrix3f()
            .rotation(MathUtils.toRad(this.trackballRollDeg), this.trackballViewLocal)
            .rotate(arc)
            .mul(startRotation);

        /* Fixed drag-start branch reference — same winding reasoning as {@link #updateTrackball}. */
        Vector3f euler = GizmoRotationMath.continuousEulerZYXDeg(rotation, source);

        ctx.setR(null, euler.x, euler.y, euler.z);
    }

    /* ---------- View ring ---------- */

    /**
     * Anchor a view-plane rotation: the axis is fixed to the gizmo-to-camera direction, the angle comes
     * from sweeping the cursor around the projected gizmo center, and the world turn is spread across
     * all three rotate components (see {@link #applyView}).
     */
    private void beginView(GizmoContext ctx, int mouseX, int mouseY)
    {
        GizmoDrag drag = ctx.getDrag();
        GizmoDragState state = ctx.dragState();

        Vector3f viewAxis = new Vector3f(
            (float) (drag.cameraOrigin.x - drag.gizmoOrigin.x),
            (float) (drag.cameraOrigin.y - drag.gizmoOrigin.y),
            (float) (drag.cameraOrigin.z - drag.gizmoOrigin.z)
        );

        if (viewAxis.lengthSquared() < 1.0E-8F || !drag.projectToScreen(drag.gizmoOrigin, state.dragScreenCenter))
        {
            ctx.setDragHasStart(false);

            return;
        }

        state.dragAxisDir.set(viewAxis.normalize());
        this.dragLastScreenAngle = this.screenAngle(ctx, mouseX, mouseY);

        /* The axis points at the camera (out of the screen), so an increasing screen angle (clockwise,
         * Y down) is a negative turn about it — same convention {@link #beginRing} derives for any axis. */
        this.dragRotateSign = -1F;
        state.accumulatedRotateDeg = 0;

        /* Express the view axis once in the bone's parent frame; it stays constant for the whole drag. */
        Matrix3f parentInverse = this.computeParentInverse(ctx, ctx.getTransform().rotate);

        if (parentInverse == null)
        {
            ctx.setDragHasStart(false);

            return;
        }

        parentInverse.transform(state.dragAxisDir, state.rotateParentAxis);

        if (state.rotateParentAxis.lengthSquared() < 1.0E-8F)
        {
            ctx.setDragHasStart(false);

            return;
        }

        state.rotateParentAxis.normalize();
        ctx.setDragHasStart(true);
    }

    /**
     * Turn the edited rotation by the angle swept around the screen center, about the view axis. It
     * premultiplies the live rotation matrix by the spin and reads the Euler angles back out, so the
     * orientation stays continuous through gimbal; only its Euler representation jumps, which is invisible.
     */
    private void applyView(GizmoContext ctx, int mouseX, int mouseY)
    {
        GizmoDragState state = ctx.dragState();
        float current = this.screenAngle(ctx, mouseX, mouseY);
        float delta = current - this.dragLastScreenAngle;

        if (delta > MathUtils.PI) delta -= MathUtils.PI * 2F;
        else if (delta < -MathUtils.PI) delta += MathUtils.PI * 2F;

        this.dragLastScreenAngle = current;

        float angle = delta * this.dragRotateSign;

        if (angle == 0F)
        {
            return;
        }

        state.accumulatedRotateDeg += MathUtils.toDeg(angle);

        Vector3f source = ctx.getTransform().rotate;

        Matrix3f rotation = new Matrix3f()
            .rotation(angle, state.rotateParentAxis)
            .mul(new Matrix3f().rotationZ(source.z).rotateY(source.y).rotateX(source.x));

        Vector3f euler = GizmoRotationMath.continuousEulerZYXDeg(rotation, source);

        ctx.setR(null, euler.x, euler.y, euler.z);
    }
}
