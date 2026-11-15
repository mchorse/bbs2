package mchorse.bbs_mod.ui.framework.elements.input.gizmo;

import org.lwjgl.input.Mouse;
import mchorse.bbs_mod.graphics.window.GameWindow;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.IValueNotifier;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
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
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.Gizmo;
import mchorse.bbs_mod.ui.utils.GizmoDrag;
import mchorse.bbs_mod.ui.utils.GizmoJacobian;
import mchorse.bbs_mod.ui.utils.TransformSpace;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.keys.KeyAction;
import mchorse.bbs_mod.utils.Axis;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.Timer;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.Minecraft;
import org.joml.Matrix3f;
import org.joml.Vector3f;
import mchorse.bbs_mod.graphics.window.Input;

import java.util.Locale;
import java.util.function.Supplier;

public class UIGizmoTransformEditor extends UIElement implements GizmoContext
{
    private static final double[] CURSOR_X = new double[1];
    private static final double[] CURSOR_Y = new double[1];

    /** Fine-snapping grid step, in the operation's own units (0.1 units, or 0.1°). */
    public static final double FINE_SNAP = 0.1D;

    private Transform transform;
    private Runnable preCallback;
    private Runnable postCallback;
    private Runnable editStartCallback;
    private Runnable editEndCallback;

    private final GizmoEditSession session = new GizmoEditSession();
    private Timer checker = new Timer(30);

    private final GizmoDragState dragState = new GizmoDragState();
    private final TranslateGizmo translateGizmo = new TranslateGizmo();
    private final ScaleGizmo scaleGizmo = new ScaleGizmo();
    private final RotateGizmo rotateGizmo = new RotateGizmo();

    private Supplier<GizmoDrag> hotkeyDragSupplier;
    private TransformSpace spaceBeforeHotkeys;
    private boolean pendingSpaceReanchor;
    private final GizmoNumericInput numeric = new GizmoNumericInput();

    private final FineCursor fineCursor = new FineCursor();

    private UITransformHandler handler;

    private boolean ctrlUniformScale = true;

    private static TransformSpace nextHotkeySpace(TransformSpace space)
    {
        if (space == TransformSpace.WORLD) return TransformSpace.LOCAL;
        if (space == TransformSpace.LOCAL) return TransformSpace.PARENT;

        return TransformSpace.WORLD;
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

    public UIGizmoTransformEditor()
    {
        this.handler = new UITransformHandler(this);

        this.noCulling();
    }

    protected void refreshDisplay()
    {}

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

    public UIGizmoTransformEditor editStart(Runnable callback)
    {
        this.editStartCallback = callback;

        return this;
    }

    public UIGizmoTransformEditor editEnd(Runnable callback)
    {
        this.editEndCallback = callback;

        return this;
    }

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

    public TransformSpace getSpace()
    {
        TransformSpace[] values = TransformSpace.values();

        return values[MathUtils.clamp(BBSSettings.transformSpace.get(), 0, values.length - 1)];
    }

    protected IKey getSpaceLabel()
    {
        return switch (this.getSpace())
        {
            case PARENT -> UIKeys.TRANSFORMS_SPACE_GLOBAL;
            case LOCAL -> UIKeys.TRANSFORMS_SPACE_LOCAL;
            case WORLD -> UIKeys.TRANSFORMS_SPACE_WORLD;
        };
    }

    protected void setSpace(TransformSpace space)
    {
        BBSSettings.transformSpace.set(space.ordinal());
    }

    protected void toggleSpace()
    {
        this.setSpace(this.getSpace().next());
        this.pendingSpaceReanchor = this.session.editing;
    }

    private void pushHotkeySpace()
    {
        if (this.spaceBeforeHotkeys == null)
        {
            this.spaceBeforeHotkeys = this.getSpace();
        }

        this.setHotkeySpace(TransformSpace.WORLD);
    }

    private void popHotkeySpace()
    {
        this.pendingSpaceReanchor = false;

        if (this.spaceBeforeHotkeys != null)
        {
            this.setSpace(this.spaceBeforeHotkeys);
            this.spaceBeforeHotkeys = null;
        }
    }

    private void setHotkeySpace(TransformSpace space)
    {
        if (this.getSpace() != space)
        {
            this.setSpace(space);
            this.pendingSpaceReanchor = true;
        }
    }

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

    private void worldTranslateDir(Axis axis, Vector3f dir)
    {
        GizmoDrag drag = this.getHotkeyDrag();

        if (drag == null)
        {
            return;
        }

        GizmoJacobian.inverse(drag.translateJacobian).getColumn(axis.ordinal(), dir);
    }

    public UIGizmoTransformEditor enableHotkeys()
    {
        return this.enableHotkeys(() -> true);
    }

    public UIGizmoTransformEditor enableHotkeys(Supplier<Boolean> enabled)
    {
        IKey category = UIKeys.TRANSFORMS_KEYS_CATEGORY;
        Supplier<Boolean> active = () -> enabled.get() && this.session.editing;

        this.keys().register(Keys.TRANSFORMATIONS_TRANSLATE, () -> this.enableMode(0)).strict().active(enabled).category(category);
        this.keys().register(Keys.TRANSFORMATIONS_SCALE, () -> this.enableMode(1)).strict().active(enabled).category(category);
        this.keys().register(Keys.TRANSFORMATIONS_ROTATE, () -> this.enableMode(2)).strict().active(enabled).category(category);
        this.keys().register(Keys.TRANSFORMATIONS_TOGGLE_SPACE, () ->
        {
            this.toggleSpace();
            UIUtils.playClick();
        }).strict().active(enabled).category(category);
        this.keys().register(Keys.TRANSFORMATIONS_X, () -> this.setEditingAxis(Axis.X)).active(active).category(category);
        this.keys().register(Keys.TRANSFORMATIONS_Y, () -> this.setEditingAxis(Axis.Y)).active(active).category(category);
        this.keys().register(Keys.TRANSFORMATIONS_Z, () -> this.setEditingAxis(Axis.Z)).active(active).category(category);

        return this;
    }

    public Transform getTransform()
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

    public boolean isScreenTranslate()
    {
        return this.session.translateScreen;
    }

    public boolean isAllAxesScale()
    {
        return this.session.scaleAll;
    }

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
        this.pushHotkeySpace();

        GizmoDrag drag = this.getHotkeyDrag();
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
        if (!this.session.editing)
        {
            this.popHotkeySpace();
        }
    }

    private UIContext beginEdit(GizmoDrag drag)
    {
        UIContext context = this.getContext();

        if (context == null || this.transform == null || (drag != null && drag.isInert()))
        {
            return null;
        }

        this.numeric.clear();

        if (this.session.editing)
        {
            this.restoreEditStart();
        }

        return context;
    }

    private void finishEdit(UIContext context, Runnable anchor)
    {
        this.prepareEditStart();
        this.captureEditStart();
        Gizmo.INSTANCE.trackTransform(this);

        anchor.run();

        if (!this.handler.hasParent())
        {
            context.menu.overlay.add(this.handler);
        }
    }

    private void anchorRayDrag(int mouseX, int mouseY)
    {
        if (this.session.useRayDrag())
        {
            this.beginRayDrag(mouseX, mouseY);
        }
    }

    private void enableHotkeyAxis(int mode, Axis axis, GizmoDrag drag)
    {
        UIContext context = this.beginEdit(drag);

        if (context == null)
        {
            return;
        }

        this.session.begin(mode, axis, null, RotateKind.AXIS, false, false, true, drag, context.mouseX, context.mouseY);
        this.finishEdit(context, () -> this.anchorRayDrag(context.mouseX, context.mouseY));
    }

    public void enableMode(int mode, Axis axis, Axis axis2, GizmoDrag drag)
    {
        UIContext context = this.beginEdit(drag);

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

    private void enableSphere(RotateKind kind, GizmoDrag drag, boolean hotkeyMode)
    {
        UIContext context = this.beginEdit(drag);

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
        UIContext context = this.beginEdit(drag);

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

    public void enableScreenTranslate(GizmoDrag drag, boolean hotkeyMode)
    {
        UIContext context = this.beginEdit(drag);

        if (context == null)
        {
            return;
        }

        this.session.begin(0, Axis.X, Axis.Y, RotateKind.AXIS, true, false, hotkeyMode, drag, context.mouseX, context.mouseY);
        this.finishEdit(context, () -> this.anchorRayDrag(context.mouseX, context.mouseY));
    }

    public void enableScaleAll(GizmoDrag drag, boolean hotkeyMode)
    {
        UIContext context = this.beginEdit(drag);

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

        this.restoreEditStart();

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

    public boolean scrollDepth(UIContext context)
    {
        return this.translateGizmo.scrollDepth(this, context);
    }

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

    /**
     * Snapshot the state an edit starts from: the restore point of rejecting the edit and of
     * switching its mode, axis or numeric input mid-edit.
     */
    protected void captureEditStart()
    {
        this.session.cache.copy(this.transform);
    }

    /** Put the state {@link #captureEditStart()} saved back. */
    protected void restoreEditStart()
    {
        this.setT(null, this.session.cache.translate.x, this.session.cache.translate.y, this.session.cache.translate.z);
        this.setS(null, this.session.cache.scale.x, this.session.cache.scale.y, this.session.cache.scale.z);
        this.setR(null, MathUtils.toDeg(this.session.cache.rotate.x), MathUtils.toDeg(this.session.cache.rotate.y), MathUtils.toDeg(this.session.cache.rotate.z));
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
        if (this.editEndCallback != null)
        {
            this.editEndCallback.run();
        }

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

        this.restoreEditStart();
        this.setTransform(this.transform);

        if (this.editEndCallback != null)
        {
            this.editEndCallback.run();
        }
    }

    /* Numeric (keyboard) input for hotkey-driven transforms */

    private boolean acceptsNumericInput()
    {
        if (!this.session.editing || !this.session.hotkeyMode || this.transform == null)
        {
            return false;
        }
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
        if (this.session.mode == 2 && this.isSphereRotate() && this.numeric.isActive()
            && (key == Input.KEY_X || key == Input.KEY_Y))
        {
            this.session.trackballAxis = key == Input.KEY_Y ? Axis.Y : Axis.X;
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

    private void stopNumericInput(UIContext context)
    {
        this.numeric.clear();
        this.restoreEditStart();

        this.session.lastX = context.mouseX;
        this.session.lastY = context.mouseY;

        this.fineCursor.reset(context.mouseX, context.mouseY);

        if (this.session.useRayDrag())
        {
            this.beginRayDrag(context.mouseX, context.mouseY);
        }

        this.setTransform(this.transform);
    }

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
        Vector3f start = this.compositeScale(this.session.cache.scale);
        Vector3f s = new Vector3f(start);

        if (all || this.session.axis == Axis.X || this.session.axis2 == Axis.X) s.x = (float) (start.x * value);
        if (all || this.session.axis == Axis.Y || this.session.axis2 == Axis.Y) s.y = (float) (start.y * value);
        if (all || this.session.axis == Axis.Z || this.session.axis2 == Axis.Z) s.z = (float) (start.z * value);

        this.setCompositeS(s.x, s.y, s.z);
    }

    private void applyNumericRotate(double value)
    {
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

        Vector3f source = this.compositeRotate(this.session.cache.rotate);

        float rx = MathUtils.toDeg(source.x);
        float ry = MathUtils.toDeg(source.y);
        float rz = MathUtils.toDeg(source.z);

        if (this.session.axis == Axis.X || this.session.axis2 == Axis.X) rx += value;
        if (this.session.axis == Axis.Y || this.session.axis2 == Axis.Y) ry += value;
        if (this.session.axis == Axis.Z || this.session.axis2 == Axis.Z) rz += value;

        this.setCompositeR(rx, ry, rz);
    }

    private void applyNumericView(double value)
    {
        this.applyAxisRotation(value, this.dragState.rotateParentAxis);
    }

    private void applyNumericTrackball(double value)
    {
        this.applyAxisRotation(value, this.session.trackballAxis == Axis.Y ? this.dragState.trackballRightLocal : this.dragState.trackballUpLocal);
    }

    public void applyAxisRotation(double degrees, Vector3f parentAxis)
    {
        if (parentAxis.lengthSquared() < 1.0E-8F)
        {
            return;
        }

        Vector3f source = this.compositeRotate(this.session.cache.rotate);
        Vector3f live = this.compositeRotate(this.transform.rotate);

        Matrix3f deltaLocal = new Matrix3f().rotation(MathUtils.toRad((float) degrees), parentAxis);
        Vector3f euler = GizmoRotationMath.applyLocalDeltaDeg(deltaLocal, source, live);

        this.setCompositeR(euler.x, euler.y, euler.z);
    }

    private void applyLocalBodyRotation(double degrees, Vector3f storedRotate)
    {
        float rad = MathUtils.toRad((float) degrees);
        Vector3f baseRotate = this.compositeRotate(storedRotate);
        Matrix3f rotation = new Matrix3f()
            .rotationZ(baseRotate.z)
            .rotateY(baseRotate.y)
            .rotateX(baseRotate.x);

        GizmoRotationMath.rotateBodyAxis(rotation, rad, this.session.axis);

        if (this.session.axis2 != null)
        {
            GizmoRotationMath.rotateBodyAxis(rotation, rad, this.session.axis2);
        }

        Vector3f live = this.compositeRotate(this.transform.rotate);
        Vector3f euler = GizmoRotationMath.continuousEulerZYXDeg(rotation, baseRotate, live);

        this.setCompositeR(euler.x, euler.y, euler.z);
    }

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

    private boolean shouldSnap(int mode)
    {
        return this.session.editing && this.session.mode == mode && !this.numeric.isActive()
            && (Window.isCtrlPressed() || Window.isAltPressed());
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
    public Vector3f compositeRotate(Vector3f stored)
    {
        GizmoDrag drag = this.session.drag;
        Vector3f composite = new Vector3f(stored);

        return drag == null ? composite : composite.mul(drag.gain).add(drag.rotateOffset);
    }

    @Override
    public Vector3f compositeScale(Vector3f stored)
    {
        GizmoDrag drag = this.session.drag;
        Vector3f composite = new Vector3f(stored);

        return drag == null ? composite : composite.mul(drag.gain).add(drag.scaleOffset);
    }

    @Override
    public void setCompositeR(double x, double y, double z)
    {
        GizmoDrag drag = this.session.drag;

        if (drag == null)
        {
            this.setR(null, x, y, z);
        }
        else if (!drag.isInert())
        {
            double ox = MathUtils.toDeg(drag.rotateOffset.x);
            double oy = MathUtils.toDeg(drag.rotateOffset.y);
            double oz = MathUtils.toDeg(drag.rotateOffset.z);

            this.setR(null, (x - ox) / drag.gain, (y - oy) / drag.gain, (z - oz) / drag.gain);
        }
    }

    @Override
    public void setCompositeS(double x, double y, double z)
    {
        GizmoDrag drag = this.session.drag;

        if (drag == null)
        {
            this.setS(null, x, y, z);
        }
        else if (!drag.isInert())
        {
            this.setS(null, (x - drag.scaleOffset.x) / drag.gain, (y - drag.scaleOffset.y) / drag.gain, (z - drag.scaleOffset.z) / drag.gain);
        }
    }

    @Override
    protected boolean subKeyPressed(UIContext context)
    {
        if (this.session.editing)
        {
            if (context.isPressed(Input.KEY_ENTER))
            {
                this.acceptChanges();

                return true;
            }
            else if (context.isPressed(Input.KEY_ESCAPE))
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

        return this.getSpaceLabel().get();
    }

    @Override
    public void render(UIContext context)
    {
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
                this.restoreEditStart();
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
            Input.getCursorPos(CURSOR_X, CURSOR_Y);

            Minecraft mc = Minecraft.getMinecraft();
            int w = GameWindow.get().getWidth();

            double rawX = CURSOR_X[0];
            double fx = Math.ceil(w / (double) context.menu.width);
            int border = 5;
            int borderPadding = border + 1;

            this.fineCursor.update(context.mouseX, context.mouseY);

            if (rawX <= border)
            {
                Window.moveCursor(w - borderPadding, (int) (mc.displayHeight - Mouse.getY() - 1));

                this.session.lastX = context.menu.width - (int) (borderPadding / fx);
                this.checker.mark();
                this.fineCursor.reset(this.session.lastX, context.mouseY);

                if (this.session.useRayDrag()) this.beginRayDrag(this.session.lastX, context.mouseY);
            }
            else if (rawX >= w - border)
            {
                Window.moveCursor(borderPadding, (int) (mc.displayHeight - Mouse.getY() - 1));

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
                    Vector3f vector3f = this.session.mode == 2 ? this.compositeRotate(vector) : this.compositeScale(vector);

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

                    if (this.session.mode == 1) this.setCompositeS(vector3f.x, vector3f.y, vector3f.z);
                    if (this.session.mode == 2) this.setCompositeR(vector3f.x, vector3f.y, vector3f.z);
                }
            }

            if (rawX < border || rawX >= w - border)
            {}
            else
            {
                this.setTransform(this.transform);
                this.session.lastX = context.mouseX;
                this.session.lastY = context.mouseY;
            }
        }

        super.render(context);
    }

    private void renderHud(UIContext context)
    {
        if (!this.session.editing)
        {
            return;
        }

        Area viewport = context.menu.viewport;
        FontRenderer font = context.batcher.getFont();
        String op = (this.session.mode == 0 ? UIKeys.TRANSFORMS_TRANSLATE : this.session.mode == 1 ? UIKeys.TRANSFORMS_SCALE : UIKeys.TRANSFORMS_ROTATE).get();
        String target = this.editingTargetLabel();
        String space = this.editingSpaceLabel();

        int gap = 2;
        int rowWidth = font.getWidth(op) + 5 + gap + font.getWidth(target) + 5;

        if (space != null)
        {
            rowWidth += gap + font.getWidth(space) + 5;
        }

        int x = viewport.mx(rowWidth);
        int y = viewport.y + 8;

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
            String prefix = this.isSphereRotate() ? (this.session.trackballAxis == Axis.Y ? "X" : "Y") : "";

            numericLabel = prefix + this.numeric.getDisplay() + "°";

            context.batcher.textCard(numericLabel, context.mouseX + 12, context.mouseY + 12, Colors.WHITE, Colors.A50);
        }

        if (numericLabel != null)
        {
            int nx = viewport.mx(font.getWidth(numericLabel));
            int ny = y + font.getHeight() + 8;

            context.batcher.textCard(numericLabel, nx, ny, Colors.WHITE, BBSColors.primaryColor(Colors.A50));
        }
    }

    public static class UITransformHandler extends UIElement
    {
        private UIGizmoTransformEditor transform;

        public UITransformHandler(UIGizmoTransformEditor transform)
        {
            this.transform = transform;

            this.noCulling();
        }

        @Override
        public void render(UIContext context)
        {
            super.render(context);

            this.transform.renderHud(context);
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
            if (this.transform.scrollTrackballRoll(context))
            {
                return true;
            }

            this.transform.scrollDepth(context);

            return true;
        }
    }
}
