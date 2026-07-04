package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.cubic.IModel;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.Gizmo;
import mchorse.bbs_mod.ui.utils.GizmoDrag;
import mchorse.bbs_mod.ui.utils.TransformSpace;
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
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.states.StateProperties;
import mchorse.bbs_mod.forms.values.ValueAnchor;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.math.molang.expressions.MolangExpression;
import mchorse.bbs_mod.ui.film.ICursor;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeEditor;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.UIAnchorKeyframeFactory;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.UIPoseKeyframeFactory;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.UIPoseTransformKeyframeFactory;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.UITransformKeyframeFactory;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.graphs.IUIKeyframeGraph;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.core.ValueLink;
import mchorse.bbs_mod.settings.values.core.ValuePoseTransform;
import mchorse.bbs_mod.settings.values.core.ValuePoseTree;
import mchorse.bbs_mod.settings.values.core.ValueTransform;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.AnimationEvaluator;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.KeyframeSegment;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;
import mchorse.bbs_mod.utils.pose.Pose;
import mchorse.bbs_mod.utils.pose.PoseTransform;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class UIReplaysEditorUtils
{
    private static final int BONE_TRACK_HUE_COUNT = 12;

    public static void insertPoseKeyframesAtTick(Replay replay, float tick)
    {
        if (replay == null || replay.form.get() == null)
        {
            return;
        }

        BaseValue.edit(replay.form, (form) ->
        {
            for (BaseKeyframeFactoryValue<?> property : AnimationEvaluator.collectTracked(form.get()))
            {
                if (property.getParent() instanceof ValuePoseTree && property.isAnimated())
                {
                    insertPoseTransformKeyframe((KeyframeChannel<PoseTransform>) property.getTrack(), tick, null);
                }
            }
        });
    }

    public static <T> Keyframe<T> ensureKeyframe(UIKeyframeSheet sheet, float tick)
    {
        if (sheet == null)
        {
            return null;
        }

        for (Keyframe<T> keyframe : (List<Keyframe<T>>) sheet.channel.getKeyframes())
        {
            if (keyframe.getTick() == tick)
            {
                return keyframe;
            }
        }

        KeyframeSegment<T> segment = sheet.channel.find(tick);
        BaseValueBasic property = sheet.property;
        Keyframe<T> template = null;
        T value;

        if (segment != null)
        {
            value = segment.createInterpolated();
            template = segment.a;
        }
        else if (property != null)
        {
            value = (T) sheet.channel.getFactory().copy(property.get());
        }
        else if (sheet.seed != null)
        {
            value = (T) sheet.seed.get();
        }
        else
        {
            value = (T) sheet.channel.getFactory().createEmpty();
        }

        int index = sheet.channel.insert(tick, value);
        Keyframe<T> keyframe = (Keyframe<T>) sheet.channel.get(index);

        if (template != null && template != keyframe)
        {
            keyframe.copyOverExtra(template);
        }

        return keyframe;
    }

    public static <T> void forEachSelectedKeyframe(UIKeyframes editor, Keyframe<?> keyframe, Consumer<Keyframe<T>> consumer)
    {
        if (editor == null || keyframe == null)
        {
            return;
        }

        for (UIKeyframeSheet sheet : editor.getGraph().getSheets())
        {
            if (sheet.channel.getFactory() != keyframe.getFactory())
            {
                continue;
            }

            for (Keyframe selected : sheet.selection.getSelected())
            {
                consumer.accept((Keyframe<T>) selected);
            }
        }
    }

    public static <T> void forEachRecordedKeyframe(UIKeyframes editor, Keyframe<?> keyframe, int tick, Consumer<Keyframe<T>> consumer)
    {
        if (editor == null || keyframe == null)
        {
            return;
        }

        for (UIKeyframeSheet sheet : editor.getGraph().getSheets())
        {
            if (sheet.channel.getFactory() != keyframe.getFactory() || sheet.selection.getSelected().isEmpty())
            {
                continue;
            }

            Keyframe<T> recorded = ensureKeyframe(sheet, tick);

            if (recorded != null)
            {
                consumer.accept(recorded);
            }
        }
    }

    private static void insertPoseTransformKeyframe(KeyframeChannel<PoseTransform> channel, float tick, PoseTransform value)
    {
        KeyframeSegment<PoseTransform> segment = channel.find(tick);
        PoseTransform poseTransform = value == null
            ? segment != null ? segment.createInterpolated() : new PoseTransform()
            : (PoseTransform) value.copy();

        int index = channel.insert(tick, poseTransform);
        Keyframe<PoseTransform> keyframe = channel.get(index);
        Keyframe<PoseTransform> template = segment != null ? segment.a : null;

        if (template != null && template != keyframe)
        {
            keyframe.copyOverExtra(template);
        }
    }

    /** The sheet id of a pose tree bone track: the bone leaf's property path. */
    public static String boneSheetId(String formPath, String bone)
    {
        String tail = "pose" + FormUtils.PATH_SEPARATOR + bone;

        return formPath.isEmpty() ? tail : formPath + FormUtils.PATH_SEPARATOR + tail;
    }

    public static void addBoneTrackSheets(ModelForm modelForm, List<UIKeyframeSheet> out)
    {
        addBoneTrackSheets(modelForm, out, null);
    }

    public static void addBoneTrackSheets(ModelForm modelForm, List<UIKeyframeSheet> out, Map<String, Integer> depthBySheetId)
    {
        if (!modelForm.boneTracks.get())
        {
            return;
        }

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
            if (PoseBones.isHidden(model.disabledBones, bone))
            {
                continue;
            }

            String parent = iModel.getParentGroupKey(bone);
            int color = parentToColor.computeIfAbsent(parent, (p) ->
                Colors.HSVtoRGB((hueIndex[0]++ % BONE_TRACK_HUE_COUNT) / (float) BONE_TRACK_HUE_COUNT, 0.7F, 0.7F).getRGBColor()
            );

            String path = FormUtils.getPath(modelForm);
            String boneKey = boneSheetId(path, bone);
            String title = path.isEmpty() ? bone : path + "/" + bone;
            ValuePoseTransform property = modelForm.pose.getOrCreateBone(bone);

            out.add(new UIKeyframeSheet(boneKey, IKey.constant(title), color, false, property.createTrack(), property, true).form(modelForm));

            if (depthBySheetId != null)
            {
                depthBySheetId.put(boneKey, getBoneDepth(iModel, bone));
            }
        }
    }

    /**
     * The animation state variant of the bone tracks: states keep path-keyed
     * channels (several states can animate one bone at once), so the sheets
     * bind to the state's own channels rather than embedded tracks.
     */
    public static void addBoneTrackSheets(ModelForm modelForm, StateProperties properties, List<UIKeyframeSheet> out)
    {
        if (!modelForm.boneTracks.get())
        {
            return;
        }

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
            if (PoseBones.isHidden(model.disabledBones, bone))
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
            KeyframeChannel channel = properties.registerChannel(boneKey, KeyframeFactories.POSE_TRANSFORM);
            ValueTransform transform = new ValueTransform(boneKey, new PoseTransform());

            out.add(new UIKeyframeSheet(boneKey, IKey.constant(title), color, false, channel, transform, true).form(modelForm));
        }
    }

    public static void addIKTargetSheets(ModelForm modelForm, List<UIKeyframeSheet> out)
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

            addTargetSheet(out, modelForm, modelForm.ikTargets.getOrCreate(controller), title, Colors.CYAN, null);
        }
    }

    /**
     * One IK-controls track per form (only if it has enabled chains): a single
     * keyframe sheet whose value holds the per-chain scalars (weight, softness,
     * pole, enabled), layered over the form's IK config at playback — mirrors the
     * single pose track. It is not a form property, so it carries its owning form
     * for the editor to list chains.
     */
    public static void addIKControlSheet(ModelForm modelForm, List<UIKeyframeSheet> out)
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
        String title = path.isEmpty() ? "ik" : path + "/ik";

        out.add(new UIKeyframeSheet(id, IKey.constant(title), Colors.YELLOW, false, modelForm.ikControls.createTrack(), null)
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

    public static void addPoleTargetSheets(ModelForm modelForm, List<UIKeyframeSheet> out)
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

            addTargetSheet(out, modelForm, modelForm.poleTargets.getOrCreate(controller), title, Colors.ORANGE, null);
        }
    }

    /**
     * One physics-controls track per form (only if it has physics chains): a single
     * keyframe sheet whose value holds the per-chain scalars (weight, gravity,
     * damping, stiffness, enabled), keyed by root bone and layered over the form's
     * physics config at playback — mirrors {@link #addIKControlSheet}. It is not a
     * form property, so it carries its owning form for the editor to list chains.
     */
    public static void addPhysicsControlSheet(ModelForm modelForm, List<UIKeyframeSheet> out)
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
        String title = path.isEmpty() ? "physics" : path + "/physics";

        out.add(new UIKeyframeSheet(id, IKey.constant(title), Colors.GREEN, false, modelForm.physicsControls.createTrack(), null)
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
    public static void addWindControlSheet(ModelForm modelForm, List<UIKeyframeSheet> out)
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
        String title = path.isEmpty() ? "wind" : path + "/wind";

        out.add(new UIKeyframeSheet(id, IKey.constant(title), Colors.CYAN, false, modelForm.windControl.createTrack(), null)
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

    public static void addPhysicsTargetSheets(ModelForm modelForm, List<UIKeyframeSheet> out)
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

            addTargetSheet(out, modelForm, modelForm.physicsTargets.getOrCreate(rootBone), title, Colors.MAGENTA, Icons.TIME);
        }
    }

    /**
     * One texture track per model material (OBJ material name / BOBJ mesh name), enumerated from
     * the loaded model. Each is a LINK channel layered over the material's static default at
     * playback - mirrors the bone tracks. Lives in the Model category beside the main texture track.
     */
    public static void addMaterialTextureSheets(ModelForm modelForm, List<UIKeyframeSheet> out)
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

            ValueLink property = modelForm.materialTextures.getOrCreate(material);
            String id = FormUtils.getPropertyPath(property);
            String title = path.isEmpty() ? "texture/" + material : path + "/texture/" + material;

            /* Seed a new keyframe with the material's current default texture (editor pick, else
             * folder/Kd, else the form/model default) so it starts there instead of null -
             * the texture picker then opens at that texture rather than the root. */
            out.add(new UIKeyframeSheet(id, IKey.constant(title), Colors.BLUE, false, property.createTrack(), null)
                .icon(Icons.MATERIAL)
                .form(modelForm)
                .seed(() ->
                {
                    Link materialDefault = modelForm.materialTextures.getLink(material);

                    return materialDefault == null ? model.getMaterialTexture(material, model.texture) : materialDefault;
                }));
        }
    }

    /** Collect every track a single form contributes to the timeline (its own properties plus model sub-tracks), used to populate the per-form track filter. */
    public static List<UIKeyframeSheet> collectFormTrackSheets(Form form)
    {
        List<UIKeyframeSheet> sheets = new ArrayList<>();

        if (form == null)
        {
            return sheets;
        }

        for (BaseValue property : form.getAll())
        {
            if (!property.isVisible() || property.getId().equals("anchor"))
            {
                continue;
            }

            if (property instanceof BaseKeyframeFactoryValue<?> keyframeFactoryValue)
            {
                String key = property.getId();

                sheets.add(new UIKeyframeSheet(key, IKey.constant(form.getTrackName(key)), UIReplaysEditor.getColor(key), false, keyframeFactoryValue.createTrack(), keyframeFactoryValue).icon(UIReplaysEditor.getIcon(key)));
            }
        }

        if (form instanceof ModelForm modelForm)
        {
            addMaterialTextureSheets(modelForm, sheets);
            addPhysicsControlSheet(modelForm, sheets);
            addWindControlSheet(modelForm, sheets);
            addPhysicsTargetSheets(modelForm, sheets);
            addBoneTrackSheets(modelForm, sheets);
            addIKControlSheet(modelForm, sheets);
            addIKTargetSheets(modelForm, sheets);
            addPoleTargetSheets(modelForm, sheets);
        }

        return sheets;
    }

    private static void addTargetSheet(List<UIKeyframeSheet> out, ModelForm modelForm, ValueAnchor target, String title, int color, Icon icon)
    {
        String id = FormUtils.getPropertyPath(target);

        out.add(new UIKeyframeSheet(id, IKey.constant(title), color, false, target.createTrack(), null).icon(icon).form(modelForm));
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

    public static UIPropTransform getEditableTransform(UIKeyframeEditor editor)
    {
        if (editor == null || editor.editor == null)
        {
            return null;
        }

        if (editor.editor instanceof UITransformKeyframeFactory transformKeyframeFactory)
        {
            return transformKeyframeFactory.transform;
        }
        else if (editor.editor instanceof UIAnchorKeyframeFactory keyframeFactory)
        {
            return keyframeFactory.transform;
        }
        else if (editor.editor instanceof UIPoseKeyframeFactory keyframeFactory)
        {
            return keyframeFactory.poseEditor.transform;
        }
        else if (editor.editor instanceof UIPoseTransformKeyframeFactory keyframeFactory)
        {
            return keyframeFactory.transform;
        }

        return null;
    }

    public static boolean startFilmGizmo(UIFilmPanel panel, UIContext context, int stencilIndex, float gizmoTransition)
    {
        if (panel.isFlying())
        {
            return false;
        }

        UIPropTransform transform = getEditableTransform(panel.replayEditor.keyframeEditor);
        GizmoDrag drag = buildFilmGizmoDrag(
            panel,
            panel.getCamera(),
            panel.preview.getViewport(),
            transform,
            gizmoTransition
        );

        return Gizmo.INSTANCE.start(stencilIndex, context.mouseX, context.mouseY, transform, drag);
    }

    public static void configureFilmHotkeyDrag(UIFilmPanel panel, UIContext context)
    {
        UIPropTransform transform = getEditableTransform(panel.replayEditor.keyframeEditor);

        if (transform == null)
        {
            return;
        }

        transform.hotkeyDrag(() -> buildFilmGizmoDrag(
            panel,
            panel.getCamera(),
            panel.preview.getViewport(),
            transform,
            panel.replayEditor.getContext() == null ? 0F : panel.replayEditor.getContext().getTransition()
        ));

        /* World-space copy/paste only makes sense for an actor's bone in the scene, so the world
         * matrix provider is wired solely for the pose editor's transform (other tracks leave it off
         * and the world context actions stay hidden there). */
        boolean pose = panel.replayEditor.keyframeEditor.editor instanceof UIPoseKeyframeFactory;

        transform.worldTransform(pose ? new FilmBoneWorldProvider(panel) : null);
    }

    /**
     * Ray gizmo context for the film / replay viewport: same camera-origin and
     * axes as {@link GizmoDrag#fromRenderedGizmo}, plus numeric
     * {@link GizmoDrag#computeRotateAxes} / {@link GizmoDrag#computeTranslateJacobian}
     * driven by the composite bone matrix {@code target.mul(bone)} so replay
     * {@code bodyYaw}, anchor parents, and other film-only transforms match
     * {@link BaseFilmController#renderEntity}.
     */
    public static GizmoDrag buildFilmGizmoDrag(
        UIFilmPanel panel,
        Camera camera,
        Area viewport,
        UIPropTransform transform,
        float transition
    )
    {
        GizmoDrag drag = GizmoDrag.fromRenderedGizmo(camera, viewport);

        if (drag == null || transform == null || transform.getTransform() == null || panel == null)
        {
            return drag;
        }

        UIKeyframeEditor keyframeEditor = panel.replayEditor.keyframeEditor;

        if (keyframeEditor == null)
        {
            return drag;
        }

        Pair<String, TransformSpace> bone = keyframeEditor.getBone();
        Replay replay = panel.replayEditor.getReplay();
        IEntity entity = panel.getController().getCurrentEntity();

        if (bone == null || bone.a == null || replay == null || entity == null)
        {
            /* The anchor track has no model bone: its transform parents the whole
             * form, so sample the form's resolved anchor matrix instead. */
            if (keyframeEditor.isFormAnchorTrack() && replay != null && entity != null)
            {
                buildAnchorGizmoDrag(panel, camera, drag, transform, replay, entity, transition);
            }

            return drag;
        }

        Supplier<Matrix4f> matrixSampler = () ->
        {
            Form form = entity.getForm();
            float tick = panel.getCursor() + (panel.getRunner().isRunning() ? transition : 0F);

            if (form != null)
            {
                /* Force-apply the perturbed keyframe state to the entity's form
                 * so that FormUtilsClient's matrix cache updates for this sample. */
                AnimationEvaluator.evaluate(form, tick);
            }

            Matrix4f m = BaseFilmController.getGizmoBoneCompositeMatrix(
                panel.getController().getEntities(),
                entity,
                replay,
                camera.position.x,
                camera.position.y,
                camera.position.z,
                transition,
                bone.a,
                true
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
            AnimationEvaluator.evaluate(form, tick);
        }

        return drag;
    }

    /**
     * Numeric Jacobian / rotate-axes for the anchor gizmo: the sampler returns
     * the form's resolved anchor matrix ({@link BaseFilmController#getGizmoAnchorCompositeMatrix},
     * the same {@code target} the form renders with), so perturbing the keyframe's
     * {@code anchor.transform} reveals how it moves the form in world space —
     * exactly mirroring the bone path in {@link #buildFilmGizmoDrag}.
     */
    private static void buildAnchorGizmoDrag(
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
                AnimationEvaluator.evaluate(form, tick);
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
            AnimationEvaluator.evaluate(form, tick);
        }
    }

    /* Picking form and form properties */

    public static void pickForm(UIKeyframeEditor keyframeEditor, ICursor cursor, Form form, String bone)
    {
        pickForm(keyframeEditor, cursor, form, bone, false);
    }

    public static void pickForm(UIKeyframeEditor keyframeEditor, ICursor cursor, Form form, String bone, boolean insert)
    {
        if (form == null || keyframeEditor == null || bone.isEmpty())
        {
            return;
        }

        String path = FormUtils.getPath(form);
        String boneKey = boneSheetId(path, bone);

        if (!insert)
        {
            IUIKeyframeGraph graph = keyframeEditor.view.getGraph();
            Keyframe selected = graph.getSelected();
            UIKeyframeSheet currentSheet = selected != null ? graph.getSheet(selected) : null;
            StateProperties.ParsedPath currentPath = currentSheet != null && currentSheet.id != null ? StateProperties.parseBoneKey(currentSheet.id) : null;
            if (currentPath != null && !path.equals(currentPath.formPath()))
            {
                return;
            }
            if (isPoseSheet(currentSheet, path))
            {
                int tick = cursor.getCursor();
                Keyframe closest = getClosestKeyframe(currentSheet, tick);
                if (closest != null)
                {
                    if (currentSheet.selection.getSelected().size() <= 1)
                    {
                        forceSelectInSheet(graph, currentSheet, closest);
                    }
                    cursor.setCursor((int) closest.getTick());
                }
                updatePoseEditorBoneSelection(keyframeEditor, bone);
                return;
            }
        }

        if (insert)
        {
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

            pickProperty(keyframeEditor, cursor, bone, sheet, true);
            return;
        }

        UIKeyframeSheet sheet = resolveBoneSheet(keyframeEditor, boneKey, path);

        if (sheet != null)
        {
            pickProperty(keyframeEditor, cursor, bone, sheet, false);
        }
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

    private static void pickProperty(UIKeyframeEditor keyframeEditor, ICursor cursor, String bone, String key, boolean insert)
    {
        UIKeyframeSheet sheet = keyframeEditor.view.getGraph().getSheet(key);

        if (sheet != null)
        {
            pickProperty(keyframeEditor, cursor, bone, sheet, insert);
        }
    }

    private static void pickProperty(UIKeyframeEditor keyframeEditor, ICursor filmPanel, String bone, UIKeyframeSheet sheet, boolean insert)
    {
        IUIKeyframeGraph graph = keyframeEditor.view.getGraph();
        int tick = filmPanel.getCursor();

        if (insert)
        {
            Keyframe keyframe = graph.addKeyframe(sheet, tick, null);
            graph.selectKeyframe(keyframe);
            return;
        }

        Keyframe closest = getClosestKeyframe(sheet, tick);

        StateProperties.ParsedPath path = StateProperties.parseBoneKey(sheet.id);
        String boneForEditor = path != null ? path.name() : bone;

        if (closest != null)
        {
            if (sheet.selection.getSelected().size() <= 1)
            {
                forceSelectInSheet(graph, sheet, closest);
            }
            updatePoseEditorBoneSelection(keyframeEditor, boneForEditor);
            filmPanel.setCursor((int) closest.getTick());
        }
        else
        {
            updatePoseEditorBoneSelection(keyframeEditor, boneForEditor);
        }
    }

    private static Keyframe getClosestKeyframe(UIKeyframeSheet sheet, int tick)
    {
        KeyframeSegment segment = sheet.channel.find(tick);

        return segment != null ? segment.getClosest() : null;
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

        updatePoseEditorBoneSelection(keyframeEditor, bone);
    }

    private static boolean isPoseSheet(UIKeyframeSheet sheet, String formPath)
    {
        if (sheet == null || sheet.id == null)
        {
            return false;
        }

        String prefix = formPath.isEmpty() ? "" : formPath + FormUtils.PATH_SEPARATOR;

        /* The whole-pose track (animation states) is matched exactly so per-bone tracks ("pose/<bone>")
         * are excluded, while every overlay track - the default "pose_overlay" and the numbered ones
         * ("pose_overlay0", "pose_overlay1", ...) - is matched by prefix, consistent with FormUtils.isPoseProperty. */
        return sheet.id.equals(prefix + "pose") || sheet.id.startsWith(prefix + "pose_overlay");
    }

    private static void forceSelectInSheet(IUIKeyframeGraph graph, UIKeyframeSheet sheet, Keyframe keyframe)
    {
        /* World-pick must deterministically activate exactly clicked sheet/keyframe */
        graph.clearSelection();
        sheet.selection.add(keyframe);
        graph.pickKeyframe(keyframe);
    }

    private static void updatePoseEditorBoneSelection(UIKeyframeEditor keyframeEditor, String bone)
    {
        if (keyframeEditor.editor instanceof UIPoseKeyframeFactory poseFactory)
        {
            poseFactory.poseEditor.selectBone(bone);
        }
    }

    /* Converting Blockbench model keyframes to pose keyframes */

    /**
     * Bake a model animation into the pose tree's per-bone tracks: every
     * sampled tick inserts a keyframe on each visible bone's track.
     */
    public static void animationToBoneKeyframes(
        UIKeyframeEditor keyframeEditor,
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

        bones.removeIf((bone) -> PoseBones.isHidden(model.disabledBones, bone));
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
                KeyframeChannel<PoseTransform> track = (KeyframeChannel<PoseTransform>) (KeyframeChannel) modelForm.pose.getOrCreateBone(bone).createTrack();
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
            for (KeyframeChannel<MolangExpression> channel : value.channels)
            {
                for (Keyframe<MolangExpression> keyframe : channel.getKeyframes())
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

    public static void clearIKTracks(Replay replay, ModelForm modelForm)
    {
        if (replay == null || modelForm == null)
        {
            return;
        }

        BaseValue.edit(replay.form, (form) ->
        {
            for (ValueAnchor target : modelForm.ikTargets.getAnchors())
            {
                target.removeTrack();
            }

            for (ValueAnchor target : modelForm.poleTargets.getAnchors())
            {
                target.removeTrack();
            }
        });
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
                    if (PoseBones.isHidden(model.disabledBones, modelGroup))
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
                    if (PoseBones.isHidden(model.disabledBones, modelGroup))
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
