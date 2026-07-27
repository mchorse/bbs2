package mchorse.bbs_mod.ui.framework.elements.input;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.UIGizmoTransformEditor;
import mchorse.bbs_mod.ui.framework.elements.utils.KeyframeAccent;
import mchorse.bbs_mod.ui.utils.IWorldTransformProvider;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.WorldTransformClipboard;
import mchorse.bbs_mod.ui.utils.WorldTransformSolver;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Axis;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.pose.Transform;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.lwjgl.glfw.GLFW;

import java.util.function.Supplier;

/**
 * Transformation editor GUI (compact layout: CONTROL_HEIGHT rows, MARGIN between).
 */
public abstract class UITransform extends UIGizmoTransformEditor
{
    public UITrackpad tx;
    public UITrackpad ty;
    public UITrackpad tz;
    public UITrackpad sx;
    public UITrackpad sy;
    public UITrackpad sz;
    public UITrackpad rx;
    public UITrackpad ry;
    public UITrackpad rz;

    protected UIIcon iconT;
    protected UIIcon iconS;
    protected UIIcon iconR;

    protected UIElement scaleRow;

    private boolean uniformDrag;
    private boolean uniformScale;

    /** Host hook for world-space copy/paste; when null those context actions don't appear. */
    private IWorldTransformProvider worldProvider;

    public UITransform()
    {
        super();

        IKey raw = IKey.constant("%s (%s)");

        this.tx = new UITrackpad((value) -> this.internalSetT(value, Axis.X)).block().onlyNumbers();
        this.tx.tooltip(raw.format(UIKeys.TRANSFORMS_TRANSLATE, UIKeys.GENERAL_X));
        this.tx.textbox.setColor(Colors.RED);
        this.ty = new UITrackpad((value) -> this.internalSetT(value, Axis.Y)).block().onlyNumbers();
        this.ty.tooltip(raw.format(UIKeys.TRANSFORMS_TRANSLATE, UIKeys.GENERAL_Y));
        this.ty.textbox.setColor(Colors.GREEN);
        this.tz = new UITrackpad((value) -> this.internalSetT(value, Axis.Z)).block().onlyNumbers();
        this.tz.tooltip(raw.format(UIKeys.TRANSFORMS_TRANSLATE, UIKeys.GENERAL_Z));
        this.tz.textbox.setColor(Colors.BLUE);

        this.sx = new UITrackpad((value) ->
        {
            this.internalSetS(value, Axis.X);
            this.syncScale(value);
        }).disableCanceling();
        this.sx.onlyNumbers().tooltip(raw.format(UIKeys.TRANSFORMS_SCALE, UIKeys.GENERAL_X));
        this.sx.textbox.setColor(Colors.RED);
        this.sy = new UITrackpad((value) ->
        {
            this.internalSetS(value, Axis.Y);
            this.syncScale(value);
        }).disableCanceling();
        this.sy.onlyNumbers().tooltip(raw.format(UIKeys.TRANSFORMS_SCALE, UIKeys.GENERAL_Y));
        this.sy.textbox.setColor(Colors.GREEN);
        this.sz = new UITrackpad((value) ->
        {
            this.internalSetS(value, Axis.Z);
            this.syncScale(value);
        }).disableCanceling();
        this.sz.onlyNumbers().tooltip(raw.format(UIKeys.TRANSFORMS_SCALE, UIKeys.GENERAL_Z));
        this.sz.textbox.setColor(Colors.BLUE);

        this.rx = new UITrackpad((value) -> this.internalSetR(value, Axis.X)).degrees().onlyNumbers();
        this.rx.tooltip(raw.format(UIKeys.TRANSFORMS_ROTATE, UIKeys.GENERAL_X));
        this.rx.textbox.setColor(Colors.RED);
        this.ry = new UITrackpad((value) -> this.internalSetR(value, Axis.Y)).degrees().onlyNumbers();
        this.ry.tooltip(raw.format(UIKeys.TRANSFORMS_ROTATE, UIKeys.GENERAL_Y));
        this.ry.textbox.setColor(Colors.GREEN);
        this.rz = new UITrackpad((value) -> this.internalSetR(value, Axis.Z)).degrees().onlyNumbers();
        this.rz.tooltip(raw.format(UIKeys.TRANSFORMS_ROTATE, UIKeys.GENERAL_Z));
        this.rz.textbox.setColor(Colors.BLUE);

        this.w(1F).column(2).stretch().vertical();

        this.iconT = new UIIcon(Icons.ALL_DIRECTIONS, null);
        this.iconS = new UIIcon(Icons.SCALE, (b) -> this.toggleUniformScale());
        this.iconS.tooltip(UIKeys.TRANSFORMS_UNIFORM_SCALE);
        this.iconR = new UIIcon(Icons.REFRESH, null);

        /* Gotta make the rows perfectly aligned */
        this.iconT.h(UIConstants.CONTROL_HEIGHT);
        this.iconS.h(UIConstants.CONTROL_HEIGHT);
        this.iconR.h(UIConstants.CONTROL_HEIGHT);
        this.tx.marginRight(2);
        this.ty.marginRight(2);
        this.sx.marginRight(2);
        this.sy.marginRight(2);
        this.rx.marginRight(2);
        this.ry.marginRight(2);

        this.iconT.disabledColor = this.iconS.disabledColor = this.iconR.disabledColor = Colors.WHITE;
        this.iconT.hoverColor = this.iconS.hoverColor = this.iconR.hoverColor = Colors.WHITE;

        this.iconT.setEnabled(false);
        this.iconR.setEnabled(false);

        this.add(UI.row(0, 0, UIConstants.CONTROL_HEIGHT, this.iconT, this.tx, this.ty, this.tz));
        this.add(this.scaleRow = UI.row(0, 0, UIConstants.CONTROL_HEIGHT, this.iconS, this.sx, this.sy, this.sz));
        this.add(UI.row(0, 0, UIConstants.CONTROL_HEIGHT, this.iconR, this.rx, this.ry, this.rz));

        this.context((menu) ->
        {
            ListType transforms = Window.getClipboardList();

            if (transforms != null && transforms.size() < 9)
            {
                transforms = null;
            }

            menu.autoKeys().action(Icons.COPY, UIKeys.TRANSFORMS_CONTEXT_COPY, this::copyTransformations);

            if (transforms != null)
            {
                final ListType innerList = transforms;

                menu.action(Icons.PASTE, UIKeys.TRANSFORMS_CONTEXT_PASTE, () -> this.pasteAll(innerList));
                menu.action(Icons.ALL_DIRECTIONS, UIKeys.TRANSFORMS_CONTEXT_PASTE_TRANSLATION, () -> this.pasteTranslation(this.getVector(innerList, 0)));
                menu.action(Icons.MAXIMIZE, UIKeys.TRANSFORMS_CONTEXT_PASTE_SCALE, () -> this.pasteScale(this.getVector(innerList, 3)));
                menu.action(Icons.REFRESH, UIKeys.TRANSFORMS_CONTEXT_PASTE_ROTATION, () -> this.pasteRotation(this.getVector(innerList, 6)));
            }

            if (this.worldProvider != null && this.worldProvider.getWorldMatrix(new Matrix4f()))
            {
                menu.action(Icons.GLOBE, UIKeys.TRANSFORMS_CONTEXT_COPY_WORLD, this::copyWorldTransform);

                if (WorldTransformClipboard.has())
                {
                    menu.action(Icons.GLOBE, UIKeys.TRANSFORMS_CONTEXT_PASTE_WORLD, this::pasteWorldTransform);
                }
            }

            menu.action(Icons.CLOSE, UIKeys.TRANSFORMS_CONTEXT_RESET, this::reset);
        });

        this.w(190).h(3 * UIConstants.CONTROL_HEIGHT);

        this.keys().register(Keys.COPY, this::copyTransformations).inside().label(UIKeys.TRANSFORMS_CONTEXT_COPY);
        this.keys().register(Keys.PASTE, () ->
        {
            ListType transforms = Window.getClipboardList();

            if (transforms != null && transforms.size() < 9)
            {
                transforms = null;
            }

            if (transforms != null)
            {
                this.pasteAll(transforms);
            }
        }).inside().label(UIKeys.TRANSFORMS_CONTEXT_PASTE);

        /* World copy/paste no-ops without a world provider, so these stay harmless on the editors
         * that don't support it (they just never capture/apply anything there). */
        this.keys().register(Keys.TRANSFORMATIONS_COPY_WORLD, this::copyWorldTransform).inside().label(UIKeys.TRANSFORMS_CONTEXT_COPY_WORLD);
        this.keys().register(Keys.TRANSFORMATIONS_PASTE_WORLD, this::pasteWorldTransform).inside().label(UIKeys.TRANSFORMS_CONTEXT_PASTE_WORLD);
    }

    /**
     * Adds the reset hotkey to the gizmo operations, so the context menu's reset is also
     * reachable from the keyboard while working in the viewport. It shares the hosts' gate,
     * which is what keeps two coexisting transforms from both wiping themselves, and stands
     * down mid-gesture — a drag rewrites the transform from its start cache every frame, so
     * a reset there would be stomped on the next one.
     */
    @Override
    public UITransform enableHotkeys(Supplier<Boolean> enabled)
    {
        super.enableHotkeys(enabled);

        this.keys()
            .register(Keys.TRANSFORMATIONS_RESET, this::reset)
            .active(() -> enabled.get() && !this.isEditing())
            .category(UIKeys.TRANSFORMS_KEYS_CATEGORY);

        return this;
    }

    /**
     * The transform is one animatable unit (a single {@code Transform} track), so its keyframe
     * accent forwards to every channel field — they all wash together with the shared state.
     */
    @Override
    public UIElement accent(Supplier<KeyframeAccent> accent)
    {
        for (UITrackpad trackpad : new UITrackpad[] {this.tx, this.ty, this.tz, this.sx, this.sy, this.sz, this.rx, this.ry, this.rz})
        {
            trackpad.accent(accent);
        }

        return super.accent(accent);
    }

    protected void toggleUniformScale()
    {
        this.uniformScale = !this.uniformScale;

        this.scaleRow.removeAll();

        if (this.uniformScale)
        {
            this.scaleRow.add(this.iconS, this.sx);
        }
        else
        {
            this.scaleRow.add(this.iconS, this.sx, this.sy, this.sz);
        }

        UIElement parentContainer = this.getParentContainer();

        if (parentContainer != null)
        {
            parentContainer.resize();
        }
    }

    protected boolean isUniformScale()
    {
        return this.uniformDrag || Window.isKeyPressed(GLFW.GLFW_KEY_SPACE);
    }

    private void syncScale(double value)
    {
        if (this.isUniformScale())
        {
            this.fillS(value, value, value);
            this.setS(null, value, value, value);
        }
    }

    public void fillSetT(double x, double y, double z)
    {
        this.fillT(x, y, z);
        this.setT(null, x, y, z);
    }

    public void fillSetS(double x, double y, double z)
    {
        this.fillS(x, y, z);
        this.setS(null, x, y, z);
    }

    public void fillSetR(double x, double y, double z)
    {
        this.fillR(x, y, z);
        this.setR(null, x, y, z);
    }

    /**
     * Whether the user is interacting with any of the transform's fields —
     * per-frame display refreshers skip the widget then, so they don't fight
     * the input.
     */
    public boolean isInteracting()
    {
        for (UITrackpad trackpad : new UITrackpad[] {this.tx, this.ty, this.tz, this.sx, this.sy, this.sz, this.rx, this.ry, this.rz})
        {
            if (trackpad.isDragging() || trackpad.textbox.isFocused())
            {
                return true;
            }
        }

        return false;
    }

    public void fillT(double x, double y, double z)
    {
        this.tx.setValue(x);
        this.ty.setValue(y);
        this.tz.setValue(z);
    }

    public void fillS(double x, double y, double z)
    {
        this.sx.setValue(x);
        this.sy.setValue(y);
        this.sz.setValue(z);
    }

    public void fillR(double x, double y, double z)
    {
        this.rx.setValue(x);
        this.ry.setValue(y);
        this.rz.setValue(z);
    }

    protected void internalSetT(double x, Axis axis)
    {
        try
        {
            this.setT(axis,
                axis == Axis.X ? x : this.tx.value,
                axis == Axis.Y ? x : this.ty.value,
                axis == Axis.Z ? x : this.tz.value
            );
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }
    }

    protected void internalSetS(double x, Axis axis)
    {
        try
        {
            if (this.uniformScale && axis == Axis.X)
            {
                this.setS(axis, x, x, x);
                this.sy.setValue(x);
                this.sz.setValue(x);

                return;
            }

            this.setS(axis,
                axis == Axis.X ? x : this.sx.value,
                axis == Axis.Y ? x : this.sy.value,
                axis == Axis.Z ? x : this.sz.value
            );
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }
    }

    protected void internalSetR(double x, Axis axis)
    {
        try
        {
            this.setR(axis,
                axis == Axis.X ? x : this.rx.value,
                axis == Axis.Y ? x : this.ry.value,
                axis == Axis.Z ? x : this.rz.value
            );
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }
    }

    /** Fill the trackpad rows from the live transform after the gizmo controller edits it. */
    @Override
    protected void refreshDisplay()
    {
        Transform transform = this.getTransform();

        if (transform == null)
        {
            this.fillT(0, 0, 0);
            this.fillS(1, 1, 1);
            this.fillR(0, 0, 0);

            return;
        }

        float minScale = Math.min(transform.scale.x, Math.min(transform.scale.y, transform.scale.z));
        float maxScale = Math.max(transform.scale.x, Math.max(transform.scale.y, transform.scale.z));

        if (BBSSettings.uniformScale.get())
        {
            if (
                (minScale == maxScale && !this.isUniformScale()) ||
                (minScale != maxScale && this.isUniformScale())
            ) {
                this.toggleUniformScale();
            }
        }

        this.fillT(transform.translate.x, transform.translate.y, transform.translate.z);
        this.fillS(transform.scale.x, transform.scale.y, transform.scale.z);
        this.fillR(MathUtils.toDeg(transform.rotate.x), MathUtils.toDeg(transform.rotate.y), MathUtils.toDeg(transform.rotate.z));
    }

    /** The cursor-delta fallback reads its per-mode sensitivity off the matching trackpad. */
    @Override
    protected double valueModifier(int mode)
    {
        UITrackpad reference = mode == 0 ? this.tx : (mode == 1 ? this.sx : this.rx);

        return reference.getValueModifier();
    }

    private void copyTransformations()
    {
        ListType list = new ListType();

        list.addDouble(this.tx.value);
        list.addDouble(this.ty.value);
        list.addDouble(this.tz.value);
        list.addDouble(this.sx.value);
        list.addDouble(this.sy.value);
        list.addDouble(this.sz.value);
        list.addDouble(this.rx.value);
        list.addDouble(this.ry.value);
        list.addDouble(this.rz.value);

        Window.setClipboard(list);
    }

    public void pasteAll(ListType list)
    {
        this.pasteTranslation(this.getVector(list, 0));
        this.pasteScale(this.getVector(list, 3));
        this.pasteRotation(this.getVector(list, 6));
    }

    public void pasteTranslation(Vector3d translation)
    {
        this.fillSetT(translation.x, translation.y, translation.z);
    }

    public void pasteScale(Vector3d scale)
    {
        this.fillSetS(scale.x, scale.y, scale.z);
    }

    public void pasteRotation(Vector3d rotation)
    {
        this.fillSetR(rotation.x, rotation.y, rotation.z);
    }

    private Vector3d getVector(ListType list, int offset)
    {
        Vector3d result = new Vector3d();

        if (list.get(offset).isNumeric() && list.get(offset + 1).isNumeric() && list.get(offset + 2).isNumeric())
        {
            result.x = list.get(offset).asNumeric().doubleValue();
            result.y = list.get(offset + 1).asNumeric().doubleValue();
            result.z = list.get(offset + 2).asNumeric().doubleValue();
        }

        if (offset == 0)
        {
            result.x *= Window.isShiftPressed() ? -1 : 1;
        }

        if (offset >= 6)
        {
            result.y *= Window.isShiftPressed() ? -1 : 1;
            result.z *= Window.isShiftPressed() ? -1 : 1;
        }

        return result;
    }

    /**
     * Give this editor a way to read its element's world matrices, which enables the world-space
     * copy/paste actions in the context menu. Hosts without a hierarchy/tick context leave it unset.
     */
    public UITransform worldTransform(IWorldTransformProvider provider)
    {
        this.worldProvider = provider;

        return this;
    }

    /** Capture the element's current full world matrix into the shared world clipboard. */
    private void copyWorldTransform()
    {
        if (this.worldProvider == null)
        {
            return;
        }

        Matrix4f world = new Matrix4f();

        if (this.worldProvider.getWorldMatrix(world))
        {
            WorldTransformClipboard.set(world);
        }
    }

    /**
     * Paste the captured world matrix onto this editor's transform. The numeric solve lives in
     * {@link WorldTransformSolver}; here we only wire the guards, the live world-matrix sampler,
     * and the editor's own apply path (undo, notify, multi-bone).
     */
    private void pasteWorldTransform()
    {
        Matrix4f cached = WorldTransformClipboard.get();
        Transform transform = this.getEditedTransform();

        if (cached == null || this.worldProvider == null || transform == null)
        {
            return;
        }

        if (!this.worldProvider.getWorldMatrix(new Matrix4f()))
        {
            return;
        }

        Supplier<Matrix4f> sampler = () ->
        {
            Matrix4f matrix = new Matrix4f();

            this.worldProvider.getWorldMatrix(matrix);

            return matrix;
        };

        Transform solved = WorldTransformSolver.solve(transform, sampler, cached);

        this.fillSetT(solved.translate.x, solved.translate.y, solved.translate.z);
        this.fillSetS(solved.scale.x, solved.scale.y, solved.scale.z);
        this.fillSetR(MathUtils.toDeg(solved.rotate.x), MathUtils.toDeg(solved.rotate.y), MathUtils.toDeg(solved.rotate.z));
    }

    protected void reset()
    {
        this.fillSetT(0, 0, 0);
        this.fillSetS(1, 1, 1);
        this.fillSetR(0, 0, 0);
    }

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        if (this.sx.area.isInside(context) || this.sy.area.isInside(context) || this.sz.area.isInside(context))
        {
            if (context.mouseButton == 1 && (this.sx.isDragging() || this.sy.isDragging() || this.sz.isDragging()))
            {
                this.uniformDrag = true;

                return true;
            }
        }

        return super.subMouseClicked(context);
    }

    @Override
    protected boolean subMouseReleased(UIContext context)
    {
        if (context.mouseButton == 1)
        {
            this.uniformDrag = false;
        }

        return super.subMouseReleased(context);
    }

    @Override
    protected boolean subKeyPressed(UIContext context)
    {
        if (this.sx.isDragging() || this.sy.isDragging() || this.sz.isDragging())
        {
            if (context.isHeld(GLFW.GLFW_KEY_SPACE))
            {
                return true;
            }
        }

        return super.subKeyPressed(context);
    }
}