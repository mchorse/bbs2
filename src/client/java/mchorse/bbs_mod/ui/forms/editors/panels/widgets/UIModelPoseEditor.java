package mchorse.bbs_mod.ui.forms.editors.panels.widgets;

import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.settings.values.IValueListener;
import mchorse.bbs_mod.settings.values.core.ValuePoseTransform;
import mchorse.bbs_mod.settings.values.core.ValuePoseTree;
import mchorse.bbs_mod.ui.film.ICursor;
import mchorse.bbs_mod.ui.film.utils.AutoKey;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.forms.editors.IFormFieldBinding;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIStringList;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.utils.pose.UIPoseEditor;
import mchorse.bbs_mod.utils.pose.Pose;
import mchorse.bbs_mod.utils.pose.PoseTransform;

import java.util.List;
import java.util.Map;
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
        UIFieldBinding.accent(this.transform, cursor, gatedProperty);
        /* Pressing insert-frame over the transform attaches the selected bone's keyframe
         * track (or inserts a keyframe at the playhead when it already has one) — the
         * keyboard equivalent of the right-click track menu, as on every other bound field */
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

    /** The selected (primary) bone's property, or null without a selection. */
    public ValuePoseTransform selectedProperty()
    {
        String bone = this.getGroup();

        return this.poseTree == null || bone == null || bone.isEmpty() ? null : this.poseTree.getOrCreateBone(bone);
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

        this.lighting.setValue(pose.lighting == 0F);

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
        ValuePoseTransform property = this.poseTree.getOrCreateBone(bone);
        IFormFieldBinding binding = this.binding.get();

        return binding == null ? property.getOriginalValue() : binding.displayTarget(property);
    }

    @Override
    protected MapType toPoseData()
    {
        return this.poseTree.buildStaticPose().toData();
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

        if (this.isAutoKeying())
        {
            this.keyWholePose(pose);
        }
        else
        {
            this.poseTree.copyStatic(pose);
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
        Pose pose = this.poseTree.buildStaticPose();

        pose.flip(this.flippedParts);

        if (this.isAutoKeying())
        {
            this.keyWholePose(pose);
        }
        else
        {
            this.poseTree.copyStatic(pose);
        }
    }

    /** Whether the film host is in auto-key mode (never for the standalone editor). */
    private boolean isAutoKeying()
    {
        IFormFieldBinding binding = this.binding.get();

        return binding != null && binding.getCursor() != null && binding.getCursor().isAutoKey();
    }

    /**
     * Auto-key a whole-pose operation (paste, flip, preset): instead of writing static
     * values, keyframe every affected limb at the playhead so the pose lands as a single
     * animation frame across the body. Bones the target pose doesn't mention but that are
     * currently posed get keyed back to identity, mirroring {@link ValuePoseTree#copyStatic}'s
     * reset. Runs inside the caller's pose-tree notify wrapping, so it stays one undo step.
     */
    private void keyWholePose(Pose pose)
    {
        ICursor cursor = this.binding.get().getCursor();
        float tick = cursor.getCursor();
        List<ValuePoseTransform> existing = this.poseTree.getBones();

        for (Map.Entry<String, PoseTransform> entry : pose.transforms.entrySet())
        {
            this.keyBone(this.poseTree.getOrCreateBone(entry.getKey()), tick, entry.getValue());
        }

        for (ValuePoseTransform bone : existing)
        {
            /* Reset a previously-posed bone the target omits back to identity — but only when
             * it actually carried a pose/animation, so we don't stamp dead identity tracks
             * onto bones that were already at rest */
            if (!pose.transforms.containsKey(bone.getId()) && (bone.isAnimated() || !bone.getOriginalValue().isDefault()))
            {
                this.keyBone(bone, tick, new PoseTransform());
            }
        }

        cursor.markTracksChanged();
    }

    private void keyBone(ValuePoseTransform bone, float tick, PoseTransform value)
    {
        if (!bone.hasTrack())
        {
            bone.createTrack();
        }

        AutoKey.ensureKeyframe(bone.getTrack(), tick).setValue(bone.getFactory().copy(value));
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
