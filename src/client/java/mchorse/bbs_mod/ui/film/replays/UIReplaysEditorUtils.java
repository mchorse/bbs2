package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.cubic.IModel;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.ui.film.FilmEditorContext;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.utils.AutoKey;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.utils.Gizmo;
import mchorse.bbs_mod.ui.utils.GizmoDrag;
import mchorse.bbs_mod.ui.utils.pose.PoseBones;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.data.animation.Animation;
import mchorse.bbs_mod.cubic.data.animation.AnimationPart;
import mchorse.bbs_mod.cubic.ik.IKControl;
import mchorse.bbs_mod.cubic.ik.IKControls;
import mchorse.bbs_mod.cubic.ik.ModelIKConfig;
import mchorse.bbs_mod.cubic.ik.ModelIKIO;
import mchorse.bbs_mod.cubic.ik.ModelIKRuntime;
import mchorse.bbs_mod.cubic.physics.ModelPhysicsConfig;
import mchorse.bbs_mod.cubic.physics.ModelPhysicsIO;
import mchorse.bbs_mod.cubic.physics.PhysicsControl;
import mchorse.bbs_mod.cubic.physics.PhysicsControls;
import mchorse.bbs_mod.cubic.physics.WindControl;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayKeyframes;
import mchorse.bbs_mod.film.replays.ReplayLayer;
import mchorse.bbs_mod.film.replays.ReplayProperties;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.BodyPart;
import mchorse.bbs_mod.forms.states.StateProperties;
import mchorse.bbs_mod.forms.values.ValueAnchor;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.cubic.data.animation.MolangVector;
import mchorse.bbs_mod.ui.film.ICursor;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.forms.editors.panels.UIAnchorFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UIGeneralFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UIIKFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UIModelFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UIPhysicsFormPanel;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeEditor;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.graphs.IUIKeyframeGraph;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.core.ValuePoseTransform;
import mchorse.bbs_mod.settings.values.core.ValueTransform;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.base.BaseValueGroup;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.pose.Pose;
import mchorse.bbs_mod.utils.pose.PoseTransform;
import mchorse.bbs_mod.utils.pose.Transform;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class UIReplaysEditorUtils
{
    private static final int BONE_TRACK_HUE_COUNT = 12;

    /** The sheet id of a pose tree bone track: the bone leaf's property path. */
    public static String boneSheetId(String formPath, String bone)
    {
        String tail = "pose" + FormUtils.PATH_SEPARATOR + bone;

        return formPath.isEmpty() ? tail : formPath + FormUtils.PATH_SEPARATOR + tail;
    }

    public static void addBoneTrackSheets(ModelForm modelForm, ReplayKeyframes animation, List<UIKeyframeSheet> out, Map<String, Integer> depthBySheetId)
    {
        ModelInstance model = ModelFormRenderer.getModel(modelForm);

        if (model == null)
        {
            return;
        }

        IModel iModel = model.model;
        List<String> bones = iModel.getGroupKeysInHierarchyOrder();
        String path = FormUtils.getPath(modelForm);
        boolean bodyPart = !path.isEmpty();
        Map<String, Integer> parentToColor = new HashMap<>();
        int[] hueIndex = {0};

        for (String bone : bones)
        {
            if (PoseBones.isHidden(model.config.bones, bone))
            {
                continue;
            }

            String boneKey = boneSheetId(path, bone);

            /* The root pose groups bones by parent, cycling the palette (a bone keeps its hue no
             * matter which subset is animated). A body part's bones tend to share one parent, so
             * that grouping collapses them to a single color — there each bone instead gets its own
             * hue hashed from its key (Fibonacci-mixed so sibling names land far apart). */
            int color = bodyPart
                ? Colors.HSVtoRGB(Math.floorMod(boneKey.hashCode() * 0x9E3779B9, 360) / 360F, 0.7F, 0.7F).getRGBColor()
                : parentToColor.computeIfAbsent(iModel.getParentGroupKey(bone), (p) ->
                    Colors.HSVtoRGB((hueIndex[0]++ % BONE_TRACK_HUE_COUNT) / (float) BONE_TRACK_HUE_COUNT, 0.7F, 0.7F).getRGBColor());

            KeyframeChannel channel = animation.get(boneKey);

            if (channel == null)
            {
                continue;
            }

            /* The bone leaf carries the sheet's factory/value metadata; its own
             * track is gone (animation lives in the cluster channel above) */
            ValuePoseTransform property = modelForm.pose.getBone(bone);
            String title = path.isEmpty() ? bone : path + "/" + bone;

            out.add(new UIKeyframeSheet(boneKey, IKey.constant(title), color, false, channel, property, true).form(modelForm));

            if (depthBySheetId != null)
            {
                depthBySheetId.put(boneKey, getBoneDepth(iModel, bone));
            }
        }
    }

    /**
     * One unit of the pose keyframe flip: a bone track and, when the bone is
     * paired, its opposite-side partner track, with the union of the selected
     * ticks on both. See {@link UIReplaysEditor#flipPoseKeyframes()}.
     */
    public static class PoseFlipOp
    {
        public final String sheetId;
        /** The partner track's sheet id, or null when the bone flips in place. */
        public final String partnerSheetId;
        public final ModelForm modelForm;
        /** The partner bone's name, for attaching its track when it doesn't exist yet. */
        public final String partnerBone;
        public final Set<Float> ticks = new TreeSet<>();

        public PoseFlipOp(String sheetId, String partnerSheetId, ModelForm modelForm, String partnerBone)
        {
            this.sheetId = sheetId;
            this.partnerSheetId = partnerSheetId;
            this.modelForm = modelForm;
            this.partnerBone = partnerBone;
        }
    }

    /**
     * Gather the selected pose keyframes into flip operations: one per unpaired
     * bone track, and one per left/right pair — even when both sides have
     * selected keyframes, their ticks funnel into the same operation.
     */
    public static List<PoseFlipOp> collectPoseFlipOps(IUIKeyframeGraph graph)
    {
        Map<String, PoseFlipOp> ops = new LinkedHashMap<>();

        for (UIKeyframeSheet sheet : graph.getSheets())
        {
            if (!sheet.isBoneTrack || sheet.channel.getFactory() != KeyframeFactories.POSE_TRANSFORM || !sheet.selection.hasAny())
            {
                continue;
            }

            StateProperties.ParsedPath path = StateProperties.parseBoneKey(sheet.id);

            if (path == null || !(UIReplaysEditor.getSheetForm(sheet) instanceof ModelForm modelForm))
            {
                continue;
            }

            String partner = resolveFlipPartner(modelForm, path.name());
            String partnerSheetId = partner == null ? null : boneSheetId(path.formPath(), partner);

            /* Canonical key so a pair's two sides land in one operation */
            String key = partnerSheetId == null || sheet.id.compareTo(partnerSheetId) <= 0
                ? sheet.id + "|" + partnerSheetId
                : partnerSheetId + "|" + sheet.id;

            PoseFlipOp op = ops.computeIfAbsent(key, (k) -> new PoseFlipOp(sheet.id, partnerSheetId, modelForm, partner));

            for (Keyframe kf : sheet.selection.getSelected())
            {
                op.ticks.add(kf.getTick());
            }
        }

        return new ArrayList<>(ops.values());
    }

    /**
     * The opposite-side pose track partner of a bone in the given model form, or
     * null when it has none: a centre bone, no loaded model, or a counterpart
     * name that isn't an actual (or is a hidden) bone of the model.
     */
    public static String resolveFlipPartner(ModelForm modelForm, String bone)
    {
        ModelInstance model = ModelFormRenderer.getModel(modelForm);

        if (model == null)
        {
            return null;
        }

        String partner = Pose.getFlipPartner(model.getFlippedParts(), bone);

        if (partner == null
            || !model.model.getGroupKeysInHierarchyOrder().contains(partner)
            || PoseBones.isHidden(model.config.bones, partner))
        {
            return null;
        }

        return partner;
    }

    /**
     * Mirror one pose keyframe in place: the transform mirrors like {@link Pose#flip},
     * and the value offsets of the per-axis bezier handles follow the components
     * that changed sign (the time offsets stay).
     */
    public static void flipPoseKeyframe(Keyframe<?> keyframe)
    {
        if (keyframe.getValue() instanceof Transform transform)
        {
            transform.flip();
        }

        for (int axis : Transform.FLIPPED_COMPONENTS)
        {
            float ly = keyframe.getLy(axis);
            float ry = keyframe.getRy(axis);

            /* Zero offsets stay zero — don't materialize the per-axis handle lists for nothing */
            if (ly != 0F) keyframe.setLy(axis, -ly);
            if (ry != 0F) keyframe.setRy(axis, -ry);
        }
    }

    /** Whether any selected keyframe sits on a pose bone track. */
    public static boolean hasSelectedPoseKeyframes(IUIKeyframeGraph graph)
    {
        for (UIKeyframeSheet sheet : graph.getSheets())
        {
            if (sheet.isBoneTrack && sheet.channel.getFactory() == KeyframeFactories.POSE_TRANSFORM && sheet.selection.hasAny())
            {
                return true;
            }
        }

        return false;
    }

    /**
     * The animation state variant of the bone tracks: states keep path-keyed
     * channels (several states can animate one bone at once), so the sheets
     * bind to the state's own channels rather than embedded tracks. Only bones
     * that already have a channel get a row — like every other track, a bone is
     * added on demand (see {@link StateFormFieldBinding}), not shown up front.
     */
    public static void addBoneTrackSheets(ModelForm modelForm, StateProperties properties, List<UIKeyframeSheet> out)
    {
        ModelInstance model = ModelFormRenderer.getModel(modelForm);

        if (model == null)
        {
            return;
        }

        IModel iModel = model.model;
        List<String> bones = iModel.getGroupKeysInHierarchyOrder();
        Map<String, Integer> parentToColor = new HashMap<>();
        int[] hueIndex = {0};

        for (String bone : bones)
        {
            if (PoseBones.isHidden(model.config.bones, bone))
            {
                continue;
            }

            String parent = iModel.getParentGroupKey(bone);
            int color = parentToColor.computeIfAbsent(parent, (p) ->
                Colors.HSVtoRGB((hueIndex[0]++ % BONE_TRACK_HUE_COUNT) / (float) BONE_TRACK_HUE_COUNT, 0.7F, 0.7F).getRGBColor()
            );

            String path = FormUtils.getPath(modelForm);
            String boneKey = StateProperties.toBoneKey(path, bone);
            String title = path.isEmpty() ? bone : path + "/" + bone;
            KeyframeChannel channel = properties.getChannel(boneKey);

            if (channel == null)
            {
                continue;
            }

            ValueTransform transform = new ValueTransform(boneKey, new PoseTransform());

            out.add(new UIKeyframeSheet(boneKey, IKey.constant(title), color, false, channel, transform, true).form(modelForm));
        }
    }

    /**
     * Map a non-bone dope sheet track id to the form category tab that edits it (null = the
     * form's default tab). Shared by the film and the standalone form editors so clicking a
     * keyframe lands on the same category in both — per-bone pose tracks are handled by their
     * hosts (they select the bone in the pose editor) and don't come through here.
     */
    public static Class<?> panelClassForTrack(Form form, String id)
    {
        /* Whole-pose and per-material texture tracks are edited in the model tab */
        if (StateProperties.isWholePoseKey(id) || StateProperties.parseMaterialKey(id) != null)
        {
            return UIModelFormPanel.class;
        }

        if (form instanceof ModelForm model)
        {
            if (id.equals(FormUtils.getPropertyPath(model.ikControls)))
            {
                return UIIKFormPanel.class;
            }

            if (id.equals(FormUtils.getPropertyPath(model.physicsControls)) || id.equals(FormUtils.getPropertyPath(model.windControl)))
            {
                return UIPhysicsFormPanel.class;
            }
        }

        /* Anchor is a base-form property with its own film-only tab */
        if (id.equals(FormUtils.getPropertyPath(form.anchor)))
        {
            return UIAnchorFormPanel.class;
        }

        /* Base form properties (transform, visibility, lighting, ...) are edited in General */
        if (isGeneralFormProperty(form, id))
        {
            return UIGeneralFormPanel.class;
        }

        return null;
    }

    /** The animatable base-Form properties edited by the General tab, common to every form type. */
    public static boolean isGeneralFormProperty(Form form, String id)
    {
        return id.equals(FormUtils.getPropertyPath(form.transform))
            || id.equals(FormUtils.getPropertyPath(form.visible))
            || id.equals(FormUtils.getPropertyPath(form.lighting))
            || id.equals(FormUtils.getPropertyPath(form.shaderShadow))
            || id.equals(FormUtils.getPropertyPath(form.additiveColor))
            || id.equals(FormUtils.getPropertyPath(form.uiScale));
    }

    public static void addIKTargetSheets(ModelForm modelForm, ReplayKeyframes animation, List<UIKeyframeSheet> out)
    {
        ModelInstance model = ModelFormRenderer.getModel(modelForm);

        if (model == null)
        {
            return;
        }

        model.form = modelForm;
        List<String> controllers = ModelIKRuntime.getControllers(model);
        String path = FormUtils.getPath(modelForm);

        for (String controller : controllers)
        {
            if (controller == null || controller.isEmpty())
            {
                continue;
            }

            String title = path.isEmpty() ? "ik/" + controller : path + "/ik/" + controller;

            addTargetSheet(out, animation, modelForm, modelForm.ikTargets.getAnchor(controller), title, Colors.CYAN, null);
        }
    }

    /**
     * One IK-controls track per form (only if it has enabled chains): a single
     * keyframe sheet whose value holds the per-chain scalars (weight, softness,
     * pole, enabled), layered over the form's IK config at playback — mirrors the
     * single pose track. It is not a form property, so it carries its owning form
     * for the editor to list chains.
     */
    public static void addIKControlSheet(ModelForm modelForm, ReplayKeyframes animation, List<UIKeyframeSheet> out)
    {
        ModelInstance model = ModelFormRenderer.getModel(modelForm);

        if (model == null)
        {
            return;
        }

        model.form = modelForm;

        if (ModelIKRuntime.getControllers(model).isEmpty())
        {
            return;
        }

        String path = FormUtils.getPath(modelForm);
        String id = FormUtils.getPropertyPath(modelForm.ikControls);
        KeyframeChannel channel = animation.get(id);

        if (channel == null)
        {
            return;
        }

        String title = path.isEmpty() ? "ik" : path + "/ik";

        out.add(new UIKeyframeSheet(id, IKey.constant(title), Colors.YELLOW, false, channel, null)
            .icon(Icons.LIMB).form(modelForm).seed(() -> buildIKControls(modelForm)));
    }

    /** A fully populated IK-controls value seeded from the form's IK config (one entry per enabled chain), so a fresh keyframe matches what the editor shows instead of an empty container that drifts to defaults. */
    private static IKControls buildIKControls(ModelForm modelForm)
    {
        IKControls controls = new IKControls();

        if (modelForm.ik.get() instanceof MapType map)
        {
            ModelIKConfig config = ModelIKIO.fromData(map);

            if (config != null && config.chains() != null)
            {
                for (ModelIKConfig.Chain chain : config.chains())
                {
                    if (chain == null || !chain.enabled() || chain.tip() == null || chain.tip().isEmpty())
                    {
                        continue;
                    }

                    IKControl control = controls.get(chain.tip());

                    control.weight = chain.weight();
                    control.softness = chain.softness();
                    control.poleAngle = chain.poleAngle();
                    control.pole = chain.pole();
                    control.enabled = chain.enabled();
                }
            }
        }

        return controls;
    }

    public static void addPoleTargetSheets(ModelForm modelForm, ReplayKeyframes animation, List<UIKeyframeSheet> out)
    {
        ModelInstance model = ModelFormRenderer.getModel(modelForm);

        if (model == null)
        {
            return;
        }

        model.form = modelForm;
        List<String> controllers = ModelIKRuntime.getPoleControllers(model);
        String path = FormUtils.getPath(modelForm);

        for (String controller : controllers)
        {
            if (controller == null || controller.isEmpty())
            {
                continue;
            }

            String title = path.isEmpty() ? "pole/" + controller : path + "/pole/" + controller;

            addTargetSheet(out, animation, modelForm, modelForm.poleTargets.getAnchor(controller), title, Colors.ORANGE, null);
        }
    }

    /**
     * One physics-controls track per form (only if it has physics chains): a single
     * keyframe sheet whose value holds the per-chain scalars (weight, gravity,
     * damping, stiffness, enabled), keyed by root bone and layered over the form's
     * physics config at playback — mirrors {@link #addIKControlSheet}. It is not a
     * form property, so it carries its owning form for the editor to list chains.
     */
    public static void addPhysicsControlSheet(ModelForm modelForm, ReplayKeyframes animation, List<UIKeyframeSheet> out)
    {
        ModelPhysicsConfig physics = null;

        if (modelForm.physics.get() instanceof MapType map)
        {
            physics = ModelPhysicsIO.fromData(map);
        }

        if (physics == null || physics.bones() == null || physics.bones().isEmpty())
        {
            return;
        }

        String path = FormUtils.getPath(modelForm);
        String id = FormUtils.getPropertyPath(modelForm.physicsControls);
        KeyframeChannel channel = animation.get(id);

        if (channel == null)
        {
            return;
        }

        String title = path.isEmpty() ? "physics" : path + "/physics";

        out.add(new UIKeyframeSheet(id, IKey.constant(title), Colors.GREEN, false, channel, null)
            .icon(Icons.DROP).form(modelForm).seed(() -> buildPhysicsControls(modelForm)));
    }

    /** A fully populated physics-controls value seeded from the form's physics config (one entry per chain root), mirroring {@link #buildIKControls}. */
    private static PhysicsControls buildPhysicsControls(ModelForm modelForm)
    {
        PhysicsControls controls = new PhysicsControls();

        if (modelForm.physics.get() instanceof MapType map)
        {
            ModelPhysicsConfig config = ModelPhysicsIO.fromData(map);

            if (config != null && config.bones() != null)
            {
                for (Map.Entry<String, ModelPhysicsConfig.Bone> entry : config.bones().entrySet())
                {
                    ModelPhysicsConfig.Bone bone = entry.getValue();

                    if (bone == null)
                    {
                        continue;
                    }

                    PhysicsControl control = controls.get(entry.getKey());

                    control.weight = bone.weight();
                    control.gravity = bone.gravity();
                    control.damping = bone.damping();
                    control.stiffness = bone.stiffness();
                }
            }
        }

        return controls;
    }

    /**
     * One wind track per form that has physics chains: a single keyframe sheet whose value holds the
     * global wind scalars (strength, direction, turbulence), layered over the form's physics wind config
     * at playback. The wind is global, so — unlike the physics-controls track — it is not keyed by a chain.
     */
    public static void addWindControlSheet(ModelForm modelForm, ReplayKeyframes animation, List<UIKeyframeSheet> out)
    {
        ModelPhysicsConfig physics = null;

        if (modelForm.physics.get() instanceof MapType map)
        {
            physics = ModelPhysicsIO.fromData(map);
        }

        if (physics == null || physics.bones() == null || physics.bones().isEmpty())
        {
            return;
        }

        String path = FormUtils.getPath(modelForm);
        String id = FormUtils.getPropertyPath(modelForm.windControl);
        KeyframeChannel channel = animation.get(id);

        if (channel == null)
        {
            return;
        }

        String title = path.isEmpty() ? "wind" : path + "/wind";

        out.add(new UIKeyframeSheet(id, IKey.constant(title), Colors.CYAN, false, channel, null)
            .icon(Icons.ARROW_RIGHT).form(modelForm).seed(() -> buildWindControl(modelForm)));
    }

    /** A wind-control value seeded from the form's physics wind config, so a fresh keyframe matches the configured wind instead of drifting to defaults. */
    private static WindControl buildWindControl(ModelForm modelForm)
    {
        WindControl control = new WindControl();

        if (modelForm.physics.get() instanceof MapType map)
        {
            ModelPhysicsConfig config = ModelPhysicsIO.fromData(map);

            if (config != null)
            {
                ModelPhysicsConfig.Wind wind = config.wind();

                control.strength = wind.strength();
                control.x = wind.x();
                control.y = wind.y();
                control.z = wind.z();
                control.turbulence = wind.turbulence();
                control.turbulenceSpeed = wind.turbulenceSpeed();
                control.turbulenceScale = wind.turbulenceScale();
            }
        }

        return control;
    }

    public static void addPhysicsTargetSheets(ModelForm modelForm, ReplayKeyframes animation, List<UIKeyframeSheet> out)
    {
        ModelInstance model = ModelFormRenderer.getModel(modelForm);

        if (model == null)
        {
            return;
        }

        ModelPhysicsConfig physics = null;

        if (modelForm.physics.get() instanceof MapType map)
        {
            physics = ModelPhysicsIO.fromData(map);
        }

        if (physics == null || physics.bones() == null)
        {
            return;
        }

        String path = FormUtils.getPath(modelForm);

        for (Map.Entry<String, ModelPhysicsConfig.Bone> entry : physics.bones().entrySet())
        {
            String rootBone = entry.getKey();
            String title = path.isEmpty() ? "physics/" + rootBone : path + "/physics/" + rootBone;

            addTargetSheet(out, animation, modelForm, modelForm.physicsTargets.getAnchor(rootBone), title, Colors.MAGENTA, Icons.TIME);
        }
    }

    /**
     * One texture track per model material (OBJ material name / BOBJ mesh name), enumerated from
     * the loaded model. Each is a LINK channel layered over the material's static default at
     * playback - mirrors the bone tracks. Lives in the Model category beside the main texture track.
     */
    public static void addMaterialTextureSheets(ModelForm modelForm, ReplayKeyframes animation, List<UIKeyframeSheet> out)
    {
        ModelInstance model = ModelFormRenderer.getModel(modelForm);

        if (model == null)
        {
            return;
        }

        /* A model with at most one material ignores the material system entirely (its single texture is
         * driven by form.texture), so it exposes no per-material texture tracks - see the renderer. */
        if (model.materials.size() <= 1)
        {
            return;
        }

        String path = FormUtils.getPath(modelForm);

        for (String material : model.materials)
        {
            if (material == null || material.isEmpty())
            {
                continue;
            }

            String id = (path.isEmpty() ? "" : path + FormUtils.PATH_SEPARATOR) + "material_textures" + FormUtils.PATH_SEPARATOR + material;
            KeyframeChannel channel = animation.get(id);

            if (channel == null)
            {
                continue;
            }

            String title = path.isEmpty() ? "texture/" + material : path + "/texture/" + material;

            /* Seed a new keyframe with the material's current default texture (editor pick, else
             * folder/Kd, else the form/model default) so it starts there instead of null -
             * the texture picker then opens at that texture rather than the root. */
            out.add(new UIKeyframeSheet(id, IKey.constant(title), Colors.BLUE, false, channel, null)
                .icon(Icons.MATERIAL)
                .form(modelForm)
                .seed(() ->
                {
                    Link materialDefault = modelForm.materialTextures.getLink(material);

                    return materialDefault == null ? model.getMaterialTexture(material, model.getTexture()) : materialDefault;
                }));
        }
    }

    /**
     * A property a form/replay could animate. Nothing is created by
     * enumerating: {@link #peek} returns the existing leaf (or null),
     * {@link #resolve} creates it on demand when a track actually gets added.
     */
    public static class TrackCandidate
    {
        public final String id;
        public final String label;
        public final int color;
        public final boolean isBoneTrack;
        public final IKeyframeFactory factory;
        public final Supplier<BaseKeyframeFactoryValue<?>> peek;
        public final Supplier<BaseKeyframeFactoryValue<?>> resolve;
        public final Supplier<Object> seed;

        /** True for form-tree properties (animated in the replay's cluster), false for replay-level ones (embedded tracks). */
        public boolean form;

        public TrackCandidate(String id, String label, int color, boolean isBoneTrack, IKeyframeFactory factory, Supplier<BaseKeyframeFactoryValue<?>> peek, Supplier<BaseKeyframeFactoryValue<?>> resolve, Supplier<Object> seed)
        {
            this.id = id;
            this.label = label;
            this.color = color;
            this.isBoneTrack = isBoneTrack;
            this.factory = factory;
            this.peek = peek;
            this.resolve = resolve;
            this.seed = seed;
        }

        /**
         * Whether this property is already animated: the cluster's channel for form properties,
         * the embedded track for replay and clip ones. {@code animation} is the cluster the
         * property would be keyed into (see {@link FilmEditorContext#getActiveAnimation}); it is
         * only consulted for form properties, so camera clip candidates pass null.
         */
        public boolean hasTrack(ReplayKeyframes animation)
        {
            if (this.form)
            {
                return animation != null && animation.has(this.id);
            }

            BaseKeyframeFactoryValue<?> leaf = this.peek.get();

            return leaf != null && leaf.hasTrack();
        }
    }

    /**
     * Every property the picked camera clip could animate: its own factory leaves (x, y, z,
     * angles, fov, shader curves, ...), plus the envelope's keyframes-mode factor. The clip's
     * timeline metrics (enabled, title, layer, tick, duration) are left out — those are
     * structural, owned by the clips timeline, and animating them is meaningless.
     */
    public static List<TrackCandidate> collectClipTrackCandidates(Clip clip)
    {
        List<TrackCandidate> candidates = new ArrayList<>();

        if (clip == null)
        {
            return candidates;
        }

        for (BaseValue value : clip.getAll())
        {
            if (value == clip.enabled || value == clip.title || value == clip.layer || value == clip.tick || value == clip.duration)
            {
                continue;
            }

            if (value == clip.envelope)
            {
                collectClipTrackCandidates(clip, clip.envelope.factor, candidates);
            }
            else
            {
                collectClipTrackCandidates(clip, value, candidates);
            }
        }

        return candidates;
    }

    /** Walk a clip's value subtree, turning every animatable leaf into a candidate. */
    private static void collectClipTrackCandidates(Clip clip, BaseValue value, List<TrackCandidate> candidates)
    {
        if (!value.isVisible())
        {
            return;
        }

        if (value instanceof BaseKeyframeFactoryValue<?> leaf)
        {
            String label = UIReplaysEditor.relativeKey(clip, leaf);

            candidates.add(new TrackCandidate(label, label, UIReplaysEditor.getColor(label), false, leaf.getFactory(), () -> leaf, () -> leaf, null));
        }
        else if (value instanceof BaseValueGroup group && !(value instanceof KeyframeChannel))
        {
            for (BaseValue child : group.getAll())
            {
                collectClipTrackCandidates(clip, child, candidates);
            }
        }
    }

    /** Every property the replay could animate: its entity properties plus every form's candidates across the whole form tree. */
    public static List<TrackCandidate> collectReplayTrackCandidates(Replay replay)
    {
        List<TrackCandidate> candidates = new ArrayList<>();

        for (String key : ReplayProperties.CURATED_PROPERTIES)
        {
            if (replay.props.get(key) instanceof BaseKeyframeFactoryValue<?> property)
            {
                candidates.add(new TrackCandidate(key, key, UIReplaysEditor.getColor(key), false, property.getFactory(), () -> property, () -> property, null));
            }
        }

        for (BaseKeyframeFactoryValue<?> property : replay.getDisplayProperties())
        {
            String key = UIReplaysEditor.relativeKey(replay, property);

            candidates.add(new TrackCandidate(key, key, UIReplaysEditor.getColor(key), false, property.getFactory(), () -> property, () -> property, null));
        }

        int formStart = candidates.size();

        collectFormTrackCandidates(replay.form.get(), candidates, true);

        /* Everything the form contributed is animated through the replay's cluster */
        for (int i = formStart; i < candidates.size(); i++)
        {
            candidates.get(i).form = true;
        }

        return candidates;
    }

    /** The animatable properties a single form contributes (its own leaves plus model sub-tracks). */
    public static void collectFormTrackCandidates(Form form, List<TrackCandidate> candidates, boolean recurse)
    {
        if (form == null)
        {
            return;
        }

        boolean nested = form.getParentForm() != null;

        for (BaseValue property : form.getAll())
        {
            if (!property.isVisible() || (nested && property.getId().equals("anchor")))
            {
                continue;
            }

            if (property instanceof BaseKeyframeFactoryValue<?> leaf)
            {
                String key = FormUtils.getPropertyPath(leaf);

                candidates.add(new TrackCandidate(key, key, UIReplaysEditor.getColor(key), false, leaf.getFactory(), () -> leaf, () -> leaf, null));
            }
        }

        if (form instanceof ModelForm modelForm)
        {
            collectModelTrackCandidates(modelForm, candidates);
        }

        if (recurse)
        {
            for (BodyPart part : form.parts.getAllTyped())
            {
                collectFormTrackCandidates(part.getForm(), candidates, true);
            }
        }
    }

    private static void collectModelTrackCandidates(ModelForm modelForm, List<TrackCandidate> candidates)
    {
        ModelInstance model = ModelFormRenderer.getModel(modelForm);
        String path = FormUtils.getPath(modelForm);

        if (model != null)
        {
            IModel iModel = model.model;
            Map<String, Integer> parentToColor = new HashMap<>();
            int[] hueIndex = {0};

            for (String bone : iModel.getGroupKeysInHierarchyOrder())
            {
                if (PoseBones.isHidden(model.config.bones, bone))
                {
                    continue;
                }

                String parent = iModel.getParentGroupKey(bone);
                int color = parentToColor.computeIfAbsent(parent, (p) ->
                    Colors.HSVtoRGB((hueIndex[0]++ % BONE_TRACK_HUE_COUNT) / (float) BONE_TRACK_HUE_COUNT, 0.7F, 0.7F).getRGBColor()
                );
                /* Listed by their full key ("pose/head", "0/pose/head"): every other candidate
                 * carries its category (ik/, physics/, texture/), and a bare bone name reads as a
                 * form property in the flat picker — a bone called "anchor" beside the form's own
                 * anchor track being the case that gives it away. The dope sheet's rows keep the
                 * short name; there the Pose section header and the hierarchy indent say it. */
                String key = boneSheetId(path, bone);

                candidates.add(new TrackCandidate(key, key, color, true, KeyframeFactories.POSE_TRANSFORM, () -> modelForm.pose.getBone(bone), () -> modelForm.pose.getOrCreateBone(bone), null));
            }
        }

        if (model != null && model.materials.size() > 1)
        {
            for (String material : model.materials)
            {
                if (material == null || material.isEmpty())
                {
                    continue;
                }

                String id = (path.isEmpty() ? "" : path + FormUtils.PATH_SEPARATOR) + "material_textures" + FormUtils.PATH_SEPARATOR + material;
                String title = path.isEmpty() ? "texture/" + material : path + "/texture/" + material;

                candidates.add(new TrackCandidate(id, title, Colors.BLUE, false, KeyframeFactories.LINK, () -> modelForm.materialTextures.getTexture(material), () -> modelForm.materialTextures.getOrCreate(material), () ->
                {
                    Link materialDefault = modelForm.materialTextures.getLink(material);

                    return materialDefault == null ? model.getMaterialTexture(material, model.getTexture()) : materialDefault;
                }));
            }
        }

        if (model != null)
        {
            model.form = modelForm;

            List<String> controllers = ModelIKRuntime.getControllers(model);

            if (!controllers.isEmpty())
            {
                String id = (path.isEmpty() ? "" : path + FormUtils.PATH_SEPARATOR) + "ik_controls";

                candidates.add(new TrackCandidate(id, path.isEmpty() ? "ik" : path + "/ik", Colors.YELLOW, false, KeyframeFactories.IK, () -> modelForm.ikControls, () -> modelForm.ikControls, () -> buildIKControls(modelForm)));
            }

            for (String controller : controllers)
            {
                if (controller == null || controller.isEmpty())
                {
                    continue;
                }

                String id = (path.isEmpty() ? "" : path + FormUtils.PATH_SEPARATOR) + "ik_targets" + FormUtils.PATH_SEPARATOR + controller;
                String title = path.isEmpty() ? "ik/" + controller : path + "/ik/" + controller;

                candidates.add(new TrackCandidate(id, title, Colors.CYAN, false, KeyframeFactories.ANCHOR, () -> modelForm.ikTargets.getAnchor(controller), () -> modelForm.ikTargets.getOrCreate(controller), null));
            }

            for (String controller : ModelIKRuntime.getPoleControllers(model))
            {
                if (controller == null || controller.isEmpty())
                {
                    continue;
                }

                String id = (path.isEmpty() ? "" : path + FormUtils.PATH_SEPARATOR) + "pole_targets" + FormUtils.PATH_SEPARATOR + controller;
                String title = path.isEmpty() ? "pole/" + controller : path + "/pole/" + controller;

                candidates.add(new TrackCandidate(id, title, Colors.ORANGE, false, KeyframeFactories.ANCHOR, () -> modelForm.poleTargets.getAnchor(controller), () -> modelForm.poleTargets.getOrCreate(controller), null));
            }
        }

        ModelPhysicsConfig physics = null;

        if (modelForm.physics.get() instanceof MapType map)
        {
            physics = ModelPhysicsIO.fromData(map);
        }

        if (physics != null && physics.bones() != null && !physics.bones().isEmpty())
        {
            String controlsId = (path.isEmpty() ? "" : path + FormUtils.PATH_SEPARATOR) + "physics_controls";
            String windId = (path.isEmpty() ? "" : path + FormUtils.PATH_SEPARATOR) + "wind_control";

            candidates.add(new TrackCandidate(controlsId, path.isEmpty() ? "physics" : path + "/physics", Colors.GREEN, false, KeyframeFactories.PHYSICS, () -> modelForm.physicsControls, () -> modelForm.physicsControls, () -> buildPhysicsControls(modelForm)));
            candidates.add(new TrackCandidate(windId, path.isEmpty() ? "wind" : path + "/wind", Colors.CYAN, false, KeyframeFactories.WIND, () -> modelForm.windControl, () -> modelForm.windControl, () -> buildWindControl(modelForm)));

            if (model != null)
            {
                for (String rootBone : physics.bones().keySet())
                {
                    String id = (path.isEmpty() ? "" : path + FormUtils.PATH_SEPARATOR) + "physics_targets" + FormUtils.PATH_SEPARATOR + rootBone;
                    String title = path.isEmpty() ? "physics/" + rootBone : path + "/physics/" + rootBone;

                    candidates.add(new TrackCandidate(id, title, Colors.MAGENTA, false, KeyframeFactories.ANCHOR, () -> modelForm.physicsTargets.getAnchor(rootBone), () -> modelForm.physicsTargets.getOrCreate(rootBone), null));
                }
            }
        }
    }

    private static void addTargetSheet(List<UIKeyframeSheet> out, ReplayKeyframes animation, ModelForm modelForm, ValueAnchor target, String title, int color, Icon icon)
    {
        if (target == null)
        {
            return;
        }

        String id = FormUtils.getPropertyPath(target);
        KeyframeChannel channel = animation.get(id);

        if (channel == null)
        {
            return;
        }

        out.add(new UIKeyframeSheet(id, IKey.constant(title), color, false, channel, null).icon(icon).form(modelForm));
    }

    /**
     * Attach a form-animation channel for the property on the replay, seeded at the
     * film cursor (from the supplier, else the property's current value) so the track
     * appears without visibly changing anything. The cluster counterpart of
     * {@link UIFieldBinding#attachTrack} for a replay's form properties.
     */
    public static void attachFormTrack(UIFilmPanel panel, Replay replay, BaseKeyframeFactoryValue<?> property, Supplier<Object> seed)
    {
        if (replay == null || property == null)
        {
            return;
        }

        ReplayKeyframes animation = panel.getEditorState().getActiveAnimation(property);
        KeyframeChannel channel = animation.getOrCreate(replay.form.get(), FormUtils.getPropertyPath(property));

        if (channel == null)
        {
            return;
        }

        float tick = panel.getCursor();

        BaseValue.edit(channel, (c) ->
        {
            if (c.isEmpty())
            {
                Object value = seed == null ? null : seed.get();

                c.insert(tick, c.getFactory().copy(value == null ? property.getOriginalValue() : value));

                /* Auto-key keys a fresh pose bone at every column its siblings already
                 * key, so the whole pose stays keyed together */
                AutoKey.backfillPoseColumns(panel, animation, property, c);
            }
        });
    }

    private static int getBoneDepth(IModel model, String bone)
    {
        int depth = 0;
        String current = bone;

        while (current != null && !current.isEmpty())
        {
            current = model.getParentGroupKey(current);

            if (current != null && !current.isEmpty())
            {
                depth++;
            }
        }

        return Math.max(0, depth);
    }

    public static boolean startFilmGizmo(UIFilmPanel panel, UIContext context, int stencilIndex, float gizmoTransition)
    {
        if (panel.isFlying())
        {
            return false;
        }

        /* The Entity properties tab takes over the gizmo to drag the replay's own
         * placement (position + yaw). It's world-aligned, so the plain rendered-gizmo
         * drag (identity Jacobian + world axes) is exactly right — no numeric sampler. */
        if (panel.getController().isEntityGizmo())
        {
            UIPropTransform entityTransform = panel.parameters.entityProperties.getGizmoTransform();
            GizmoDrag entityDrag = GizmoDrag.fromRenderedGizmo(panel.getCamera(), panel.preview.getViewport());

            return Gizmo.INSTANCE.start(stencilIndex, context.mouseX, context.mouseY, entityTransform, entityDrag);
        }

        /* In replay mode the gizmo drags the inline form editor's transform (pose
         * bone or the form's own) instead of the dope sheet selection. */
        UIFilmFormEditor formEditor = panel.getActiveFormEditor();

        if (formEditor != null)
        {
            UIPropTransform formTransform = formEditor.getGizmoTransform();

            if (formTransform == null)
            {
                return false;
            }

            GizmoDrag formDrag = formEditor.buildGizmoDrag(formTransform, gizmoTransition);

            return Gizmo.INSTANCE.start(stencilIndex, context.mouseX, context.mouseY, formTransform, formDrag);
        }

        /* No inline form editor (not editing a replay's form): nothing for the gizmo to drive. */
        return false;
    }

    /**
     * Numeric Jacobian / rotate-axes for the anchor gizmo: the sampler returns
     * the form's resolved anchor matrix ({@link BaseFilmController#getGizmoAnchorCompositeMatrix},
     * the same {@code target} the form renders with), so perturbing the keyframe's
     * {@code anchor.transform} reveals how it moves the form in world space.
     */
    public static void buildAnchorGizmoDrag(
        UIFilmPanel panel,
        Camera camera,
        GizmoDrag drag,
        UIPropTransform transform,
        Replay replay,
        IEntity entity,
        float transition
    )
    {
        Supplier<Matrix4f> matrixSampler = () ->
        {
            Form form = entity.getForm();
            float tick = panel.getCursor() + (panel.getRunner().isRunning() ? transition : 0F);

            if (form != null)
            {
                /* Push the perturbed keyframe state onto the form so the resolved
                 * anchor matrix reflects this sample. */
                replay.applyAnimation(form, tick);
            }

            Matrix4f m = BaseFilmController.getGizmoAnchorCompositeMatrix(
                panel.getController().getEntities(),
                entity,
                replay,
                camera.position.x,
                camera.position.y,
                camera.position.z,
                transition
            );

            return m == null ? new Matrix4f() : m;
        };

        drag.setRotateAxes(GizmoDrag.computeRotateAxes(transform.getTransform(), matrixSampler));
        drag.setJacobian(GizmoDrag.computeTranslateJacobian(
            transform.getTransform(),
            () -> matrixSampler.get().getTranslation(new Vector3f())
        ));

        /* Restore the form to its unperturbed state */
        Form form = entity.getForm();
        if (form != null)
        {
            float tick = panel.getCursor() + (panel.getRunner().isRunning() ? transition : 0F);
            replay.applyAnimation(form, tick);
        }
    }

    /* Picking form and form properties */

    public static void pickForm(UIKeyframeEditor keyframeEditor, ICursor cursor, Form form, String bone, boolean insert)
    {
        if (form == null || keyframeEditor == null || bone.isEmpty())
        {
            return;
        }

        /* A left-click bone pick only re-targets the gizmo and inline form editor; it no
         * longer selects the closest keyframe nor moves the playhead there. Only an insert
         * gesture touches the dope sheet. */
        if (!insert)
        {
            return;
        }

        String path = FormUtils.getPath(form);
        String boneKey = boneSheetId(path, bone);
        UIKeyframeSheet sheet = resolveBoneSheet(keyframeEditor, boneKey, path);

        if (sheet == null)
        {
            return;
        }

        /* When the per-limb bone track is empty/absent, resolveBoneSheet falls back
         * to the form's pose track. Insert there instead of doing nothing: select
         * the keyframe already at the cursor, or add a fresh one. */
        if (isPoseSheet(sheet, path))
        {
            insertIntoPoseSheet(keyframeEditor, cursor, bone, sheet);
            return;
        }

        /* Non-empty per-limb track: keep suppressing per-limb inserts while a pose
         * keyframe of this form is the active selection. */
        IUIKeyframeGraph graph = keyframeEditor.view.getGraph();
        Keyframe selected = graph.getSelected();
        UIKeyframeSheet currentSheet = selected != null ? graph.getSheet(selected) : null;

        if (isPoseSheet(currentSheet, path))
        {
            return;
        }

        pickProperty(keyframeEditor, cursor, sheet);
    }

    private static UIKeyframeSheet resolveBoneSheet(UIKeyframeEditor keyframeEditor, String boneKey, String formPath)
    {
        IUIKeyframeGraph graph = keyframeEditor.view.getGraph();
        UIKeyframeSheet sheet = graph.getSheet(boneKey);

        if (sheet == null)
        {
            /* Fallback: match by id ignoring case (stencil may return "head", sheet id may be "pose/Head") */
            for (UIKeyframeSheet s : graph.getSheets())
            {
                if (s.id != null && s.id.equalsIgnoreCase(boneKey))
                {
                    sheet = s;
                    break;
                }
            }
        }

        if (sheet != null)
        {
            /* Per-limb bone tracks are optional and frequently empty; when the matched track has no
             * keyframes, fall back to the form's main pose track so the click still selects the
             * closest pose keyframe (as a non-per-limb bone like the torso already does) instead of
             * doing nothing unless a pose keyframe happens to be selected already. */
            if (sheet.channel.isEmpty())
            {
                UIKeyframeSheet poseSheet = getPreferredPoseSheet(graph, formPath);

                if (poseSheet != null)
                {
                    return poseSheet;
                }
            }

            return sheet;
        }

        return getPreferredPoseSheet(graph, formPath);
    }

    private static UIKeyframeSheet getPoseSheet(IUIKeyframeGraph graph, String formPath)
    {
        for (UIKeyframeSheet sheet : graph.getSheets())
        {
            if (isPoseSheet(sheet, formPath))
            {
                return sheet;
            }
        }

        return null;
    }

    private static UIKeyframeSheet getPreferredPoseSheet(IUIKeyframeGraph graph, String formPath)
    {
        /* Prefer the pose track the user is actually working in - the currently selected pose keyframe, then
         * the last selected sheet (remembered across clicks) - so picks and inserts stay on that track (e.g.
         * an overlay) instead of snapping back to the form's top pose track. */
        Keyframe selected = graph.getSelected();
        UIKeyframeSheet current = selected != null ? graph.getSheet(selected) : null;

        if (isPoseSheet(current, formPath))
        {
            return current;
        }

        UIKeyframeSheet last = graph.getLastSheet();

        if (isPoseSheet(last, formPath))
        {
            return last;
        }

        return getPoseSheet(graph, formPath);
    }

    private static void pickProperty(UIKeyframeEditor keyframeEditor, ICursor cursor, UIKeyframeSheet sheet)
    {
        IUIKeyframeGraph graph = keyframeEditor.view.getGraph();
        Keyframe keyframe = graph.addKeyframe(sheet, cursor.getCursor(), null);

        graph.selectKeyframe(keyframe);
    }

    private static Keyframe getKeyframeAt(UIKeyframeSheet sheet, int tick)
    {
        for (Object o : sheet.channel.getKeyframes())
        {
            Keyframe keyframe = (Keyframe) o;

            if ((int) keyframe.getTick() == tick)
            {
                return keyframe;
            }
        }

        return null;
    }

    /**
     * Insert fallback onto the form's pose track, used when a bone's per-limb
     * track is empty/absent: select the keyframe already sitting at the cursor
     * (so the gesture never duplicates it), otherwise add a fresh one. Either
     * way the bone is highlighted in the pose editor.
     */
    private static void insertIntoPoseSheet(UIKeyframeEditor keyframeEditor, ICursor cursor, String bone, UIKeyframeSheet poseSheet)
    {
        IUIKeyframeGraph graph = keyframeEditor.view.getGraph();
        int tick = cursor.getCursor();
        Keyframe existing = getKeyframeAt(poseSheet, tick);

        if (existing != null)
        {
            if (poseSheet.selection.getSelected().size() <= 1)
            {
                forceSelectInSheet(graph, poseSheet, existing);
            }
        }
        else
        {
            Keyframe keyframe = graph.addKeyframe(poseSheet, tick, null);
            graph.selectKeyframe(keyframe);
        }
    }

    private static boolean isPoseSheet(UIKeyframeSheet sheet, String formPath)
    {
        if (sheet == null || sheet.id == null)
        {
            return false;
        }

        String prefix = formPath.isEmpty() ? "" : formPath + FormUtils.PATH_SEPARATOR;

        /* The whole-pose track is matched exactly so per-bone tracks ("pose/<bone>") are excluded */
        return sheet.id.equals(prefix + "pose");
    }

    private static void forceSelectInSheet(IUIKeyframeGraph graph, UIKeyframeSheet sheet, Keyframe keyframe)
    {
        /* World-pick must deterministically activate exactly clicked sheet/keyframe */
        graph.clearSelection();
        sheet.selection.add(keyframe);
        graph.pickKeyframe(keyframe);
    }

    /* Converting Blockbench model keyframes to pose keyframes */

    /**
     * Bake a model animation into the pose tree's per-bone tracks: every
     * sampled tick inserts a keyframe on each visible bone's track.
     */
    public static void animationToBoneKeyframes(
        UIKeyframeEditor keyframeEditor, Replay replay,
        ModelForm modelForm, IEntity entity,
        int tick, String animationKey, boolean onlyKeyframes, int length, int step
    ) {
        ModelInstance model = ModelFormRenderer.getModel(modelForm);
        Animation animation = model.animations.get(animationKey);

        if (animation == null)
        {
            return;
        }

        List<String> bones = new ArrayList<>(model.model.getGroupKeysInHierarchyOrder());

        bones.removeIf((bone) -> PoseBones.isHidden(model.config.bones, bone));
        keyframeEditor.view.getDopeSheet().clearSelection();

        List<Float> ticks;

        if (onlyKeyframes)
        {
            ticks = getTicks(animation);
        }
        else
        {
            ticks = new ArrayList<>();

            for (int i = 0; i < length; i += step)
            {
                ticks.add((float) i);
            }
        }

        for (float i : ticks)
        {
            model.model.resetPose();
            model.model.apply(entity, animation, i, 1F, 0F, false);

            Pose pose = model.model.createPose();

            for (String bone : bones)
            {
                /* Bakes into the replay's cluster channel for the bone (creating it),
                 * not an embedded track on the bone leaf */
                String boneKey = FormUtils.getPropertyPath(modelForm.pose.getOrCreateBone(bone));
                KeyframeChannel<PoseTransform> track = (KeyframeChannel<PoseTransform>) (KeyframeChannel) replay.animation.getOrCreate(replay.form.get(), boneKey);

                if (track == null)
                {
                    continue;
                }

                int insert = track.insert(tick + i, (PoseTransform) pose.get(bone).copy());

                for (UIKeyframeSheet sheet : keyframeEditor.view.getGraph().getSheets())
                {
                    if (sheet.channel == track)
                    {
                        sheet.selection.add(insert);

                        break;
                    }
                }
            }
        }

        keyframeEditor.view.getDopeSheet().pickSelected();
    }

    public static void animationToPoseKeyframes(
        UIKeyframeEditor keyframeEditor, UIKeyframeSheet sheet,
        ModelForm modelForm, IEntity entity,
        int tick, String animationKey, boolean onlyKeyframes, int length, int step
    ) {
        ModelInstance model = ModelFormRenderer.getModel(modelForm);
        Animation animation = model.animations.get(animationKey);

        if (animation != null)
        {
            keyframeEditor.view.getDopeSheet().clearSelection();

            if (onlyKeyframes)
            {
                List<Float> list = getTicks(animation);

                for (float i : list)
                {
                    fillAnimationPose(sheet, i, model, entity, animation, tick);
                }
            }
            else
            {
                for (int i = 0; i < length; i += step)
                {
                    fillAnimationPose(sheet, i, model, entity, animation, tick);
                }
            }

            keyframeEditor.view.getDopeSheet().pickSelected();
        }
    }

    private static List<Float> getTicks(Animation animation)
    {
        Set<Float> integers = new HashSet<>();

        for (AnimationPart value : animation.parts.values())
        {
            for (KeyframeChannel<MolangVector> channel : value.channels)
            {
                for (Keyframe<MolangVector> keyframe : channel.getKeyframes())
                {
                    integers.add(keyframe.getTick());
                }
            }
        }

        ArrayList<Float> ticks = new ArrayList<>(integers);

        Collections.sort(ticks);

        return ticks;
    }

    private static void fillAnimationPose(UIKeyframeSheet sheet, float i, ModelInstance model, IEntity entity, Animation animation, int current)
    {
        model.model.resetPose();
        model.model.apply(entity, animation, i, 1F, 0F, false);

        int insert = sheet.channel.insert(current + i, model.model.createPose());

        sheet.selection.add(insert);
    }

    /**
     * Insert {@code amount} ticks of empty space at {@code where} across the whole film: every
     * replay's property, display and form keyframe tracks shift forward, and the camera clips
     * ripple too (clips after the point move, a clip spanning it stretches). A film-wide timeline
     * edit, offered from the dopesheet's timeline context menu.
     */
    public static void insertSpace(Film film, int where, int amount)
    {
        if (film == null || amount <= 0)
        {
            return;
        }

        for (Replay replay : film.replays.getList())
        {
            for (KeyframeChannel<?> channel : replay.props.getTracks())
            {
                channel.insertSpace(where, amount);
            }

            for (BaseKeyframeFactoryValue<?> property : replay.getDisplayProperties())
            {
                if (property.hasTrack())
                {
                    property.getTrack().insertSpace(where, amount);
                }
            }

            for (KeyframeChannel<?> channel : replay.animation.channels.values())
            {
                channel.insertSpace(where, amount);
            }

            for (ReplayLayer layer : replay.layers.getList())
            {
                for (KeyframeChannel<?> channel : layer.keyframes.channels.values())
                {
                    channel.insertSpace(where, amount);
                }
            }
        }

        film.camera.insertSpace(where, amount);
    }

    /* Offer bone hierarchy options */

    /** Leaf bone pick for {@link #pickFormWithOffers}; {@code insert}
     *  distinguishes a left-click select from a middle-click insert. */
    public interface FormPicker
    {
        void pick(Form form, String bone, boolean insert);
    }

    /**
     * Shared viewport bone-pick gesture for the film, replay and animation
     * state editors: left / Ctrl+right select, middle inserts, Ctrl offers
     * adjacent bones, Shift offers the hierarchy. The leaf {@code picker}
     * supplies the editor-specific selection. Returns whether the click
     * was consumed.
     */
    public static boolean pickFormWithOffers(UIContext context, Pair<Form, String> pair, FormPicker picker)
    {
        boolean select = context.mouseButton == 0 || (context.mouseButton == 2 && Window.isCtrlPressed());
        boolean insert = context.mouseButton == 1;

        if (!select && !insert)
        {
            return false;
        }

        if (Window.isCtrlPressed())
        {
            offerAdjacent(context, pair.a, pair.b, (bone) -> picker.pick(pair.a, bone, insert));
        }
        else if (Window.isShiftPressed())
        {
            offerHierarchy(context, pair.a, pair.b, (bone) -> picker.pick(pair.a, bone, insert));
        }
        else
        {
            picker.pick(pair.a, pair.b, insert);
        }

        return true;
    }

    public static void offerAdjacent(UIContext context, Form form, String bone, Consumer<String> consumer)
    {
        if (form == null)
        {
            return;
        }

        if (!bone.isEmpty() && form instanceof ModelForm modelForm)
        {
            ModelInstance model = ModelFormRenderer.getModel(modelForm);

            if (model == null)
            {
                return;
            }

            context.replaceContextMenu((menu) ->
            {
                for (String modelGroup : model.model.getAdjacentGroups(bone))
                {
                    if (PoseBones.isHidden(model.config.bones, modelGroup))
                    {
                        continue;
                    }

                    menu.action(Icons.LIMB, IKey.constant(modelGroup), () -> consumer.accept(modelGroup));
                }

                menu.autoKeys();
            });
        }
    }

    public static void offerHierarchy(UIContext context, Form form, String bone, Consumer<String> consumer)
    {
        if (form == null)
        {
            return;
        }

        if (!bone.isEmpty() && form instanceof ModelForm modelForm)
        {
            ModelInstance model = ModelFormRenderer.getModel(modelForm);

            if (model == null)
            {
                return;
            }

            context.replaceContextMenu((menu) ->
            {
                for (String modelGroup : model.model.getHierarchyGroups(bone))
                {
                    if (PoseBones.isHidden(model.config.bones, modelGroup))
                    {
                        continue;
                    }

                    menu.action(Icons.LIMB, IKey.constant(modelGroup), () -> consumer.accept(modelGroup));
                }

                menu.autoKeys();
            });
        }
    }
}
