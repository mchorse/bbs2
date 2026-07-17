package mchorse.bbs_mod.ui.framework.elements.input.gizmo;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.IValueNotifier;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.UITransform;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.data.FineCursor;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.data.GizmoContext;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.data.GizmoDragState;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.data.GizmoEditSession;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.data.GizmoNumericInput;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.ops.GizmoRotationMath;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.ops.RotateGizmo;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.ops.RotateKind;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.ops.ScaleGizmo;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.ops.TranslateGizmo;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.Gizmo;
import mchorse.bbs_mod.ui.utils.GizmoDrag;
import mchorse.bbs_mod.ui.utils.TransformSpace;
import mchorse.bbs_mod.ui.utils.keys.KeyAction;
import mchorse.bbs_mod.utils.Axis;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.Timer;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.MinecraftClient;
import org.joml.Matrix3f;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;
import java.util.function.Supplier;

/**
 * The gizmo drag controller: the interaction state machine that drives the
 * transform {@link Gizmo} — mode/axis constraints, the translate/scale/rotate
 * gesture families, typed numeric input, fine-cursor precision, screen-edge
 * cursor wrapping, world/local/parent space cycling, and the accept/reject
 * overlay — all operating on a plain {@link Transform} with pre/post callbacks.
 *
 * <p>It is a bare {@link UIElement} with no visible controls of its own, so a
 * host can drive the gizmo without a transform widget (see the model editor's
 * animation mode). {@link UITransform} extends it to add the numeric trackpad
 * rows; {@link UIPropTransform} adds the spaces bar on top of that. Because it
 * carries all the gizmo state, {@link Gizmo} talks to this type, not the
 * widget.</p>
 */
public class UIGizmoTransformEditor extends UIElement implements GizmoContext
{
    private static final double[] CURSOR_X = new double[1];
    private static final double[] CURSOR_Y = new double[1];

    private Transform transform;
    private Runnable preCallback;
    private Runnable postCallback;
    private Runnable editStartCallback;

    /** The live gesture state (mode/axis/flavour, the drag, the cursor anchor and the cached start). */
    private final GizmoEditSession session = new GizmoEditSession();
    private Timer checker = new Timer(30);

    /** Per-drag scratch shared across the gesture families (basis, plane, anchor); see {@link GizmoDragState}. */
    private final GizmoDragState dragState = new GizmoDragState();
    /** The translate gesture family (axis/plane drag, screen-space grab, depth scroll). */
    private final TranslateGizmo translateGizmo = new TranslateGizmo();
    /** The scale gesture family (axis/plane scale, uniform all-axes scale). */
    private final ScaleGizmo scaleGizmo = new ScaleGizmo();
    /** The rotation gesture family (axis ring, trackball, arcball, view); its per-flavour scratch lives inside it. */
    private final RotateGizmo rotateGizmo = new RotateGizmo();

    private Supplier<GizmoDrag> hotkeyDragSupplier;

    /* Keybind-driven operations always start in WORLD space (Blender-like);
     * repeating the active axis key cycles world → local → parent, and the
     * space from before the operation is put back when it ends. Mouse handle
     * drags never go through this — they follow the space buttons as-is. */
    private TransformSpace spaceBeforeHotkeys;
    /** Queued when a keybind operation switches the space: the gizmo shows the
     *  new axes only with the upcoming frame's render, so the drag re-anchors
     *  in {@link #render(UIContext)} right after that render happened. */
    private boolean pendingSpaceReanchor;

    /* Blender-style numeric input captured while a hotkey-driven G/S/R operation is live (the typed
     * digits, sign and optional divisor). While it is active the cursor drives nothing — the transform
     * is recomputed purely from the session's cache plus the typed amount (an offset for
     * translate/rotate, a factor for scale). */
    private final GizmoNumericInput numeric = new GizmoNumericInput();

    /** Fine-drag (Shift) precision: a virtual cursor lagging the real one so ray gestures slow uniformly. */
    private final FineCursor fineCursor = new FineCursor();

    private UITransformHandler handler;

    public UIGizmoTransformEditor()
    {
        this.handler = new UITransformHandler(this);

        this.noCulling();
    }

    /**
     * Refresh the host's display from the live transform after the gizmo edits
     * it. The bare controller has nothing to show; {@link UITransform} fills its
     * trackpads. Called whenever {@link #setTransform(Transform)} loads a value.
     */
    protected void refreshDisplay()
    {}

    /**
     * Per-unit cursor sensitivity for the cursor-delta fallback (no rendered
     * gizmo to ray-cast against), by mode (0 translate, 1 scale, 2 rotate). The
     * widget reads it off its trackpads; the bare controller uses a fixed step.
     */
    protected double valueModifier(int mode)
    {
        return mode == 2 ? 1D : 0.05D;
    }

    public UIGizmoTransformEditor callbacks(Supplier<IValueNotifier> notifier)
    {
        return this.callbacks(
            () -> notifier.get().preNotify(),
            () -> notifier.get().postNotify()
        );
    }

    public UIGizmoTransformEditor callbacks(Runnable pre, Runnable post)
    {
        this.preCallback = pre;
        this.postCallback = post;

        return this;
    }

    public void preCallback()
    {
        if (this.preCallback != null) this.preCallback.run();
    }

    public void postCallback()
    {
        if (this.postCallback != null) this.postCallback.run();
    }

    public UIGizmoTransformEditor hotkeyDrag(Supplier<GizmoDrag> supplier)
    {
        this.hotkeyDragSupplier = supplier;

        return this;
    }

    /**
     * Hook invoked when an edit operation (mouse handle, keybind or gizmo drag)
     * starts, before it captures its start state. Hosts that auto-key use it to
     * re-target this editor at the keyframe value the operation should write into,
     * so the gesture's cache and axis sampling already see the right object.
     */
    public UIGizmoTransformEditor editStart(Runnable callback)
    {
        this.editStartCallback = callback;

        return this;
    }

    /**
     * Run the edit-start hook (see {@link #editStart}) on demand. The gizmo-drag
     * starters call this via {@link #finishEdit}, but a host that samples the
     * gizmo's rotation axes before the drag begins (state-mode pose editing, whose
     * axis sampling perturbs the keyframe the retarget binds to) must run it first
     * so the sampling already sees the keyframe object rather than a throwaway copy.
     */
    public void prepareEditStart()
    {
        if (this.editStartCallback != null)
        {
            this.editStartCallback.run();
        }
    }

    public boolean isMirrorEdit()
    {
        return BBSSettings.poseMirrorEdit.get();
    }

    public boolean isAlternateInvert()
    {
        return BBSSettings.poseAlternateInvert.get();
    }

    public boolean isLocal()
    {
        return this.getSpace() == TransformSpace.LOCAL;
    }

    /** The editing space is shared between every transform panel and persists with the settings. */
    public TransformSpace getSpace()
    {
        TransformSpace[] values = TransformSpace.values();

        return values[MathUtils.clamp(BBSSettings.transformSpace.get(), 0, values.length - 1)];
    }

    protected void setSpace(TransformSpace space)
    {
        BBSSettings.transformSpace.set(space.ordinal());
    }

    protected void toggleSpace()
    {
        this.setSpace(this.getSpace().next());
    }

    /**
     * Remember the space from before the first keybind operation of a chain
     * and switch to world space, where every keybind operation starts.
     */
    private void pushHotkeySpace()
    {
        if (this.spaceBeforeHotkeys == null)
        {
            this.spaceBeforeHotkeys = this.getSpace();
        }

        this.setHotkeySpace(TransformSpace.WORLD);
    }

    /** Put back the space from before the keybind operation (no-op for mouse drags). */
    private void popHotkeySpace()
    {
        this.pendingSpaceReanchor = false;

        if (this.spaceBeforeHotkeys != null)
        {
            this.setSpace(this.spaceBeforeHotkeys);
            this.spaceBeforeHotkeys = null;
        }
    }

    /**
     * Switch the shared space for the live keybind operation. The gizmo picks
     * the new axes up only with the upcoming frame's render, so instead of
     * anchoring against the stale ones the drag re-anchors in
     * {@link #render(UIContext)} once that render has happened.
     */
    private void setHotkeySpace(TransformSpace space)
    {
        if (this.getSpace() != space)
        {
            this.setSpace(space);
            this.pendingSpaceReanchor = true;
        }
    }

    /** The keybind space cycle (world → local → parent), stepped by repeating the axis key. */
    private static TransformSpace nextHotkeySpace(TransformSpace space)
    {
        if (space == TransformSpace.WORLD) return TransformSpace.LOCAL;
        if (space == TransformSpace.LOCAL) return TransformSpace.PARENT;

        return TransformSpace.WORLD;
    }

    /**
     * Unit direction (in {@code transform.translate} units) one unit of input
     * moves along the given axis in the active space. The anchored ray basis is
     * preferred when one is live (so typed amounts match the handles, renderer
     * conventions included); without it LOCAL falls back to the transform's own
     * rotation and WORLD to a freshly built drag's Jacobian. PARENT is the
     * plain channel axis, which is also the last-resort fallback — exact
     * wherever the parent frame is the world itself (e.g. model blocks).
     */
    private Vector3f spaceTranslateDir(Axis axis)
    {
        Vector3f dir = new Vector3f();
        TransformSpace space = this.getSpace();

        if (space != TransformSpace.PARENT && this.transform != null)
        {
            if (this.session.drag != null && this.session.dragHasStart && this.session.mode == 0)
            {
                this.dragState.dragTranslateBasis.getColumn(axis.ordinal(), dir);
            }

            if (dir.lengthSquared() < 1.0E-12F)
            {
                if (space == TransformSpace.LOCAL)
                {
                    this.transform.createRotationMatrix().getColumn(axis.ordinal(), dir);
                }
                else
                {
                    this.worldTranslateDir(axis, dir);
                }
            }

            if (dir.lengthSquared() >= 1.0E-12F)
            {
                return dir.normalize();
            }
        }

        return dir.set(
            axis == Axis.X ? 1F : 0F,
            axis == Axis.Y ? 1F : 0F,
            axis == Axis.Z ? 1F : 0F
        );
    }

    /** World axis mapped into translate units via a freshly built drag's Jacobian. */
    private void worldTranslateDir(Axis axis, Vector3f dir)
    {
        GizmoDrag drag = this.getHotkeyDrag();

        if (drag == null)
        {
            return;
        }

        Matrix3f inverse = new Matrix3f(drag.translateJacobian);

        if (Math.abs(inverse.determinant()) < 1.0E-8F)
        {
            return;
        }

        inverse.invert().getColumn(axis.ordinal(), dir);
    }

    public UIGizmoTransformEditor enableHotkeys()
    {
        return this.enableHotkeys(() -> true);
    }

    /**
     * Same as {@link #enableHotkeys()}, but every registered hotkey is gated by {@code enabled}. When
     * it returns {@code false} the keybinds report inactive, so input propagation flows past this
     * transform to whichever element is checked next &mdash; this is how two transforms that coexist in
     * the tree (e.g. the body part transform in the sidebar alongside the active form panel's transform)
     * avoid both grabbing on G/S/R: only the one whose gate is on responds.
     */
    public UIGizmoTransformEditor enableHotkeys(Supplier<Boolean> enabled)
    {
        IKey category = UIKeys.TRANSFORMS_KEYS_CATEGORY;
        Supplier<Boolean> active = () -> enabled.get() && this.session.editing;

        this.keys().register(Keys.TRANSFORMATIONS_TRANSLATE, () -> this.enableMode(0)).active(enabled).category(category);
        this.keys().register(Keys.TRANSFORMATIONS_SCALE, () -> this.enableMode(1)).active(enabled).category(category);
        this.keys().register(Keys.TRANSFORMATIONS_ROTATE, () -> this.enableMode(2)).active(enabled).category(category);
        this.keys().register(Keys.TRANSFORMATIONS_X, () -> this.setEditingAxis(Axis.X)).active(active).category(category);
        this.keys().register(Keys.TRANSFORMATIONS_Y, () -> this.setEditingAxis(Axis.Y)).active(active).category(category);
        this.keys().register(Keys.TRANSFORMATIONS_Z, () -> this.setEditingAxis(Axis.Z)).active(active).category(category);

        /* The cycle-space hotkey lives on UIPropTransform, next to the spaces bar
         * that shows the active space — the bare controller has no such indicator. */

        return this;
    }

    public Transform getTransform()
    {
        return this.transform;
    }

    /** The transform this controller mutates, exposed for {@code UITransform}'s world-space solve. */
    protected Transform getEditedTransform()
    {
        return this.transform;
    }

    public boolean isEditing()
    {
        return this.session.editing;
    }

    public Axis getAxis()
    {
        return this.session.axis;
    }

    public Axis getAxis2()
    {
        return this.session.axis2;
    }

    public int getMode()
    {
        return this.session.mode;
    }

    /** Whether the active translate is the screen-space (view-plane) grab. */
    public boolean isScreenTranslate()
    {
        return this.session.translateScreen;
    }

    /** Whether the active scale is the uniform (all-axes) one. */
    public boolean isAllAxesScale()
    {
        return this.session.scaleAll;
    }

    /** Whether the active rotation is one of the sphere's kinds (trackball or arcball). */
    public boolean isSphereRotate()
    {
        return this.session.isSphereRotate();
    }

    public boolean isViewRotate()
    {
        return this.session.isViewRotate();
    }

    public Vector3f getInitialDragRingVec()
    {
        return this.dragState.initialDragRingVec;
    }

    /** World-space axis of the active ring drag, as captured at its start. */
    public Vector3f getDragAxisDir()
    {
        return this.dragState.dragAxisDir;
    }

    public float getAccumulatedRotateDeg()
    {
        return this.dragState.accumulatedRotateDeg;
    }

    public GizmoDrag getDrag()
    {
        return this.session.drag;
    }

    public int getDebugLineStencilIndex()
    {
        if (!this.session.editing || this.session.translateScreen || this.session.scaleAll)
        {
            return -1;
        }

        if (this.session.axis2 != null)
        {
            if ((this.session.axis == Axis.X && this.session.axis2 == Axis.Z) || (this.session.axis == Axis.Z && this.session.axis2 == Axis.X))
            {
                return Gizmo.STENCIL_XZ;
            }

            if ((this.session.axis == Axis.X && this.session.axis2 == Axis.Y) || (this.session.axis == Axis.Y && this.session.axis2 == Axis.X))
            {
                return Gizmo.STENCIL_XY;
            }

            if ((this.session.axis == Axis.Z && this.session.axis2 == Axis.Y) || (this.session.axis == Axis.Y && this.session.axis2 == Axis.Z))
            {
                return Gizmo.STENCIL_ZY;
            }
        }

        if (this.session.axis == Axis.X) return Gizmo.STENCIL_X;
        if (this.session.axis == Axis.Y) return Gizmo.STENCIL_Y;
        if (this.session.axis == Axis.Z) return Gizmo.STENCIL_Z;

        return -1;
    }

    public void setTransform(Transform transform)
    {
        this.transform = transform;

        if (transform == null)
        {
            this.disable();
        }

        this.refreshDisplay();
    }

    public void enableMode(int mode)
    {
        /* Keybind operations always run in world space, whatever the space
         * buttons say; the space from before is restored when the operation
         * ends. This precedes the drag fetch so its live samplers already see
         * the world space. */
        this.pushHotkeySpace();

        GizmoDrag drag = this.getHotkeyDrag();

        /* Fixed keybind targets (Blender-like): G grabs in the view plane,
         * S scales all axes at once, R rotates in the view plane and cycles
         * to the sphere on a repeated press; X/Y/Z then constrain to exact
         * axes (Shift+axis excludes one). The gizmo elements setting never
         * filters these — it only affects rendering and mouse picking. The
         * view-driven targets need a rendered gizmo to cast rays against;
         * without one the operation starts constrained to the X axis instead. */
        if (mode == 1)
        {
            this.enableScaleAll(drag, true);
        }
        else if (drag == null)
        {
            this.enableHotkeyAxis(mode, Axis.X, drag);
        }
        else if (mode == 0)
        {
            this.enableScreenTranslate(drag, true);
        }
        else if (this.session.editing && this.session.mode == 2 && this.session.rotateKind == RotateKind.VIEW)
        {
            this.enableSphereRotate(drag, true);
        }
        else
        {
            this.enableViewRotate(drag, true);
        }

        /* The starter can bail (no context or transform yet) — don't leave
         * the space switched with no operation to restore it. */
        if (!this.session.editing)
        {
            this.popHotkeySpace();
        }
    }

    /**
     * Shared preamble for every {@code enable…} starter: resolve the context, clear any numeric
     * buffer and unwind a live edit. Returns {@code null} (and starts nothing) when there is no
     * context or transform yet.
     */
    private UIContext beginEdit()
    {
        UIContext context = this.getContext();

        if (context == null || this.transform == null)
        {
            return null;
        }

        this.numeric.clear();

        if (this.session.editing)
        {
            this.restore(true);
        }

        return context;
    }

    /**
     * Shared tail for every {@code enable…} starter: snapshot the start state, track the gizmo,
     * anchor the drag ({@code anchor} runs the ray or sphere begin) and mount the accept/reject
     * overlay.
     */
    private void finishEdit(UIContext context, Runnable anchor)
    {
        this.prepareEditStart();
        this.session.cache.copy(this.transform);
        Gizmo.INSTANCE.trackTransform(this);

        anchor.run();

        if (!this.handler.hasParent())
        {
            context.menu.overlay.add(this.handler);
        }
    }

    /** Anchor a ray-driven gesture (translate/scale/axis rotation) at the given cursor, if it uses one. */
    private void anchorRayDrag(int mouseX, int mouseY)
    {
        if (this.session.useRayDrag())
        {
            this.beginRayDrag(mouseX, mouseY);
        }
    }

    /**
     * Start (or switch to) a hotkey-driven operation along a specific axis.
     * Unlike the mouse path through {@link #enableMode(int, Axis, Axis, GizmoDrag)}
     * this keeps the hotkey semantics (numeric input, accept/reject overlay).
     */
    private void enableHotkeyAxis(int mode, Axis axis, GizmoDrag drag)
    {
        UIContext context = this.beginEdit();

        if (context == null)
        {
            return;
        }

        this.session.begin(mode, axis, null, RotateKind.AXIS, false, false, true, drag, context.mouseX, context.mouseY);
        this.finishEdit(context, () -> this.anchorRayDrag(context.mouseX, context.mouseY));
    }

    /**
     * Start an operation from a mouse handle pick: the axes come straight
     * from the picked handle. The keyboard path goes through
     * {@link #enableMode(int)} and its fixed targets instead.
     */
    public void enableMode(int mode, Axis axis, Axis axis2, GizmoDrag drag)
    {
        UIContext context = this.beginEdit();

        if (context == null)
        {
            return;
        }

        Axis constrained = axis == null ? Axis.X : axis;

        this.session.begin(mode, constrained, axis2, RotateKind.AXIS, false, false, axis == null, drag, context.mouseX, context.mouseY);
        this.finishEdit(context, () -> this.anchorRayDrag(context.mouseX, context.mouseY));
    }

    public void enableSphereRotate(GizmoDrag drag)
    {
        this.enableSphereRotate(drag, false);
    }

    /** Start whichever free rotation the sphere is configured to drive. */
    public void enableSphereRotate(GizmoDrag drag, boolean hotkeyMode)
    {
        if (BBSSettings.rotate3dSphereMode.get() == 1) this.enableArcball(drag, hotkeyMode);
        else this.enableTrackball(drag, hotkeyMode);
    }

    public void enableTrackball(GizmoDrag drag, boolean hotkeyMode)
    {
        this.enableSphere(RotateKind.TRACKBALL, drag, hotkeyMode);
    }

    public void enableArcball(GizmoDrag drag, boolean hotkeyMode)
    {
        this.enableSphere(RotateKind.ARCBALL, drag, hotkeyMode);
    }

    /** Start a free sphere rotation (trackball or arcball); both anchor identically via a reset sphere. */
    private void enableSphere(RotateKind kind, GizmoDrag drag, boolean hotkeyMode)
    {
        UIContext context = this.beginEdit();

        if (context == null)
        {
            return;
        }

        this.session.begin(2, null, null, kind, false, false, hotkeyMode, drag, context.mouseX, context.mouseY);
        this.session.trackballAxis = Axis.X;
        this.finishEdit(context, () ->
        {
            this.rotateGizmo.resetSphere();
            this.rotateGizmo.begin(this, context.mouseX, context.mouseY);
        });
    }

    public void enableViewRotate(GizmoDrag drag)
    {
        this.enableViewRotate(drag, false);
    }

    public void enableViewRotate(GizmoDrag drag, boolean hotkeyMode)
    {
        UIContext context = this.beginEdit();

        if (context == null)
        {
            return;
        }

        this.session.begin(2, null, null, RotateKind.VIEW, false, false, hotkeyMode, drag, context.mouseX, context.mouseY);
        this.finishEdit(context, () -> this.rotateGizmo.begin(this, context.mouseX, context.mouseY));
    }

    public void enableScreenTranslate(GizmoDrag drag)
    {
        this.enableScreenTranslate(drag, false);
    }

    /**
     * Start a screen-space (view-plane) translate: the object moves along the
     * camera's right/up axes in the plane facing the camera, driven by grabbing
     * the always-present centre cube or reached as a hotkey walk step.
     */
    public void enableScreenTranslate(GizmoDrag drag, boolean hotkeyMode)
    {
        UIContext context = this.beginEdit();

        if (context == null)
        {
            return;
        }

        this.session.begin(0, Axis.X, Axis.Y, RotateKind.AXIS, true, false, hotkeyMode, drag, context.mouseX, context.mouseY);
        this.finishEdit(context, () -> this.anchorRayDrag(context.mouseX, context.mouseY));
    }

    /**
     * Start a uniform scale: all three axes scale together (Blender-style) by
     * the ratio of the cursor's on-screen distance to the projected gizmo
     * origin, so the gesture works the same from any camera angle. X/Y/Z
     * afterwards constrain to exact axes. Works without a ray too — the
     * cursor-delta fallback adds to every axis at once.
     */
    public void enableScaleAll(GizmoDrag drag, boolean hotkeyMode)
    {
        UIContext context = this.beginEdit();

        if (context == null)
        {
            return;
        }

        this.session.begin(1, Axis.X, null, RotateKind.AXIS, false, true, hotkeyMode, drag, context.mouseX, context.mouseY);
        this.finishEdit(context, () -> this.anchorRayDrag(context.mouseX, context.mouseY));
    }

    private GizmoDrag getHotkeyDrag()
    {
        return this.hotkeyDragSupplier == null ? null : this.hotkeyDragSupplier.get();
    }

    public GizmoDragState dragState()
    {
        return this.dragState;
    }

    /** Re-acquire the drag from the freshly rendered gizmo (assigning it), or keep the current one. */
    public GizmoDrag refreshDrag()
    {
        GizmoDrag fresh = this.getHotkeyDrag();

        if (fresh != null)
        {
            this.session.drag = fresh;
        }

        return this.session.drag;
    }

    public boolean hasDragStart()
    {
        return this.session.dragHasStart;
    }

    public void setDragHasStart(boolean value)
    {
        this.session.dragHasStart = value;
    }

    public boolean isSnappingTranslate()
    {
        return this.shouldSnap(0);
    }

    public double snapTranslateGrid(double value)
    {
        return snap(value, snapStep(BBSSettings.snapTranslate.get()));
    }

    public boolean isSnappingScale()
    {
        return this.shouldSnap(1);
    }

    public double snapScaleGrid(double value)
    {
        return snap(value, snapStep(BBSSettings.snapScale.get()));
    }

    public Transform getCache()
    {
        return this.session.cache;
    }

    public RotateKind getRotateKind()
    {
        return this.session.rotateKind;
    }

    private void setEditingAxis(Axis axis)
    {
        Axis newAxis = axis;
        Axis newAxis2 = null;

        if (Window.isShiftPressed())
        {
            switch (axis)
            {
                case X:
                    newAxis = Axis.Y;
                    newAxis2 = Axis.Z;
                    break;
                case Y:
                    newAxis = Axis.Z;
                    newAxis2 = Axis.X;
                    break;
                case Z:
                    newAxis = Axis.X;
                    newAxis2 = Axis.Y;
                    break;
            }
        }

        if (this.session.editing && this.session.hotkeyMode)
        {
            /* Blender-style space cycling for keybind operations: repeating
             * the key of the already constrained axis (or plane) steps the
             * space through world → local → parent, while a different axis
             * starts over in the world space every keybind operation begins
             * in. Mouse drags skip this — for them the axis keys only ever
             * pick the constraint, in the space the buttons chose. */
            boolean sameAxis = this.session.rotateKind == RotateKind.AXIS && !this.session.translateScreen && !this.session.scaleAll
                && newAxis == this.session.axis && newAxis2 == this.session.axis2;

            this.setHotkeySpace(sameAxis ? nextHotkeySpace(this.getSpace()) : TransformSpace.WORLD);
        }

        this.session.rotateKind = RotateKind.AXIS;
        this.session.translateScreen = false;
        this.session.scaleAll = false;
        this.session.axis = newAxis;
        this.session.axis2 = newAxis2;

        if (!this.session.editing)
        {
            return;
        }

        this.restore(true);

        if (this.session.useRayDrag())
        {
            UIContext context = this.getContext();

            if (context != null)
            {
                this.beginRayDrag(context.mouseX, context.mouseY);
            }
        }

        /* Re-route an in-progress typed amount onto the freshly picked axis. */
        if (this.numeric.isActive())
        {
            this.applyNumericInput();
        }
    }

    /**
     * Resolve the cursor's current intersection with the drag plane and
     * dispatch to the per-mode handler. Bails silently when the ray turns
     * parallel to the plane so the transform doesn't jump.
     */
    private void applyRayDrag(int mouseX, int mouseY)
    {
        if (!this.session.dragHasStart || this.transform == null)
        {
            return;
        }

        if (this.session.mode == 2)
        {
            this.rotateGizmo.apply(this, mouseX, mouseY);

            return;
        }

        if (this.session.mode == 0)
        {
            this.translateGizmo.apply(this, mouseX, mouseY);
        }
        else if (this.session.mode == 1)
        {
            this.scaleGizmo.apply(this, mouseX, mouseY);
        }
    }

    /** Mouse-wheel depth push during a screen-space grab; see {@link TranslateGizmo#scrollDepth}. */
    public boolean scrollDepth(UIContext context)
    {
        return this.translateGizmo.scrollDepth(this, context);
    }

    /**
     * Rotate around the active axis by the angle the cursor sweeps around the
     * projected gizmo center on screen. Unlike the previous ring-plane
     * projection this stays accurate when the ring faces the camera (where the
     * plane hit degenerates), and the per-frame deltas are unwrapped and
     * accumulated without limit so the user can wind several full turns in
     * either direction.
     */    /**
     * Capture the world-space anchor for ray-based translate. Recomputed when
     * the cursor wraps, so that the delta always restarts from zero relative
     * to the current pointer position.
     */
    private void beginRayDrag(int mouseX, int mouseY)
    {
        if (this.session.drag == null || this.transform == null)
        {
            this.session.dragHasStart = false;

            return;
        }

        switch (this.session.mode)
        {
            case 0:
                this.translateGizmo.begin(this, mouseX, mouseY);
                break;
            case 1:
                this.scaleGizmo.begin(this, mouseX, mouseY);
                break;
            case 2:
                this.rotateGizmo.begin(this, mouseX, mouseY);
                break;
            default:
                this.session.dragHasStart = false;
                break;
        }
    }

    /** Mouse-wheel view-axis roll while sphere-dragging; see {@link RotateGizmo#scrollRoll}. */
    public boolean scrollTrackballRoll(UIContext context)
    {
        return this.rotateGizmo.scrollRoll(this, context);
    }

    private Vector3f getValue()
    {
        if (this.transform == null)
        {
            return new Vector3f();
        }

        if (this.session.mode == 1)
        {
            return this.transform.scale;
        }
        else if (this.session.mode == 2)
        {
            return this.transform.rotate;
        }

        return this.transform.translate;
    }

    private void restore(boolean fully)
    {
        if (this.session.mode == 0 || fully) this.setT(null, this.session.cache.translate.x, this.session.cache.translate.y, this.session.cache.translate.z);
        if (this.session.mode == 1 || fully) this.setS(null, this.session.cache.scale.x, this.session.cache.scale.y, this.session.cache.scale.z);
        if (this.session.mode == 2 || fully) this.setR(null, MathUtils.toDeg(this.session.cache.rotate.x), MathUtils.toDeg(this.session.cache.rotate.y), MathUtils.toDeg(this.session.cache.rotate.z));
    }

    private void disable()
    {
        this.session.reset();
        this.rotateGizmo.resetSphere();
        this.fineCursor.invalidate();
        this.numeric.clear();
        this.popHotkeySpace();
        Gizmo.INSTANCE.clearTrackedTransform(this);

        if (this.handler.hasParent())
        {
            this.handler.removeFromParent();
        }
    }

    public void acceptChanges()
    {
        this.disable();
        this.setTransform(this.transform);
    }

    public void rejectChanges()
    {
        this.disable();

        if (this.transform == null)
        {
            return;
        }

        this.restore(true);
        this.setTransform(this.transform);
    }

    /* Numeric (keyboard) input for hotkey-driven transforms */

    /**
     * Numeric input only rides on the GSR keyboard operations ({@link GizmoEditSession#hotkeyMode}),
     * never on a mouse handle drag. Axis rotation additionally needs a picked ring
     * to apply the typed angle to; the screen-space view (arcball) and trackball
     * turns take the angle directly. Translate and scale always run on an axis
     * (X by default).
     */
    private boolean acceptsNumericInput()
    {
        if (!this.session.editing || !this.session.hotkeyMode || this.transform == null)
        {
            return false;
        }

        /* Screen-space grab spreads one drag across two camera axes, so a single typed
         * scalar is ambiguous — numeric input resumes once X/Y/Z constrains to an axis. */
        if (this.session.translateScreen)
        {
            return false;
        }

        if (this.session.mode != 2)
        {
            return true;
        }

        return this.session.rotateKind != RotateKind.AXIS || this.session.axis != null;
    }

    /**
     * Feed one key to the live numeric buffer and react to the outcome: re-apply the typed value
     * when it changed, cancel numeric mode when backspace empties it, or let the key fall through
     * when it isn't numeric input. The buffer itself lives in {@link GizmoNumericInput}.
     */
    private boolean handleNumericInputKey(UIContext context)
    {
        if (!this.acceptsNumericInput())
        {
            return false;
        }

        KeyAction action = context.getKeyAction();

        if (action != KeyAction.PRESSED && action != KeyAction.REPEAT)
        {
            return false;
        }

        int key = context.getKeyCode();

        /* While typing on the sphere, X/Y aim the typed angle at the
         * horizontal (screen-up axis) or vertical (screen-right axis) turn.
         * Without typed digits they must fall through to the axis keybinds
         * and constrain to a ring, the same as Z — otherwise they read as
         * dead keys. */
        if (this.session.mode == 2 && this.isSphereRotate() && this.numeric.isActive()
            && (key == GLFW.GLFW_KEY_X || key == GLFW.GLFW_KEY_Y))
        {
            this.session.trackballAxis = key == GLFW.GLFW_KEY_Y ? Axis.Y : Axis.X;
            this.applyNumericInput();

            return true;
        }

        switch (this.numeric.handleKey(key))
        {
            case EDITED:
                this.applyNumericInput();

                return true;
            case CLEARED:
                this.stopNumericInput(context);

                return true;
            case UNCHANGED:
                return true;
            default:
                return false;
        }
    }

    /**
     * Erasing the whole buffer cancels numeric mode: rewind to the operation's
     * start and re-anchor the cursor drag at the current pointer so mouse
     * control resumes without a jump.
     */
    private void stopNumericInput(UIContext context)
    {
        this.numeric.clear();
        this.restore(true);

        this.session.lastX = context.mouseX;
        this.session.lastY = context.mouseY;

        /* The cursor was free to roam while typing; re-anchor the precision
         * tracking here so the resumed drag doesn't inherit a stale lag. */
        this.fineCursor.reset(context.mouseX, context.mouseY);

        if (this.session.useRayDrag())
        {
            this.beginRayDrag(context.mouseX, context.mouseY);
        }

        this.setTransform(this.transform);
    }

    /**
     * Recompute the transform from {@link GizmoEditSession#cache} plus the typed amount. The
     * amount is an offset for translate (units) and rotate (degrees) and a
     * factor for scale, applied to the active axis (and {@link #axis2}, or every
     * axis when Ctrl scales uniformly).
     */
    private void applyNumericInput()
    {
        if (this.transform == null)
        {
            return;
        }

        double value = this.numeric.getValue();

        switch (this.session.mode)
        {
            case 0:
                this.applyNumericTranslate(value);
                break;
            case 1:
                this.applyNumericScale(value);
                break;
            case 2:
                switch (this.session.rotateKind)
                {
                    case VIEW:
                        this.applyNumericView(value);
                        break;
                    case TRACKBALL:
                    case ARCBALL:
                        this.applyNumericTrackball(value);
                        break;
                    default:
                        this.applyNumericRotate(value);
                        break;
                }
                break;
        }

        this.setTransform(this.transform);
    }

    private void applyNumericTranslate(double value)
    {
        Vector3f offset = this.spaceTranslateDir(this.session.axis).mul((float) value);

        if (this.session.axis2 != null)
        {
            offset.add(this.spaceTranslateDir(this.session.axis2).mul((float) value));
        }

        this.setT(null,
            this.session.cache.translate.x + offset.x,
            this.session.cache.translate.y + offset.y,
            this.session.cache.translate.z + offset.z
        );
    }

    private void applyNumericScale(double value)
    {
        boolean all = this.isUniformScale();
        Vector3f s = new Vector3f(this.session.cache.scale);

        if (all || this.session.axis == Axis.X || this.session.axis2 == Axis.X) s.x = (float) (this.session.cache.scale.x * value);
        if (all || this.session.axis == Axis.Y || this.session.axis2 == Axis.Y) s.y = (float) (this.session.cache.scale.y * value);
        if (all || this.session.axis == Axis.Z || this.session.axis2 == Axis.Z) s.z = (float) (this.session.cache.scale.z * value);

        this.setS(null, s.x, s.y, s.z);
    }

    private void applyNumericRotate(double value)
    {
        /* With a live ray anchor every space composes about the grabbed ring's axis (PARENT and
         * WORLD included — the parent/world fixed axes, not the bone's own). */
        if (this.session.useRayDrag() && this.session.dragHasStart)
        {
            this.applyAxisRotation(value, this.dragState.rotateParentAxis);

            return;
        }

        if (this.getSpace() == TransformSpace.LOCAL)
        {
            this.applyLocalBodyRotation(value, this.session.cache.rotate);

            return;
        }

        /* PARENT/WORLD without a ray anchor have no axis in reach; the channel add below stands
         * in — exact wherever parent == world. */

        Vector3f source = this.session.cache.rotate;

        float rx = MathUtils.toDeg(source.x);
        float ry = MathUtils.toDeg(source.y);
        float rz = MathUtils.toDeg(source.z);

        if (this.session.axis == Axis.X || this.session.axis2 == Axis.X) rx += value;
        if (this.session.axis == Axis.Y || this.session.axis2 == Axis.Y) ry += value;
        if (this.session.axis == Axis.Z || this.session.axis2 == Axis.Z) rz += value;

        this.setR(null, rx, ry, rz);
    }

    private void applyNumericView(double value)
    {
        this.applyAxisRotation(value, this.dragState.rotateParentAxis);
    }

    private void applyNumericTrackball(double value)
    {
        this.applyAxisRotation(value, this.session.trackballAxis == Axis.Y ? this.dragState.trackballRightLocal : this.dragState.trackballUpLocal);
    }

    /**
     * Premultiply the start orientation ({@link GizmoEditSession#cache}) by a turn of the given
     * degrees about a fixed parent-frame axis, then read the Euler angles back —
     * the composition shared by the view ring, the sphere's typed angles and the
     * LOCAL-space ring (cursor-driven and typed alike). {@code parentAxis} is
     * captured at drag start and stays constant; unwrapping against the live
     * values keeps the channels continuous across decomposition seams.
     */
    public void applyAxisRotation(double degrees, Vector3f parentAxis)
    {
        if (parentAxis.lengthSquared() < 1.0E-8F)
        {
            return;
        }

        Vector3f source = this.session.cache.rotate;
        Vector3f live = this.transform.rotate;

        Matrix3f rotation = new Matrix3f()
            .rotation(MathUtils.toRad((float) degrees), parentAxis)
            .mul(new Matrix3f().rotationZ(source.z).rotateY(source.y).rotateX(source.x));

        Vector3f euler = GizmoRotationMath.continuousEulerZYXDeg(rotation, live);

        this.setR(null, euler.x, euler.y, euler.z);
    }

    /**
     * Post-multiply a base orientation by a turn about the bone's own axis (and
     * the optional second one) and write the Euler angles back. Without a ray
     * anchor this is the exact meaning of "rotate in local space" — it needs no
     * renderer or parent context at all, so it serves the classic cursor drag
     * (base = live, the single-axis composition telescopes exactly) and typed
     * input (base = the cached start).
     */
    private void applyLocalBodyRotation(double degrees, Vector3f baseRotate)
    {
        float rad = MathUtils.toRad((float) degrees);
        Matrix3f rotation = new Matrix3f()
            .rotationZ(baseRotate.z)
            .rotateY(baseRotate.y)
            .rotateX(baseRotate.x);

        GizmoRotationMath.rotateBodyAxis(rotation, rad, this.session.axis);

        if (this.session.axis2 != null)
        {
            GizmoRotationMath.rotateBodyAxis(rotation, rad, this.session.axis2);
        }

        Vector3f live = this.transform.rotate;
        Vector3f euler = GizmoRotationMath.continuousEulerZYXDeg(rotation, live);

        this.setR(null, euler.x, euler.y, euler.z);
    }

    /* Whether Ctrl coerces a scale drag to all three axes (uniform). Model mode turns
     * this off so Ctrl there only snaps, leaving per-axis scaling intact. The S-key
     * uniform scale (session.scaleAll) is unaffected either way. */
    private boolean ctrlUniformScale = true;

    /** Disable the Ctrl → all-axes scale coupling on this controller (Ctrl still snaps). */
    public UIGizmoTransformEditor disableCtrlUniformScale()
    {
        this.ctrlUniformScale = false;

        return this;
    }

    @Override
    public boolean ctrlScalesAllAxes()
    {
        return this.ctrlUniformScale;
    }

    /** Whether the active scale is uniform: the S-key mode, or Ctrl while it still couples to all axes. */
    private boolean isUniformScale()
    {
        return this.session.scaleAll || (this.ctrlUniformScale && Window.isCtrlPressed());
    }

    /* Blender-style snapping: every gesture is free by default and snaps while a
     * modifier is held. Ctrl snaps to the configured grid (unchanged); Alt snaps to
     * a fine {@link #FINE_SNAP} grid and wins when both are held. Alt is the fine
     * modifier (not Shift) because Shift is already spoken for in this gizmo — it
     * both picks a plane constraint on an axis key and slows the cursor for a
     * precision drag — while Alt already denotes "fine" for wheel steps here. Typed
     * numeric input is exact already, so it never snaps. */

    /** Fine-snapping grid step, in the operation's own units (0.1 units, or 0.1°). */
    public static final double FINE_SNAP = 0.1D;

    private boolean shouldSnap(int mode)
    {
        return this.session.editing && this.session.mode == mode && !this.numeric.isActive()
            && (Window.isCtrlPressed() || Window.isAltPressed());
    }

    /** The active grid step for a gesture: Alt forces the fine grid, else the configured coarse one. */
    private static double snapStep(float coarse)
    {
        return Window.isAltPressed() ? FINE_SNAP : coarse;
    }

    private static double snap(double value, double step)
    {
        if (step <= 0D)
        {
            return value;
        }

        /* round onto the grid, then strip binary round-off so a 0.1 grid lands on
         * 0.3 rather than 0.30000000004 (the step widens to a double either way) */
        return Math.round(Math.round(value / step) * step * 1_000_000D) / 1_000_000D;
    }

    public double snapGizmoValue(double value)
    {
        if (this.session.rotateKind != RotateKind.AXIS || !this.shouldSnap(2))
        {
            return value;
        }

        return snap(value, snapStep(BBSSettings.snapRotate.get()));
    }

    @Override
    public void setT(Axis axis, double x, double y, double z)
    {
        if (this.transform == null)
        {
            return;
        }

        this.preCallback();
        this.transform.translate.set((float) x, (float) y, (float) z);
        this.postCallback();
    }

    @Override
    public void setS(Axis axis, double x, double y, double z)
    {
        if (this.transform == null)
        {
            return;
        }

        this.preCallback();
        this.transform.scale.set((float) x, (float) y, (float) z);
        this.postCallback();
    }

    @Override
    public void setR(Axis axis, double x, double y, double z)
    {
        if (this.transform == null)
        {
            return;
        }

        this.preCallback();
        this.transform.rotate.set(MathUtils.toRad((float) x), MathUtils.toRad((float) y), MathUtils.toRad((float) z));
        this.postCallback();
    }

    @Override
    protected boolean subKeyPressed(UIContext context)
    {
        if (this.session.editing)
        {
            if (context.isPressed(GLFW.GLFW_KEY_ENTER))
            {
                this.acceptChanges();

                return true;
            }
            else if (context.isPressed(GLFW.GLFW_KEY_ESCAPE))
            {
                this.rejectChanges();

                return true;
            }
            else if (this.handleNumericInputKey(context))
            {
                return true;
            }
        }

        return super.subKeyPressed(context);
    }

    /** Short label of what the active drag grabs: axis letters, the screen
     *  plane, the view ring, or one of the sphere's rotations. */
    private String editingTargetLabel()
    {
        if (this.session.translateScreen)
        {
            return UIKeys.TRANSFORMS_TARGET_SCREEN.get();
        }

        if (this.session.mode == 2)
        {
            if (this.session.rotateKind == RotateKind.TRACKBALL) return UIKeys.ENGINE_ROTATE_3D_SPHERE_MODE_TRACKBALL.get();
            if (this.session.rotateKind == RotateKind.ARCBALL) return UIKeys.ENGINE_ROTATE_3D_SPHERE_MODE_ARCBALL.get();
            if (this.session.rotateKind == RotateKind.VIEW) return UIKeys.TRANSFORMS_TARGET_VIEW.get();
        }

        if (this.session.mode == 1 && this.isUniformScale())
        {
            return "XYZ";
        }

        String label = this.session.axis == null ? "" : this.session.axis.name();

        if (this.session.axis2 != null)
        {
            label += this.session.axis2.name();
        }

        return label;
    }

    /** Axis letters tint to their gizmo colors; everything else stays white. */
    private int editingTargetColor()
    {
        boolean singleAxis = !this.session.translateScreen
            && this.session.axis != null && this.session.axis2 == null
            && (this.session.mode != 2 || this.session.rotateKind == RotateKind.AXIS)
            && !(this.session.mode == 1 && this.isUniformScale());

        if (!singleAxis)
        {
            return Colors.WHITE;
        }

        if (this.session.axis == Axis.X) return Colors.A100 | Colors.RED;
        if (this.session.axis == Axis.Y) return Colors.A100 | Colors.GREEN;

        return Colors.A100 | Colors.BLUE;
    }

    /** Local/global chip; scale ignores the space toggle and the view/sphere
     *  rotations are screen-driven, so neither gets one. */
    private String editingSpaceLabel()
    {
        if (this.session.mode == 1 || (this.session.mode == 2 && this.session.rotateKind != RotateKind.AXIS))
        {
            return null;
        }

        TransformSpace space = this.getSpace();
        IKey label = space == TransformSpace.LOCAL ? UIKeys.TRANSFORMS_SPACE_LOCAL
            : space == TransformSpace.WORLD ? UIKeys.TRANSFORMS_SPACE_WORLD
            : UIKeys.TRANSFORMS_SPACE_GLOBAL;

        return label.get();
    }

    /**
     * How far the active gesture has moved the transform from where it started
     * (the cached start state), shown at the cursor so any drag — translate,
     * rotate or scale, on any axis, screen plane or sphere — reports its delta.
     * Rotation reads out in degrees, scale as the change in factor.
     */
    private String editingDeltaLabel()
    {
        if (this.transform == null)
        {
            return null;
        }

        Transform cache = this.session.cache;

        if (this.session.mode == 2)
        {
            float dx = MathUtils.toDeg(this.transform.rotate.x - cache.rotate.x);
            float dy = MathUtils.toDeg(this.transform.rotate.y - cache.rotate.y);
            float dz = MathUtils.toDeg(this.transform.rotate.z - cache.rotate.z);

            return "Δ " + formatDelta(dx) + ", " + formatDelta(dy) + ", " + formatDelta(dz) + "°";
        }

        Vector3f from = this.session.mode == 1 ? cache.scale : cache.translate;
        Vector3f to = this.session.mode == 1 ? this.transform.scale : this.transform.translate;

        return "Δ " + formatDelta(to.x - from.x) + ", " + formatDelta(to.y - from.y) + ", " + formatDelta(to.z - from.z);
    }

    private static String formatDelta(float value)
    {
        /* fold -0.00 into 0.00 so a still axis doesn't read as a tiny negative */
        return String.format(Locale.US, "%.2f", value == 0F ? 0F : value);
    }

    @Override
    public void render(UIContext context)
    {
        /* A space switched by a keybind operation shows on the gizmo only with
         * this frame's render, which by now has happened — re-fetch the drag
         * and re-anchor the gesture on the freshly rendered axes (the anchor
         * made at the key press itself was against the previous space's). */
        if (this.session.editing && this.pendingSpaceReanchor)
        {
            this.pendingSpaceReanchor = false;

            GizmoDrag fresh = this.getHotkeyDrag();

            if (fresh != null)
            {
                this.session.drag = fresh;
            }

            if (this.numeric.isActive())
            {
                this.restore(true);
            }

            if (this.session.useRayDrag())
            {
                this.beginRayDrag(context.mouseX, context.mouseY);
            }

            if (this.numeric.isActive())
            {
                this.applyNumericInput();
            }
        }

        if (this.session.editing && !this.numeric.isActive() && this.checker.isTime())
        {
            /* UIContext.mouseX can't be used because when cursor is outside of window
             * its position stops being updated. That's why it has to be queried manually
             * through GLFW...
             *
             * It gets updated outside the window only when one of mouse buttons is
             * being held! */
            GLFW.glfwGetCursorPos(Window.getWindow(), CURSOR_X, CURSOR_Y);

            MinecraftClient mc = MinecraftClient.getInstance();
            int w = mc.getWindow().getWidth();

            double rawX = CURSOR_X[0];
            double fx = Math.ceil(w / (double) context.menu.width);
            int border = 5;
            int borderPadding = border + 1;

            this.fineCursor.update(context.mouseX, context.mouseY);

            if (rawX <= border)
            {
                Window.moveCursor(w - borderPadding, (int) mc.mouse.getY());

                this.session.lastX = context.menu.width - (int) (borderPadding / fx);
                this.checker.mark();

                /* The wrap re-anchors the drag at the teleported position, so the
                 * virtual cursor resets there too — no lag carries across the seam. */
                this.fineCursor.reset(this.session.lastX, context.mouseY);

                if (this.session.useRayDrag()) this.beginRayDrag(this.session.lastX, context.mouseY);
            }
            else if (rawX >= w - border)
            {
                Window.moveCursor(borderPadding, (int) mc.mouse.getY());

                this.session.lastX = (int) (borderPadding / fx);
                this.checker.mark();

                this.fineCursor.reset(this.session.lastX, context.mouseY);

                if (this.session.useRayDrag()) this.beginRayDrag(this.session.lastX, context.mouseY);
            }
            else if (this.session.useRayDrag())
            {
                this.applyRayDrag(this.fineCursor.x(context.mouseX), this.fineCursor.y(context.mouseY));
            }
            else
            {
                int dx = context.mouseX - this.session.lastX;
                Vector3f vector = this.getValue();
                boolean all = this.session.mode == 1 && this.isUniformScale();
                float factor = (float) this.valueModifier(this.session.mode) * (Window.isShiftPressed() ? FineCursor.FACTOR : 1F);

                if (this.session.mode == 0)
                {
                    Vector3f offset = this.spaceTranslateDir(this.session.axis).mul(factor * dx);

                    if (this.session.axis2 != null)
                    {
                        offset.add(this.spaceTranslateDir(this.session.axis2).mul(factor * dx));
                    }

                    this.setT(null, vector.x + offset.x, vector.y + offset.y, vector.z + offset.z);
                }
                else if (this.session.mode == 2 && this.getSpace() == TransformSpace.LOCAL)
                {
                    this.applyLocalBodyRotation(factor * dx, this.transform.rotate);
                }
                else
                {
                    Vector3f vector3f = new Vector3f(vector);

                    if (this.session.mode == 2)
                    {
                        vector3f.mul(180F / MathUtils.PI);
                    }

                    if (this.session.axis == Axis.X || all) vector3f.x += factor * dx;
                    if (this.session.axis == Axis.Y || all) vector3f.y += factor * dx;
                    if (this.session.axis == Axis.Z || all) vector3f.z += factor * dx;
                    if (!all && this.session.axis2 == Axis.X) vector3f.x += factor * dx;
                    if (!all && this.session.axis2 == Axis.Y) vector3f.y += factor * dx;
                    if (!all && this.session.axis2 == Axis.Z) vector3f.z += factor * dx;

                    if (this.session.mode == 1) this.setS(null, vector3f.x, vector3f.y, vector3f.z);
                    if (this.session.mode == 2) this.setR(null, vector3f.x, vector3f.y, vector3f.z);
                }
            }

            if (rawX < border || rawX >= w - border)
            {
                // Cursor wrapped, lastX is already updated
            }
            else
            {
                this.setTransform(this.transform);
                this.session.lastX = context.mouseX;
                this.session.lastY = context.mouseY;
            }
        }

        super.render(context);

        if (this.session.editing)
        {
            FontRenderer font = context.batcher.getFont();
            String op = (this.session.mode == 0 ? UIKeys.TRANSFORMS_TRANSLATE : this.session.mode == 1 ? UIKeys.TRANSFORMS_SCALE : UIKeys.TRANSFORMS_ROTATE).get();
            String target = this.editingTargetLabel();
            String space = this.editingSpaceLabel();

            /* Chip row: the operation on the primary color, then what is
             * grabbed (axis letters in their gizmo colors), then the editing
             * space. The 5s account for textCard's box overhang at the
             * default card offset. */
            int gap = 2;
            int rowWidth = font.getWidth(op) + 5 + gap + font.getWidth(target) + 5;

            if (space != null)
            {
                rowWidth += gap + font.getWidth(space) + 5;
            }

            int x = this.area.mx(rowWidth) + 3;
            int y = this.area.my(font.getHeight());

            context.batcher.textCard(op, x, y, Colors.WHITE, BBSColors.primaryColor(Colors.A50));
            x += font.getWidth(op) + 5 + gap;
            context.batcher.textCard(target, x, y, this.editingTargetColor(), Colors.A50);

            if (space != null)
            {
                x += font.getWidth(target) + 5 + gap;
                context.batcher.textCard(space, x, y, Colors.LIGHTEST_GRAY, Colors.A50);
            }

            /* Label echoed both at the cursor and (when typing) under the info row. */
            String numericLabel = null;

            if (this.session.axis != null)
            {
                Vector3f v = this.getValue();
                float val = this.session.axis == Axis.X ? v.x : (this.session.axis == Axis.Y ? v.y : v.z);

                if (this.session.mode == 2)
                {
                    val = MathUtils.toDeg(val);
                }

                String valueLabel = String.format(Locale.US, "%.2f", val);

                if (this.session.axis2 != null)
                {
                    float val2 = this.session.axis2 == Axis.X ? v.x : (this.session.axis2 == Axis.Y ? v.y : v.z);

                    if (this.session.mode == 2)
                    {
                        val2 = MathUtils.toDeg(val2);
                    }

                    valueLabel += ", " + String.format(Locale.US, "%.2f", val2);
                }

                /* While typing, lead with the raw input so the user sees exactly
                 * what they've entered, with the resulting value in parentheses. */
                String cursorLabel = this.numeric.isActive()
                    ? this.numeric.getDisplay() + " (" + valueLabel + ")"
                    : valueLabel;

                if (this.numeric.isActive())
                {
                    numericLabel = cursorLabel;
                }

                context.batcher.textCard(cursorLabel, context.mouseX + 12, context.mouseY + 12, Colors.WHITE, Colors.A50);
            }
            else if (this.numeric.isActive())
            {
                /* The view ring and the sphere have no single axis component to
                 * echo, so show the typed angle, plus the aimed direction. */
                String prefix = this.isSphereRotate() ? (this.session.trackballAxis == Axis.Y ? "X" : "Y") : "";

                numericLabel = prefix + this.numeric.getDisplay() + "°";

                context.batcher.textCard(numericLabel, context.mouseX + 12, context.mouseY + 12, Colors.WHITE, Colors.A50);
            }

            /* Mirror the live numeric input on its own card right under the info row. */
            if (numericLabel != null)
            {
                int nx = this.area.mx(font.getWidth(numericLabel));
                int ny = y + font.getHeight() + 8;

                context.batcher.textCard(numericLabel, nx, ny, Colors.WHITE, BBSColors.primaryColor(Colors.A50));
            }

            /* Delta card at the cursor: how much this drag has changed the value so
             * far. Shown for every gesture (translate/rotate/scale, any constraint),
             * a line under the value label when there is one. */
            String delta = this.editingDeltaLabel();

            if (delta != null)
            {
                int dy = this.session.axis != null || this.numeric.isActive() ? 24 : 12;

                context.batcher.textCard(delta, context.mouseX + 12, context.mouseY + dy, Colors.WHITE, Colors.A50);
            }
        }
    }

    public static class UITransformHandler extends UIElement
    {
        private UIGizmoTransformEditor transform;

        public UITransformHandler(UIGizmoTransformEditor transform)
        {
            this.transform = transform;
        }

        @Override
        protected boolean subMouseClicked(UIContext context)
        {
            if (this.transform.isEditing())
            {
                if (context.mouseButton == 0)
                {
                    this.transform.acceptChanges();

                    return true;
                }
                else if (context.mouseButton == 1)
                {
                    this.transform.rejectChanges();

                    return true;
                }
            }
            
            return super.subMouseClicked(context);
        }

        @Override
        protected boolean subMouseScrolled(UIContext context)
        {
            /* While trackball-dragging the wheel rolls about the view axis (arcball);
             * during a screen-space grab it drives depth; otherwise it keeps adjusting
             * the drag sensitivity amplifier as before. */
            if (this.transform.scrollTrackballRoll(context))
            {
                return true;
            }

            if (this.transform.scrollDepth(context))
            {
                return true;
            }

            UITrackpad.updateAmplifier(context);

            return true;
        }
    }
}
