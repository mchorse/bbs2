package mchorse.bbs_mod.ui.model_editor.config;

import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.UIGizmoTransformEditor;
import mchorse.bbs_mod.ui.utils.pose.UIPoseEditor;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.pose.PoseTransform;
import mchorse.bbs_mod.utils.pose.Transform;

import java.util.List;

/**
 * The sneaking pose editor: a plain pose editor whose edits mark the
 * document dirty (the pose object itself is shared with the config value,
 * so no copying is involved).
 */
class UISneakingPoseEditor extends UIPoseEditor
{
    private final UIModelConfigEditor uiModelConfigEditor;
    /* The bone is posed in 3D through the viewport gizmo; this bare controller
     * drives it (no trackpad of its own — those rows are the pose editor's own).
     * It edits a proxy in the APPLIED frame (bind pose + pose offset), the same
     * frame buildGizmoDrag samples, so the gizmo sits on the posed bone and its
     * drag math stays consistent; gizmoChanged strips the bind pose back out. */
    private final UIGizmoTransformEditor gizmo;
    private final Transform gizmoProxy = new Transform();

    public UISneakingPoseEditor(UIModelConfigEditor uiModelConfigEditor)
    {
        this.uiModelConfigEditor = uiModelConfigEditor;
        this.gizmo = new UIGizmoTransformEditor();
        this.gizmo.enableHotkeys(() -> this.getGizmoGroup() != null);
        this.gizmo.callbacks(() -> {}, this::gizmoChanged);
        this.gizmo.hotkeyDrag(() -> uiModelConfigEditor.panel.renderer.buildGizmoDrag());
        /* refresh the proxy at the start of every gesture, so it picks up any
         * trackpad edits made since the bone was selected */
        this.gizmo.editStart(this::refreshGizmoProxy);

        /* Added after the pose editor's own fields (incl. its trackpad transform),
         * so it wins G/S/R over them in the reverse-add key dispatch — posing goes
         * through the viewport gizmo, the trackpads stay for numeric input. */
        this.add(this.gizmo);
    }

    /**
     * The gizmo controller the viewport drives (see {@link UIModelConfigEditor#getPoseGizmo()}).
     */
    public UIGizmoTransformEditor getGizmo()
    {
        return this.gizmo;
    }

    /**
     * The selected (primary) pose bone's group, or null when nothing is picked or the model isn't a {@link Model}.
     */
    public ModelGroup getGizmoGroup()
    {
        String bone = this.getGroup();

        if (bone == null || uiModelConfigEditor.getData() == null)
        {
            return null;
        }

        return uiModelConfigEditor.getData().getModelInstance().getModel() instanceof Model model ? model.getGroup(bone) : null;
    }

    @Override
    protected void pickBones(List<String> bones)
    {
        super.pickBones(bones);

        /* re-target the gizmo at the newly selected bone */
        this.refreshGizmoProxy();
    }

    /**
     * Load the selected bone's pose into the gizmo proxy in the APPLIED frame
     * (bind pose + pose offset). {@code applyPose} adds the pose translate
     * through the render's X-negating {@code translateGroup} (so, like an
     * animation channel, the gizmo runs in channel space), but adds the pose
     * rotation straight on top of the bind rotation with no sign flip — so the
     * rotation proxy is un-negated (unlike animation mode).
     */
    private void refreshGizmoProxy()
    {
        ModelGroup group = this.getGizmoGroup();

        if (group == null || this.getPose() == null)
        {
            this.gizmo.setTransform(null);

            return;
        }

        PoseTransform pose = this.getTransform(this.getGroup());
        Transform initial = group.initial;

        this.gizmoProxy.translate.set(
            initial.translate.x + pose.translate.x,
            initial.translate.y + pose.translate.y,
            initial.translate.z + pose.translate.z
        );
        this.gizmoProxy.scale.set(
            initial.scale.x + pose.scale.x - 1F,
            initial.scale.y + pose.scale.y - 1F,
            initial.scale.z + pose.scale.z - 1F
        );
        this.gizmoProxy.rotate.set(
            MathUtils.toRad(initial.rotate.x) + pose.rotate.x,
            MathUtils.toRad(initial.rotate.y) + pose.rotate.y,
            MathUtils.toRad(initial.rotate.z) + pose.rotate.z
        );

        this.gizmo.setTransform(this.gizmoProxy);
    }

    /**
     * A gizmo edit came in: strip the bind pose back out of the proxy to
     * recover the pose offset, write it into the selected bone's transform,
     * mark the document dirty and refresh the trackpad rows to match.
     */
    private void gizmoChanged()
    {
        ModelGroup group = this.getGizmoGroup();

        if (group == null || this.getPose() == null)
        {
            return;
        }

        PoseTransform pose = this.getTransform(this.getGroup());
        Transform initial = group.initial;

        pose.translate.set(
            this.gizmoProxy.translate.x - initial.translate.x,
            this.gizmoProxy.translate.y - initial.translate.y,
            this.gizmoProxy.translate.z - initial.translate.z
        );
        pose.scale.set(
            this.gizmoProxy.scale.x - initial.scale.x + 1F,
            this.gizmoProxy.scale.y - initial.scale.y + 1F,
            this.gizmoProxy.scale.z - initial.scale.z + 1F
        );
        pose.rotate.set(
            this.gizmoProxy.rotate.x - MathUtils.toRad(initial.rotate.x),
            this.gizmoProxy.rotate.y - MathUtils.toRad(initial.rotate.y),
            this.gizmoProxy.rotate.z - MathUtils.toRad(initial.rotate.z)
        );

        uiModelConfigEditor.panel.configChanged();

        /* keep the trackpad rows in step with the gizmo */
        this.transform.setTransform(pose);
    }

    @Override
    protected UIPropTransform createTransformEditor()
    {
        /* UIPoseEditor's constructor calls this before this class's constructor
         * has assigned uiModelConfigEditor, so the callback must be a lambda that
         * reads the field when it fires — a method reference (uiModelConfigEditor
         * .panel::configChanged) would dereference the still-null field here. */
        return super.createTransformEditor().callbacks(() -> {}, () -> uiModelConfigEditor.panel.configChanged());
    }

    @Override
    protected void setFix(PoseTransform transform, float value)
    {
        super.setFix(transform, value);
        uiModelConfigEditor.panel.configChanged();
    }

    @Override
    protected void setColor(PoseTransform transform, int value)
    {
        super.setColor(transform, value);
        uiModelConfigEditor.panel.configChanged();
    }

    @Override
    protected void setLighting(PoseTransform poseTransform, boolean value)
    {
        super.setLighting(poseTransform, value);
        uiModelConfigEditor.panel.configChanged();
    }

    @Override
    protected void applyPoseData(MapType data)
    {
        super.applyPoseData(data);
        uiModelConfigEditor.panel.configChanged();
    }

    @Override
    protected void performFlip()
    {
        super.performFlip();
        uiModelConfigEditor.panel.configChanged();
    }
}
