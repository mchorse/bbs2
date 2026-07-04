package mchorse.bbs_mod.forms.forms;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.cubic.animation.ActionsConfig;
import mchorse.bbs_mod.cubic.ik.IKControl;
import mchorse.bbs_mod.cubic.ik.IKControls;
import mchorse.bbs_mod.cubic.physics.PhysicsControl;
import mchorse.bbs_mod.cubic.physics.PhysicsControls;
import mchorse.bbs_mod.cubic.physics.WindControl;
import mchorse.bbs_mod.forms.values.ValueActionsConfig;
import mchorse.bbs_mod.forms.values.ValueMaterialTextures;
import mchorse.bbs_mod.forms.values.ValueShapeKeys;
import mchorse.bbs_mod.forms.values.ValueTargetAnchors;
import mchorse.bbs_mod.obj.shapes.ShapeKeys;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.core.ValueColor;
import mchorse.bbs_mod.settings.values.core.ValueData;
import mchorse.bbs_mod.settings.values.core.ValueLink;
import mchorse.bbs_mod.settings.values.core.ValuePose;
import mchorse.bbs_mod.settings.values.core.ValuePoseTree;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import mchorse.bbs_mod.utils.pose.Pose;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ModelForm extends Form
{
    public final ValueLink texture = new ValueLink("texture", null);
    public final ValueMaterialTextures materialTextures = new ValueMaterialTextures("material_textures");
    public final ValueString model = new ValueString("model", "");
    public final ValuePoseTree pose = new ValuePoseTree("pose");
    public final ValuePose poseOverlay = new ValuePose("pose_overlay", new Pose());
    public final ValueActionsConfig actions = new ValueActionsConfig("actions", new ActionsConfig());
    public final ValueColor color = new ValueColor("color", Color.white());
    public final ValueShapeKeys shapeKeys = new ValueShapeKeys("shape_keys", new ShapeKeys());
    public final ValueBoolean boneTracks = new ValueBoolean("bone_tracks", true);
    public final ValueData ik = new ValueData("ik");
    public final ValueData physics = new ValueData("physics");
    public final ValueData constraints = new ValueData("constraints");

    /* Per-limb target bindings and whole-form control overrides. These only
     * have an effect while animated: their tracks layer over the ik/physics
     * configs at playback (see BaseFilmController's target override pass). */
    public final ValueTargetAnchors ikTargets = new ValueTargetAnchors("ik_targets");
    public final ValueTargetAnchors poleTargets = new ValueTargetAnchors("pole_targets");
    public final ValueTargetAnchors physicsTargets = new ValueTargetAnchors("physics_targets");
    public final BaseKeyframeFactoryValue<IKControls> ikControls = new BaseKeyframeFactoryValue<>("ik_controls", KeyframeFactories.IK, new IKControls());
    public final BaseKeyframeFactoryValue<PhysicsControls> physicsControls = new BaseKeyframeFactoryValue<>("physics_controls", KeyframeFactories.PHYSICS, new PhysicsControls());
    public final BaseKeyframeFactoryValue<WindControl> windControl = new BaseKeyframeFactoryValue<>("wind_control", KeyframeFactories.WIND, new WindControl());

    public final List<ValuePose> additionalOverlays = new ArrayList<>();

    public final transient Map<String, Vector3f> ikTargetOverrides = new HashMap<>();
    public final transient Map<String, Vector3f> poleTargetOverrides = new HashMap<>();
    public final transient Map<String, Float> ikTargetWeights = new HashMap<>();
    public final transient Map<String, Float> poleTargetWeights = new HashMap<>();
    public final transient Map<String, IKControl> ikControlOverrides = new HashMap<>();
    public final transient Map<String, Vector3f> physicsTargetOverrides = new HashMap<>();
    public final transient Map<String, Float> physicsTargetWeights = new HashMap<>();
    public final transient Map<String, PhysicsControl> physicsControlOverrides = new HashMap<>();
    /* The global wind override layered by the wind track at playback; null when the track has no keyframe. */
    public transient WindControl windControlOverride;

    /**
     * Runtime per-material texture overrides layered by animation states (keyed
     * by material name); the per-material film tracks instead drive the
     * {@link #materialTextures} leaves' runtime values directly. Read first by
     * the renderer's texture resolver.
     */
    public final transient Map<String, Link> materialTextureOverrides = new HashMap<>();

    public ModelForm()
    {
        super();

        this.add(this.texture);
        this.materialTextures.invisible();
        this.add(this.materialTextures);
        this.add(this.model);
        this.add(this.pose);
        this.add(this.poseOverlay);

        for (int i = 0; i < BBSSettings.recordingPoseTransformOverlays.get(); i++)
        {
            ValuePose valuePose = new ValuePose("pose_overlay" + i, new Pose());

            this.additionalOverlays.add(valuePose);
            this.add(valuePose);
        }

        this.add(this.actions);
        this.add(this.color);
        this.add(this.shapeKeys);
        this.boneTracks.invisible();
        this.add(this.boneTracks);

        this.ik.invisible();
        this.physics.invisible();
        this.constraints.invisible();
        this.add(this.ik);
        this.add(this.physics);
        this.add(this.constraints);

        this.ikTargets.invisible();
        this.poleTargets.invisible();
        this.physicsTargets.invisible();
        this.ikControls.invisible();
        this.physicsControls.invisible();
        this.windControl.invisible();
        this.add(this.ikTargets);
        this.add(this.poleTargets);
        this.add(this.physicsTargets);
        this.add(this.ikControls);
        this.add(this.physicsControls);
        this.add(this.windControl);
    }

    @Override
    public String getDefaultDisplayName()
    {
        return this.model.get();
    }
}
