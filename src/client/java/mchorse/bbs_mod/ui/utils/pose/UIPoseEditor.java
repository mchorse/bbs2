package mchorse.bbs_mod.ui.utils.pose;

import mchorse.bbs_mod.cubic.IBoneHierarchy;
import mchorse.bbs_mod.cubic.model.config.ValueBoneConfigs;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.input.UIDeltaPropTransform;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIStringList;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.presets.UIDataContextMenu;
import mchorse.bbs_mod.ui.utils.resizers.AutomaticResizer;
import mchorse.bbs_mod.utils.Axis;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.pose.Pose;
import mchorse.bbs_mod.utils.pose.PoseManager;
import mchorse.bbs_mod.utils.pose.PoseTransform;
import mchorse.bbs_mod.utils.pose.Transform;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public class UIPoseEditor extends UIElement
{
    private static String lastLimb = "";

    /** The bone list never shrinks below this height when it gets stretched to fill the panel. */
    private static final int MIN_LIST_HEIGHT = UIStringList.DEFAULT_HEIGHT * 4;

    public UIBoneList groups;
    public UITrackpad fix;
    public UIColor color;
    public UIIcon lighting;
    public UIPropTransform transform;

    /** Samples bones in the host's viewport; without it, multi-bone edits stay in each bone's own space. */
    public IPoseBoneSampler boneSampler;

    private String group = "";
    private Pose pose;
    protected IBoneHierarchy model;
    protected Map<String, String> flippedParts;

    /** Mirror of the primary bone's lighting flag, so the lighting icon can render its
     *  enabled-state highlight (no toggle element holds the value now). */
    protected boolean lightingEnabled;

    public UIPoseEditor()
    {
        this.groups = new UIBoneList(this::pickBones);
        this.groups.onFiltered = this::afterFilter;
        this.groups.list.h(UIStringList.DEFAULT_HEIGHT * 8 - 8);
        this.groups.list.context(() ->
        {
            UIDataContextMenu menu = new UIDataContextMenu(PoseManager.INSTANCE, this.group, this::toPoseData, this::pastePose);

            this.fillGroupsMenu(menu);

            return menu;
        });
        this.fix = new UITrackpad((v) -> this.applyFixToSelection(v.floatValue()));
        this.fix.limit(0D, 1D).increment(0.1D).values(0.1, 0.05D, 0.2D);
        this.fix.tooltip(UIKeys.POSE_CONTEXT_FIX_TOOLTIP);
        this.fix.context((menu) ->
        {
            menu.action(Icons.DOWNLOAD, UIKeys.POSE_CONTEXT_APPLY, () ->
            {
                this.applyChildren((p) -> this.setFix(p, (float) this.fix.getValue()));
            });
        });
        this.color = new UIColor((c) -> this.applyColorToSelection(c));
        this.color.withAlpha();
        this.color.context((menu) ->
        {
            menu.action(Icons.DOWNLOAD, UIKeys.POSE_CONTEXT_APPLY, () ->
            {
                this.applyChildren((p) -> this.setColor(p, this.color.picker.color.getARGBColor()));
            });
        });
        this.lighting = new UIIcon(Icons.LIGHT, (b) -> this.applyLightingToSelection(!this.lightingEnabled));
        this.lighting.tooltip(UIKeys.FORMS_EDITORS_GENERAL_LIGHTING);
        this.lighting.highlight(() -> this.lightingEnabled ? Direction.BOTTOM : null);
        this.lighting.wh(20, UIConstants.CONTROL_HEIGHT);
        this.lighting.context((menu) ->
        {
            menu.action(Icons.DOWNLOAD, UIKeys.POSE_CONTEXT_APPLY, () ->
            {
                this.applyChildren((p) -> this.setLighting(p, this.lightingEnabled));
            });
        });
        this.transform = this.createTransformEditor();

        this.keys().register(Keys.TRANSFORMATIONS_TOGGLE_FIX, this::toggleFix).category(UIKeys.TRANSFORMS_KEYS_CATEGORY);

        this.column().vertical().stretch();
        this.add(this.groups, UI.label(UIKeys.POSE_CONTEXT_FIX), this.fix, UI.row(this.lighting, this.color), this.transform);
    }

    @Override
    public void resize()
    {
        if (this.stretchesBoneList())
        {
            this.stretchBoneList();
        }

        super.resize();
    }

    /**
     * Whether the bone list grows to fill the viewport. Only the film editor's pose keyframe editor
     * opts in; the form pose editor keeps the list at its fixed height, so the collapsible sections
     * below it (transform, shape keys) lay out predictably instead of fighting the stretch.
     */
    protected boolean stretchesBoneList()
    {
        return false;
    }

    private void stretchBoneList()
    {
        UIScrollView viewport = this.getViewport();

        if (viewport == null || this.area.h <= 0 || this.groups.getParent() == null)
        {
            return;
        }

        int target = viewport.area.ey() - this.getViewportPadding(viewport);
        int height = this.groups.list.getFlex().getH() + (target - this.area.ey());

        this.groups.list.h(Math.max(height, MIN_LIST_HEIGHT));
    }

    private UIScrollView getViewport()
    {
        UIElement element = this.getParent();

        while (element != null)
        {
            if (element instanceof UIScrollView)
            {
                return (UIScrollView) element;
            }

            element = element.getParent();
        }

        return null;
    }

    /** The scroll content lays itself out with this much padding at the bottom; leaving exactly
     *  that gap below the list is what keeps the panel from overflowing into a stray scrollbar. */
    private int getViewportPadding(UIScrollView viewport)
    {
        if (viewport.getFlex().post instanceof AutomaticResizer resizer)
        {
            return resizer.padding;
        }

        return UIConstants.SCROLL_PADDING;
    }

    private void applyChildren(Consumer<PoseTransform> consumer)
    {
        if (this.model == null)
        {
            return;
        }

        for (String bone : this.groups.list.getCurrent())
        {
            Collection<String> keys = this.model.getAllChildrenKeys(bone);

            for (String key : keys)
            {
                consumer.accept(this.getTransform(key));
            }
        }
    }

    /**
     * The bone transform edits are written into. The plain pose editor works on
     * a {@link Pose} aggregate; tree-backed subclasses resolve the bone's own
     * property value instead.
     */
    protected PoseTransform getTransform(String bone)
    {
        return this.pose.get(bone);
    }

    /**
     * The bone transform a selection displays. Plain editors show the same
     * object edits write into; binding-backed subclasses resolve the value at
     * the playhead instead (without creating keyframes).
     */
    protected PoseTransform getDisplayTransform(String bone)
    {
        return this.getTransform(bone);
    }

    /** Serialized aggregate pose for the preset manager's save action. */
    protected MapType toPoseData()
    {
        return this.pose.toData();
    }

    public Pose getPose()
    {
        return this.pose;
    }

    /**
     * First selected bone name (for keyframe paths and legacy callers).
     */
    public String getGroup()
    {
        return this.groups.list.getCurrentFirst();
    }

    protected void pastePose(MapType data)
    {
        this.restoreSelectionAfter(() -> this.applyPoseData(data));
    }

    protected void fillGroupsMenu(UIDataContextMenu menu)
    {
        UIIcon flip = new UIIcon(Icons.CONVERT, (b) -> this.flipPose());

        flip.tooltip(UIKeys.POSE_CONTEXT_FLIP_POSE);
        menu.row.addBefore(menu.save, flip);
    }

    protected void flipPose()
    {
        this.restoreSelectionAfter(this::performFlip);
    }

    /** Write a serialized aggregate pose into the edited pose (paste). */
    protected void applyPoseData(MapType data)
    {
        this.pose.fromData(data);
        BaseValue.bumpRevision();
    }

    /** Mirror the edited pose across the model's symmetry. */
    protected void performFlip()
    {
        this.pose.flip(this.flippedParts);
    }

    private void restoreSelectionAfter(Runnable action)
    {
        List<String> current = new ArrayList<>(this.groups.list.getCurrent());

        action.run();
        this.groups.list.setCurrent(current);
        this.pickBones(this.groups.list.getCurrent());
    }

    public void setPose(Pose pose, String group)
    {
        this.pose = pose;
        this.group = group;
    }

    public void fillGroups(IBoneHierarchy model, Map<String, String> flippedParts, boolean reset)
    {
        this.fillGroups(model, flippedParts, reset, null);
    }

    public void fillGroups(IBoneHierarchy model, Map<String, String> flippedParts, boolean reset, ValueBoneConfigs bones)
    {
        this.model = model;
        this.flippedParts = flippedParts;

        /* Bones come in hierarchy order; the indented labels make that order read as the tree. */
        this.groups.list.displayNames(model == null ? null : model::getGroupDisplayName);

        if (model == null)
        {
            this.fillInGroups(Collections.emptyList(), reset, false);
            return;
        }

        List<String> groups = new ArrayList<>(model.getSortedGroupKeysInHierarchyOrder());

        groups.removeIf((bone) -> PoseBones.isHidden(bones, bone));
        this.fillInGroups(groups, reset, false);
    }

    private void fillInGroups(Collection<String> groups, boolean reset, boolean sort)
    {
        this.groups.setSource(groups, sort);
        this.groups.filter(reset);
    }

    /**
     * Runs after each filter pass (see {@link UIBoneList#filter}): toggle the dependent editors by
     * whether any bones exist, then re-select a bone &mdash; the first on a reset, otherwise the
     * last edited one if it survived the filter.
     */
    private void afterFilter(boolean reset)
    {
        boolean hasBones = this.groups.hasBones();

        this.fix.setVisible(hasBones);
        this.color.setVisible(hasBones);
        this.transform.setVisible(hasBones);

        List<String> list = this.groups.list.getList();
        int i = Math.max(reset ? 0 : list.indexOf(lastLimb), 0);

        this.groups.list.setCurrentScroll(CollectionUtils.getSafe(list, i));
        this.pickBones(this.groups.list.getCurrent());
    }

    public void selectBone(String bone)
    {
        this.selectBone(bone, false);
    }

    public void selectBone(String bone, boolean additive)
    {
        lastLimb = bone;

        if (additive)
        {
            this.groups.list.toggleIndex(this.groups.list.getList().indexOf(bone));
            this.groups.list.scrollIntoView(bone);
        }
        else
        {
            this.groups.list.setCurrentScroll(bone);
        }

        this.pickBones(this.groups.list.getCurrent());
    }

    /* Subclass overridable methods */

    protected UIPropTransform createTransformEditor()
    {
        return new UIPosePropTransform();
    }

    /**
     * Applies a multi-bone edit about the median point of the selection (see
     * {@link PoseMedianPivot}). Mirror and alternate invert edits, and hosts that
     * can't sample bones, fall back to a per-channel delta on every selected bone,
     * so each bone keeps its own pose. See {@link UIDeltaPropTransform}.
     */
    private class UIPosePropTransform extends UIDeltaPropTransform
    {
        /** Every selected bone at the edit start, see {@link #restoreEditStart()} */
        private final Map<String, Transform> editStart = new LinkedHashMap<>();

        UIPosePropTransform()
        {
            this.enableHotkeys();
        }

        @Override
        protected void captureEditStart()
        {
            super.captureEditStart();

            this.editStart.clear();

            for (String bone : UIPoseEditor.this.groups.list.getCurrent())
            {
                Transform start = new Transform();

                start.copy(UIPoseEditor.this.getTransform(bone));
                this.editStart.put(bone, start);
            }
        }

        /**
         * A median pivot edit can't be undone by writing the primary's start values: that runs
         * the numerical solve again, so the other bones only get close to where they were, and
         * every gizmo mode or axis switch would move them a little. Put every selected bone back
         * exactly instead. Mirror and invert edits also touch unselected counterparts, so they
         * keep the per-channel delta restore.
         */
        @Override
        protected void restoreEditStart()
        {
            if (this.editStart.size() < 2 || this.isMirrorEdit() || this.isAlternateInvert())
            {
                super.restoreEditStart();

                return;
            }

            this.preCallback();

            for (Map.Entry<String, Transform> entry : this.editStart.entrySet())
            {
                Transform start = entry.getValue();
                Transform current = UIPoseEditor.this.getTransform(entry.getKey());
                Vector3f translate = new Vector3f(start.translate).sub(current.translate);
                Vector3f rotate = new Vector3f(start.rotate).sub(current.rotate);
                Vector3f scale = new Vector3f(start.scale).sub(current.scale);

                UIPoseEditor.this.applyToBone(entry.getKey(), new BoneEdit(false, false), (t) ->
                {
                    t.translate.add(translate);
                    t.rotate.add(rotate);
                    t.scale.add(scale);
                });
            }

            this.postCallback();

            this.syncTargetTransform();
        }

        @Override
        public void setT(Axis axis, double x, double y, double z)
        {
            if (!this.applyAroundPivot(PoseMedianPivot.Operation.TRANSLATE, (t) -> t.translate.set((float) x, (float) y, (float) z)))
            {
                super.setT(axis, x, y, z);
            }
        }

        @Override
        public void setS(Axis axis, double x, double y, double z)
        {
            if (!this.applyAroundPivot(PoseMedianPivot.Operation.SCALE, (t) -> t.scale.set((float) x, (float) y, (float) z)))
            {
                super.setS(axis, x, y, z);
            }
        }

        @Override
        public void setR(Axis axis, double x, double y, double z)
        {
            if (!this.applyAroundPivot(PoseMedianPivot.Operation.ROTATE, (t) -> t.rotate.set(MathUtils.toRad((float) x), MathUtils.toRad((float) y), MathUtils.toRad((float) z))))
            {
                super.setR(axis, x, y, z);
            }
        }

        private boolean applyAroundPivot(PoseMedianPivot.Operation operation, Consumer<Transform> write)
        {
            if (this.isMirrorEdit() || this.isAlternateInvert() || this.getTargetTransform() == null)
            {
                return false;
            }

            PoseMedianPivot pivot = PoseMedianPivot.create(UIPoseEditor.this);

            if (pivot == null)
            {
                return false;
            }

            this.preCallback();
            pivot.apply(operation, write);
            this.postCallback();

            this.syncTargetTransform();

            return true;
        }

        @Override
        protected Transform getTargetTransform()
        {
            String bone = UIPoseEditor.this.getGroup();

            if (bone == null || bone.isEmpty())
            {
                return this.getTransform();
            }

            /* Measure the write against the bone's current edit target, not the
             * widget's cached transform. During playback auto-key creates a new
             * keyframe each tick; a delta taken from the start-tick keyframe is
             * applied again onto a seed that already includes it. */
            return UIPoseEditor.this.getTransform(bone);
        }

        @Override
        protected void applyToSelection(Consumer<Transform> consumer)
        {
            for (Map.Entry<String, BoneEdit> target : UIPoseEditor.this.resolveBoneEdits(this.isMirrorEdit(), this.isAlternateInvert()).entrySet())
            {
                UIPoseEditor.this.applyToBone(target.getKey(), target.getValue(), consumer);
            }
        }

        @Override
        protected void reset()
        {
            this.preCallback();
            this.applyToTarget((t) ->
            {
                t.translate.set(0F, 0F, 0F);
                t.scale.set(1F, 1F, 1F);
                t.rotate.set(0F, 0F, 0F);
            });
            this.postCallback();

            this.syncTargetTransform();
        }
    }

    protected void pickBones(List<String> bones)
    {
        if (bones == null || bones.isEmpty())
        {
            lastLimb = "";
            this.fix.setValue(0F);
            this.color.setColor(Colors.WHITE);
            this.lightingEnabled = false;
            this.transform.setTransform(null);

            return;
        }

        String primary = bones.get(0);

        lastLimb = primary;

        PoseTransform poseTransform = this.getDisplayTransform(primary);

        this.fix.setValue(poseTransform.fix);
        this.color.setColor(poseTransform.color.getARGBColor());
        this.lightingEnabled = poseTransform.lighting == 0F;
        this.transform.setTransform(poseTransform);
    }

    private void forEachSelectedPose(Consumer<? super PoseTransform> consumer)
    {
        for (String bone : this.groups.list.getCurrent())
        {
            consumer.accept(this.getTransform(bone));
        }
    }

    /** How a single bone should receive an edit: reflected onto its left/right
     *  counterpart ({@link #mirror}) and/or with its rotation flipped ({@link #invert}). */
    public static class BoneEdit
    {
        public final boolean mirror;
        public final boolean invert;

        public BoneEdit(boolean mirror, boolean invert)
        {
            this.mirror = mirror;
            this.invert = invert;
        }
    }

    /**
     * Bones an edit should touch and how. Selected bones are drivers; with
     * {@code invert} on, every second selected bone (2nd, 4th, ... in selection
     * order) has its rotation flipped. With {@code mirror} on, each driver's
     * left/right counterpart is added reflected across the model's symmetry
     * &mdash; even when unselected &mdash; so editing one bone mirrors onto its
     * pair live. A counterpart that is itself selected stays a driver (never
     * double-applied). Shared by the model panel and film pose editors.
     */
    public Map<String, BoneEdit> resolveBoneEdits(boolean mirror, boolean invert)
    {
        Map<String, BoneEdit> edits = new LinkedHashMap<>();
        List<String> selected = this.groups.list.getCurrent();

        for (int i = 0; i < selected.size(); i++)
        {
            edits.put(selected.get(i), new BoneEdit(false, invert && i % 2 == 1));
        }

        if (mirror)
        {
            for (String bone : new ArrayList<>(edits.keySet()))
            {
                String partner = this.mirrorPartner(bone);

                if (partner != null && !edits.containsKey(partner))
                {
                    edits.put(partner, new BoneEdit(true, false));
                }
            }
        }

        return edits;
    }

    /**
     * The opposite-side counterpart of a bone (the model's flip map first, then
     * the left/right name patterns), or null when it has none or the resolved
     * name isn't an actual bone.
     */
    private String mirrorPartner(String bone)
    {
        String partner = Pose.getFlipPartner(this.flippedParts, bone);

        return partner != null && this.groups.list.getList().contains(partner) ? partner : null;
    }

    /**
     * Applies the edit to one bone by id, onto its current edit target. Binding-backed
     * subclasses widen this to fan the same mutation onto the bone's selected
     * keyframes (multi-edit mode).
     */
    protected void applyToBone(String bone, BoneEdit edit, Consumer<Transform> consumer)
    {
        this.applyToBone(edit, this.getTransform(bone), consumer);
    }

    /**
     * Applies the edit to one bone: reflecting it across the model's symmetry when
     * {@code edit.mirror} (the same negation as {@link Pose#flip}), and/or flipping
     * its rotation when {@code edit.invert}. Both are involutions wrapped around the
     * write, so whatever the edit does to that channel is reflected/inverted.
     */
    public void applyToBone(BoneEdit edit, PoseTransform pt, Consumer<Transform> consumer)
    {
        if (edit.mirror)
        {
            mirrorTransform(pt);
        }

        if (edit.invert)
        {
            negateRotation(pt);
        }

        consumer.accept(pt);

        if (edit.invert)
        {
            negateRotation(pt);
        }

        if (edit.mirror)
        {
            mirrorTransform(pt);
        }
    }

    private static void mirrorTransform(Transform transform)
    {
        transform.translate.mul(-1F, 1F, 1F);
        transform.rotate.mul(1F, -1F, -1F);
    }

    private static void negateRotation(Transform transform)
    {
        transform.rotate.mul(-1F, -1F, -1F);
    }

    private void applyFixToSelection(float value)
    {
        this.forEachSelectedPose((pt) -> this.setFix(pt, value));
        this.fix.setValue(value);
    }

    private void applyColorToSelection(int argb)
    {
        this.forEachSelectedPose((pt) -> this.setColor(pt, argb));
        this.color.setColor(argb);
    }

    private void applyLightingToSelection(boolean value)
    {
        this.forEachSelectedPose((pt) -> this.setLighting(pt, value));
        this.lightingEnabled = value;
    }

    private void toggleFix()
    {
        if (this.groups.list.getCurrent().isEmpty())
        {
            return;
        }

        float next = this.fix.getValue() >= 0.5F ? 0F : 1F;

        this.applyFixToSelection(next);
    }

    protected void setFix(PoseTransform transform, float value)
    {
        transform.fix = value;
    }

    protected void setColor(PoseTransform transform, int value)
    {
        transform.color.set(value);
    }

    protected void setLighting(PoseTransform poseTransform, boolean value)
    {
        poseTransform.lighting = value ? 0F : 1F;
    }
}
