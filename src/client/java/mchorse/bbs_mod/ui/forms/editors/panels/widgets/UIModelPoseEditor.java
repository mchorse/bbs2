package mchorse.bbs_mod.ui.forms.editors.panels.widgets;

import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.math.Operation;
import mchorse.bbs_mod.settings.values.IValueListener;
import mchorse.bbs_mod.settings.values.core.ValuePoseTransform;
import mchorse.bbs_mod.settings.values.core.ValuePoseTree;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.ICursor;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.forms.editors.IFormFieldBinding;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIStringList;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.pose.UIPoseEditor;
import mchorse.bbs_mod.ui.utils.presets.UIDataContextMenu;
import mchorse.bbs_mod.utils.pose.Pose;
import mchorse.bbs_mod.utils.pose.PoseTransform;
import mchorse.bbs_mod.utils.pose.Transform;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The model form's pose editor, backed by the form's pose value tree. Without a
 * field binding (the standalone editor) bone edits write straight into the
 * per-bone properties' static values; with one (the film editor) edits land on
 * the selected bone's keyframe at the playhead when it is animated, the fields
 * follow the playhead, and the transform's right-click menu manages the selected
 * bone's track. Whole-pose operations (paste, flip) go through the tree's
 * aggregate helpers either way.
 */
public class UIModelPoseEditor extends UIPoseEditor
{
    private ValuePoseTree poseTree;
    private final Supplier<IFormFieldBinding> binding;

    public UIModelPoseEditor(Supplier<IFormFieldBinding> binding)
    {
        this.binding = binding;

        this.groups.list.h(UIStringList.DEFAULT_HEIGHT * 8);

        /* Binding host decorations (idle without one): the transform carries the
         * selected bone's track menu + accent + insert-frame key, gesture starts
         * re-target onto the bone's keyframe at the playhead, and the fields follow
         * the playhead */
        ICursor cursor = IFormFieldBinding.cursorOf(binding);
        Supplier<ValuePoseTransform> gatedProperty = () -> binding.get() == null ? null : this.selectedProperty();

        this.transform.editStart(this::retargetSelection);
        this.transform.context((menu) ->
        {
            IFormFieldBinding resolved = binding.get();
            ValuePoseTransform property = this.selectedProperty();

            if (resolved != null && property != null)
            {
                resolved.menu(menu, property);
            }
        });
        IFormFieldBinding.accent(this.transform, this.binding, gatedProperty);
        UIFieldBinding.insertTrackKey(this.transform, cursor, gatedProperty, (p) ->
        {
            IFormFieldBinding resolved = binding.get();

            if (resolved != null)
            {
                resolved.addTrack(p);
            }
        });
        this.transform.add(new UIRenderable((context) -> this.refreshFromBinding()));
    }

    public void setPoseTree(ValuePoseTree poseTree)
    {
        this.poseTree = poseTree;
    }

    @Override
    protected UIPropTransform createTransformEditor()
    {
        return super.createTransformEditor().callbacks(() -> this.poseTree);
    }

    /**
     * The selected (primary) bone's property, or null without a selection. Resolved
     * quietly: merely selecting a bone &mdash; or reading it every frame to drive the
     * accent, menus and playhead follow &mdash; must not create a <em>notifying</em>
     * leaf, or just opening the editor (e.g. switching to replay mode) would dirty the
     * film and log a spurious pose undo step. See {@link ValuePoseTree#getOrCreateQuiet}.
     */
    public ValuePoseTransform selectedProperty()
    {
        String bone = this.getGroup();

        return this.getBoneProperty(bone);
    }

    public ValuePoseTransform getBoneProperty(String bone)
    {
        return this.poseTree == null || bone == null || bone.isEmpty() ? null : this.poseTree.getOrCreateQuiet(bone);
    }

    /**
     * Point the transform editor at the keyframe value the starting gesture must
     * write into, so its start cache and gizmo axis sampling see the right object.
     */
    private void retargetSelection()
    {
        IFormFieldBinding binding = this.binding.get();
        ValuePoseTransform property = this.selectedProperty();

        /* Retarget the gesture onto the keyframe object when the bone is animated OR
         * auto-key will make this edit create one, so the gizmo's start cache and axis
         * sampling see the keyframe value rather than a soon-to-be-orphaned static copy.
         * "Animated" is asked through the binding: the film reads the bone's own track,
         * the state editor its state channel (always animatable). */
        if (binding == null || property == null || (!binding.isAnimated(property) && !this.isAutoKeying()))
        {
            return;
        }

        PoseTransform target = binding.editTarget(property);

        if (this.transform.getTransform() != target)
        {
            this.transform.setTransform(target);
        }
    }

    /**
     * Follow the playhead: re-read every field of the selected bone from the
     * binding's display target (fields being interacted with are skipped).
     */
    private void refreshFromBinding()
    {
        IFormFieldBinding binding = this.binding.get();
        ValuePoseTransform property = this.selectedProperty();

        if (binding == null || property == null)
        {
            return;
        }

        PoseTransform pose = binding.displayTarget(property);

        if (!this.fix.isDragging() && !this.fix.textbox.isFocused())
        {
            this.fix.setValue(pose.fix);
        }

        if (!this.color.picker.hasParent())
        {
            this.color.setColor(pose.color.getARGBColor());
        }

        this.lightingEnabled = Operation.equals(pose.lighting, 0F);

        if (!this.transform.isEditing() && !this.transform.isInteracting())
        {
            this.transform.setTransform(pose);
        }
    }

    @Override
    protected PoseTransform getTransform(String bone)
    {
        ValuePoseTransform property = this.poseTree.getOrCreateBone(bone);
        IFormFieldBinding binding = this.binding.get();

        return binding == null ? property.getOriginalValue() : binding.editTarget(property);
    }

    @Override
    protected PoseTransform getDisplayTransform(String bone)
    {
        /* Display-only read: resolve the bone quietly so selecting it or following the
         * playhead never creates a notifying leaf (which would dirty the film and record
         * a spurious pose undo step). Edits still go through getTransform's notifying path. */
        ValuePoseTransform property = this.poseTree.getOrCreateQuiet(bone);
        IFormFieldBinding binding = this.binding.get();

        return binding == null ? property.getOriginalValue() : binding.displayTarget(property);
    }

    /**
     * Widen a bone edit to the multi-edit selection: after the playhead target, the
     * same mutation (with the same mirror/invert wrapping) lands on every other
     * selected keyframe of the bone's track. No-op when multi-edit mode is off.
     */
    @Override
    protected void applyToBone(String bone, BoneEdit edit, Consumer<Transform> consumer)
    {
        PoseTransform target = this.getTransform(bone);

        this.applyToBone(edit, target, consumer);

        IFormFieldBinding binding = this.binding.get();

        if (binding != null && this.poseTree != null)
        {
            binding.fanEditTarget(this.poseTree.getOrCreateQuiet(bone), target, (other) -> this.applyToBone(edit, other, consumer));
        }
    }

    @Override
    protected MapType toPoseData()
    {
        return this.buildDisplayPose().toData();
    }

    @Override
    protected void pastePose(MapType data)
    {
        this.poseTree.preNotify(IValueListener.FLAG_UNMERGEABLE);
        super.pastePose(data);
        this.poseTree.postNotify(IValueListener.FLAG_UNMERGEABLE);
    }

    @Override
    protected void applyPoseData(MapType data)
    {
        Pose pose = new Pose();

        pose.fromData(data);
        this.applyPose(pose);
    }

    @Override
    protected void fillGroupsMenu(UIDataContextMenu menu)
    {
        super.fillGroupsMenu(menu);

        if (this.binding.get() == null)
        {
            return;
        }

        UIIcon keyBones = new UIIcon(Icons.CURVES, (b) -> this.keyBones(this.groups.list.getList()));

        keyBones.tooltip(UIKeys.POSE_CONTEXT_KEY_BONES);
        menu.row.addBefore(menu.save, keyBones);
    }

    public void keyBones(Collection<String> bones)
    {
        IFormFieldBinding binding = this.binding.get();

        if (binding == null)
        {
            return;
        }

        for (String bone : bones)
        {
            ValuePoseTransform property = this.getBoneProperty(bone);

            if (property != null)
            {
                binding.addTrack(property);
            }
        }
    }

    @Override
    protected void flipPose()
    {
        this.poseTree.preNotify(IValueListener.FLAG_UNMERGEABLE);
        super.flipPose();
        this.poseTree.postNotify(IValueListener.FLAG_UNMERGEABLE);
    }

    @Override
    protected void performFlip()
    {
        Pose pose = this.buildDisplayPose();

        pose.flip(this.flippedParts);
        this.applyPose(pose);
    }

    /** Whether the film host is in auto-key mode (never for the standalone editor). */
    private boolean isAutoKeying()
    {
        IFormFieldBinding binding = this.binding.get();

        return binding != null && binding.getCursor() != null && binding.getCursor().isAutoKey();
    }

    /** The pose currently visible in the editor: each bone's value at the playhead. */
    private Pose buildDisplayPose()
    {
        Pose pose = new Pose();

        for (ValuePoseTransform bone : this.poseTree.getBones())
        {
            PoseTransform transform = this.getDisplayTransform(bone.getId());

            if (transform != null && !transform.isDefault())
            {
                pose.transforms.put(bone.getId(), (PoseTransform) transform.copy());
            }
        }

        return pose;
    }

    /**
     * Apply a whole aggregate pose (paste, flip, preset) to the tree, routing each bone exactly the
     * way single-field edits do (see {@link #getTransform}): a keyframe at the playhead when the bone
     * is animated or auto-key is on, otherwise its static value. Bones the target pose omits are reset
     * to identity through the same routing &mdash; but only when they actually carried a pose/animation,
     * so resting bones aren't stamped with dead identity. Runs inside the caller's pose-tree notify
     * wrapping, so it stays one undo step.
     */
    private void applyPose(Pose pose)
    {
        IFormFieldBinding binding = this.binding.get();
        boolean autoKey = this.isAutoKeying();
        ICursor cursor = binding == null ? null : binding.getCursor();
        boolean keyed = false;

        List<ValuePoseTransform> existing = this.poseTree.getBones();

        for (Map.Entry<String, PoseTransform> entry : pose.transforms.entrySet())
        {
            keyed |= this.applyBone(this.poseTree.getOrCreateBone(entry.getKey()), binding, autoKey, entry.getValue());
        }

        for (ValuePoseTransform bone : existing)
        {
            if (!pose.transforms.containsKey(bone.getId()) && ((binding != null && binding.isAnimated(bone)) || !bone.getOriginalValue().isDefault()))
            {
                keyed |= this.applyBone(bone, binding, autoKey, new PoseTransform());
            }
        }

        if (keyed && cursor != null)
        {
            cursor.markTracksChanged();
        }
    }

    /**
     * Write one bone's value where its edits belong (mirrors {@link #getTransform}): a keyframe at the
     * playhead when the bone is animated or auto-key is on, otherwise the static value. Returns whether
     * it wrote a keyframe, so the caller can flag the tracks changed.
     */
    private boolean applyBone(ValuePoseTransform bone, IFormFieldBinding binding, boolean autoKey, PoseTransform value)
    {
        if (binding != null && (autoKey || binding.isAnimated(bone)))
        {
            /* Route through the binding so the keyframe lands in the film's replay
             * cluster (or the state channel), not an embedded track on the bone */
            binding.set(bone, value);

            return true;
        }

        bone.getOriginalValue().copy(value);

        return false;
    }

    @Override
    protected void setFix(PoseTransform transform, float value)
    {
        this.poseTree.preNotify(IValueListener.FLAG_UNMERGEABLE);
        super.setFix(transform, value);
        this.poseTree.postNotify(IValueListener.FLAG_UNMERGEABLE);
    }

    @Override
    protected void setColor(PoseTransform transform, int value)
    {
        this.poseTree.preNotify();
        super.setColor(transform, value);
        this.poseTree.postNotify();
    }

    @Override
    protected void setLighting(PoseTransform transform, boolean value)
    {
        this.poseTree.preNotify(IValueListener.FLAG_UNMERGEABLE);
        super.setLighting(transform, value);
        this.poseTree.postNotify(IValueListener.FLAG_UNMERGEABLE);
    }
}
