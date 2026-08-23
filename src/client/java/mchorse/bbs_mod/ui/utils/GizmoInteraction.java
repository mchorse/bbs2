package mchorse.bbs_mod.ui.utils;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.utils.Pair;
import org.joml.Matrix4f;
import org.joml.Vector2f;

/**
 * Shared rotate-mode gizmo interaction for any {@link GizmoViewport}:
 * gizmo-handle dragging, the screen-projected 3D rotate sphere (hover
 * highlight + trackball), and the deferred bone-vs-sphere pick (a press on
 * a bone inside the sphere disc starts a trackball if dragged, or selects
 * the bone if released without dragging).
 *
 * <p>One instance per viewport. The host forwards {@link #mouseClicked},
 * {@link #mouseReleased} and a per-frame {@link #update} (after the gizmo
 * has rendered), and calls {@link #stop} when the interaction ends.
 */
public class GizmoInteraction
{
    private static final int SPHERE_PICK_MIN_RADIUS_PX = 12;
    private static final int BONE_VS_SPHERE_DRAG_THRESHOLD_PX = 4;

    private final GizmoViewport viewport;
    private final Vector2f sphereScreenCenter = new Vector2f();

    private boolean sphereHovered;
    private boolean gizmoActive;
    /** True while a press on a scene pick under the sphere disc is waiting for
     *  either a drag (trackball) or a clean release (select the pick). */
    private boolean pendingPick;
    private int pendingDownX;
    private int pendingDownY;
    private Form pendingPickForm;
    private String pendingPickBone;

    public GizmoInteraction(GizmoViewport viewport)
    {
        this.viewport = viewport;
    }

    public boolean isSphereHovered()
    {
        return this.sphereHovered;
    }

    public boolean mouseClicked(UIContext context)
    {
        return this.mouseClickedHandle(context) || this.mouseClickedSphere(context);
    }

    /**
     * Highest priority: the gizmo's own move/scale/rotate handles (stencil id
     * in [STENCIL_X, STENCIL_MAX]). They render on top, so they must beat
     * everything behind them. Call BEFORE the viewport's own picks.
     */
    public boolean mouseClickedHandle(UIContext context)
    {
        if (context.mouseButton != 0)
        {
            return false;
        }

        StencilFormFramebuffer stencil = this.viewport.getGizmoStencil();

        if (stencil.hasPicked())
        {
            int index = stencil.getIndex();

            if (index >= Gizmo.STENCIL_X && index <= Gizmo.STENCIL_MAX)
            {
                return this.startGizmo(context, index);
            }
        }

        return false;
    }

    /**
     * Lowest gizmo priority: the screen-space trackball disc. Not stencil-picked
     * (would fight bone/block IDs); hosts gate their own scene picks with
     * {@link #isSphereHovered()} so this can run when the disc is grabbed.
     *
     * <p>If a non-handle scene pick sits under the disc, the press is deferred:
     * drag past a few pixels starts the trackball, a clean release selects the
     * pick via {@link GizmoViewport#pickGizmoForm}. Scene picks may use a null
     * {@link Form} (e.g. debug blocks registered as {@code Pair(null, index)}).
     */
    public boolean mouseClickedSphere(UIContext context)
    {
        if (context.mouseButton != 0)
        {
            return false;
        }

        if (!this.sphereHovered || !Gizmo.INSTANCE.isSphereInteractive())
        {
            return false;
        }

        StencilFormFramebuffer stencil = this.viewport.getGizmoStencil();

        if (stencil.hasPicked())
        {
            int index = stencil.getIndex();

            /* Handles already won via mouseClickedHandle / sphere hover is off
             * over them; refuse rather than starting a trackball on a handle. */
            if (index >= Gizmo.STENCIL_X && index <= Gizmo.STENCIL_MAX)
            {
                return false;
            }

            Pair<Form, String> pair = stencil.getPicked();
            String bone = pair == null || pair.b == null ? "" : pair.b;

            /* Defer when anything selectable sits under the disc — form bone or
             * a form-less label (debug blocks). Empty metadata falls through to
             * an immediate trackball start. */
            if (pair != null && (pair.a != null || !bone.isEmpty()))
            {
                this.pendingPick = true;
                this.pendingDownX = context.mouseX;
                this.pendingDownY = context.mouseY;
                this.pendingPickForm = pair.a;
                this.pendingPickBone = bone;

                return true;
            }
        }

        return this.startGizmo(context, Gizmo.STENCIL_TRACKBALL);
    }

    public boolean mouseReleased(UIContext context)
    {
        if (this.pendingPick && context.mouseButton == 0)
        {
            Form form = this.pendingPickForm;
            String bone = this.pendingPickBone;

            this.clearPending();
            this.viewport.pickGizmoForm(context, form, bone);

            return true;
        }

        return false;
    }

    /**
     * Per-frame upkeep: promote a deferred pick to a trackball once the
     * cursor drags past the threshold, then refresh the sphere hover. Call
     * after the gizmo has rendered this frame (so its render matrix and
     * radius are current).
     */
    public void update(UIContext context)
    {
        this.promotePendingPick(context);
        this.updateSphereHover(context);
    }

    public void renderGizmo(UIContext context)
    {
        Gizmo.INSTANCE.renderInterface(context, this.viewport.getGizmoProjection(), this.viewport.getGizmoArea());
    }

    /**
     * Composite the trackball sphere's hover highlight over this viewport. Call
     * from the host's GUI overlay pass (after its own stencil hover), so the
     * sphere reads with the same screen-space highlight as bones and handles.
     */
    public void renderSphereHighlight(UIContext context)
    {
        Gizmo.INSTANCE.renderSphereHighlight(context, this.viewport.getGizmoProjection(), this.viewport.getGizmoArea());
    }

    public void stop()
    {
        if (this.gizmoActive)
        {
            Gizmo.INSTANCE.stop();
            this.gizmoActive = false;
        }

        this.clearPending();
    }

    public void clearHover()
    {
        this.sphereHovered = false;
        Gizmo.INSTANCE.setSphereHovered(false);
    }

    private boolean startGizmo(UIContext context, int index)
    {
        if (this.viewport.startGizmo(context, index))
        {
            this.gizmoActive = true;

            return true;
        }

        return false;
    }

    private void promotePendingPick(UIContext context)
    {
        if (!this.pendingPick)
        {
            return;
        }

        int dx = context.mouseX - this.pendingDownX;
        int dy = context.mouseY - this.pendingDownY;

        if (dx * dx + dy * dy > BONE_VS_SPHERE_DRAG_THRESHOLD_PX * BONE_VS_SPHERE_DRAG_THRESHOLD_PX)
        {
            this.clearPending();
            this.startGizmo(context, Gizmo.STENCIL_TRACKBALL);
        }
    }

    private void updateSphereHover(UIContext context)
    {
        boolean hover = false;

        if (Gizmo.INSTANCE.isSphereInteractive())
        {
            if (Gizmo.INSTANCE.isSphereDragging())
            {
                hover = true;
            }
            else if (!this.stencilWouldWinSpherePick())
            {
                Matrix4f projection = this.viewport.getGizmoProjection();
                Area area = this.viewport.getGizmoArea();

                if (projection != null && area != null && area.isInside(context)
                    && Gizmo.INSTANCE.computeScreenCenter(projection, area.x, area.y, area.w, area.h, this.sphereScreenCenter))
                {
                    float radius = Math.max(SPHERE_PICK_MIN_RADIUS_PX, Gizmo.INSTANCE.computeScreenRadius(projection, area.x, area.y, area.w, area.h));
                    float dx = context.mouseX - this.sphereScreenCenter.x;
                    float dy = context.mouseY - this.sphereScreenCenter.y;

                    hover = dx * dx + dy * dy <= radius * radius;
                }
            }
        }

        this.sphereHovered = hover;
        Gizmo.INSTANCE.setSphereHovered(hover);
    }

    private boolean stencilWouldWinSpherePick()
    {
        StencilFormFramebuffer stencil = this.viewport.getGizmoStencil();

        if (!stencil.hasPicked())
        {
            return false;
        }

        int index = stencil.getIndex();

        return index >= Gizmo.STENCIL_X && index <= Gizmo.STENCIL_MAX;
    }

    private void clearPending()
    {
        this.pendingPick = false;
        this.pendingPickForm = null;
        this.pendingPickBone = null;
    }
}
