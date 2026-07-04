package mchorse.bbs_mod.ui.forms.editors.panels.widgets;

import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.settings.values.IValueListener;
import mchorse.bbs_mod.settings.values.core.ValuePoseTree;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIStringList;
import mchorse.bbs_mod.ui.utils.pose.UIPoseEditor;
import mchorse.bbs_mod.utils.pose.Pose;
import mchorse.bbs_mod.utils.pose.PoseTransform;

/**
 * The model form's static pose editor, backed by the form's pose value tree:
 * bone edits write straight into the per-bone properties' static values, while
 * whole-pose operations (paste, flip) go through the tree's aggregate helpers.
 */
public class UIModelPoseEditor extends UIPoseEditor
{
    private ValuePoseTree poseTree;

    public UIModelPoseEditor()
    {
        this.groups.list.h(UIStringList.DEFAULT_HEIGHT * 17);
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

    @Override
    protected PoseTransform getTransform(String bone)
    {
        return this.poseTree.getOrCreateBone(bone).getOriginalValue();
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
        this.poseTree.copyStatic(pose);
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
        this.poseTree.copyStatic(pose);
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
