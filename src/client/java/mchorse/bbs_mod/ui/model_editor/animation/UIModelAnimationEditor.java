package mchorse.bbs_mod.ui.model_editor.animation;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.cubic.CubicModelAnimator;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.data.animation.Animation;
import mchorse.bbs_mod.cubic.data.animation.AnimationPart;
import mchorse.bbs_mod.cubic.data.animation.Animations;
import mchorse.bbs_mod.cubic.data.animation.MolangVector;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.editor.ModelEditorData;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.math.Constant;
import mchorse.bbs_mod.math.molang.MolangParser;
import mchorse.bbs_mod.math.molang.expressions.MolangValue;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.UIGizmoTransformEditor;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeEditor;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeGroup;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.graphs.UIKeyframeDopeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIStringList;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIPromptOverlayPanel;
import mchorse.bbs_mod.ui.model_editor.IModelEditor;
import mchorse.bbs_mod.ui.model_editor.UIModelEditorPanel;
import mchorse.bbs_mod.ui.model_editor.UIModelEditorRenderer;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.KeyframeSegment;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.MinecraftClient;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Animation mode's sidebar: the model's animation list with its management
 * operations, the selected animation's duration and playback controls. The
 * viewport samples the selected animation at the playhead each frame (see
 * {@link #applyPlayback}); the dope sheet below the viewport edits its
 * keyframes.
 */
public class UIModelAnimationEditor extends UIScrollView implements IModelEditor
{
    /** Height fraction of the sidebar + viewport while the full-width dope sheet sits below them. */
    private static final float ANIMATION_VIEWPORT_HEIGHT = 0.65F;

    /** Track colors for the dope sheet's translate/scale/rotate channels. */
    private static final int[] CHANNEL_COLORS = {0xFF5555, 0x55FF55, 0x5599FF};

    private final UIModelEditorPanel panel;

    /* The dope sheet spans the full editor width along the bottom; the play toggle
     * is anchored to the viewport's bottom-left corner. Both float over the shared
     * viewport (they live in the panel's editor area) but belong to animation mode —
     * this editor owns their state, visibility and layout. */
    private UIKeyframeEditor keyframeEditor;
    private UIIcon playIcon;

    private UIStringList animations;
    private UITrackpad duration;

    /* The inline value fields live in one collapsible section whose title
     * names what is being edited (see {@link #refreshValueEditor}). */
    private UISection transformSection;

    /* The animated pose editor works on a proxy transform in channel space
     * (offsets from the bind pose, radians rotation); edits insert keyframes
     * at the playhead for the components that changed vs the baseline. It is
     * the bare gizmo controller (no trackpad widget) — the bone is posed only
     * through the viewport gizmo, and keyframe values are edited in the dope
     * sheet below. */
    private UIGizmoTransformEditor poseTransform;
    private final Transform poseProxy = new Transform();
    private final float[] poseBaseline = new float[9];

    /* One set of three MoLang fields (x/y/z) that mirrors the keyframe currently
     * selected in the dope sheet: it shows that keyframe's value and edits write
     * straight back to it. It is disabled while nothing is selected. */
    private UIMolangVectorEditor valueEditor;

    private ModelEditorData data;
    private String selectedGroup = "";

    private boolean playing;
    private float tick;

    public UIModelAnimationEditor(UIModelEditorPanel panel)
    {
        super();

        this.panel = panel;

        this.column(UIConstants.MARGIN).vertical().stretch().scroll().padding(UIConstants.SCROLL_PADDING);
        this.scroll.cancelScrolling().opposite();

        this.animations = new UIStringList((list) -> this.pickAnimation());
        this.animations.background().h(UIStringList.DEFAULT_HEIGHT * 8);
        this.animations.context((menu) ->
        {
            menu.action(Icons.ADD, UIKeys.MODEL_EDITOR_ANIMATION_ADD, () -> this.addAnimation());

            Animation animation = this.getSelectedAnimation();

            if (animation != null)
            {
                menu.action(Icons.EDIT, UIKeys.MODEL_EDITOR_ANIMATION_RENAME, () -> this.renameAnimation(animation));
                menu.action(Icons.DUPE, UIKeys.MODEL_EDITOR_ANIMATION_DUPE, () -> this.dupeAnimation(animation));
                menu.action(Icons.REMOVE, UIKeys.MODEL_EDITOR_ANIMATION_REMOVE, () ->
                {
                    this.animations().animations.remove(animation.id);
                    this.panel.animationChanged();
                    this.fillAnimations();
                });
            }
        });

        this.duration = new UITrackpad((v) ->
        {
            Animation animation = this.getSelectedAnimation();

            if (animation != null)
            {
                animation.setLength(v);
                this.panel.animationChanged();
            }
        });
        this.duration.limit(0D).increment(0.05D);

        /* No trackpad UI — the bone is posed through the viewport gizmo only.
         * The controller still lives in the tree (invisible) so it ticks the
         * drag, receives G/S/R + numeric keys and hosts the accept/reject
         * overlay. Always-on gate: animation mode has no competing controller. */
        this.poseTransform = this.panel.renderer.createGizmoController(() -> true, this::poseChanged);

        this.valueEditor = new UIMolangVectorEditor(false, this::editSelectedKeyframe);

        /* The value fields sit in a section titled with what is being edited;
         * the invisible pose controller lives just above it in the tree. */
        this.transformSection = new UISection(UIKeys.MODEL_EDITOR_ANIMATION_NO_BONE);
        this.transformSection.rememberAs("model_editor_animation_transform");
        this.transformSection.fields.add(this.valueEditor);

        this.add(UI.label(UIKeys.MODEL_EDITOR_ANIMATION_ANIMATIONS), this.animations);
        this.add(UI.label(UIKeys.MODEL_EDITOR_ANIMATION_DURATION).marginTop(UIConstants.MARGIN), this.duration);
        this.add(this.poseTransform, this.transformSection);

        this.createViewportControls();
        this.registerPlaybackKeys();

        /* hidden until animation mode is activated (see activate) */
        this.setVisible(false);
    }

    /**
     * Build the controls animation mode floats over the shared viewport: the
     * full-width dope sheet along the bottom and the play toggle over the preview.
     * They are added to the panel's editor area by the panel (which orders the
     * whole layer stack); this editor owns their state, visibility and layout.
     */
    private void createViewportControls()
    {
        this.keyframeEditor = new UIKeyframeEditor((consumer) -> new UIModelEditorKeyframes(this, consumer));
        this.keyframeEditor.relative(this.panel.getEditorArea()).x(0F).y(ANIMATION_VIEWPORT_HEIGHT).w(1F).h(1F - ANIMATION_VIEWPORT_HEIGHT);
        this.keyframeEditor.view.duration(() ->
        {
            Animation animation = this.getSelectedAnimation();

            return animation == null ? 0 : animation.getLengthInTicks();
        });
        this.keyframeEditor.setVisible(false);

        this.playIcon = new UIIcon(() -> this.isPlaying() ? Icons.PAUSE : Icons.PLAY, (b) -> this.togglePlaying());
        this.playIcon.tooltip(UIKeys.CAMERA_EDITOR_KEYS_EDITOR_PLAUSE, Direction.RIGHT);
        this.playIcon.relative(this.panel.renderer).x(6).y(1F, -6).anchor(0F, 1F);
        this.playIcon.setVisible(false);
    }

    /**
     * Playhead keybinds (mirroring the film/audio editors): space toggles
     * playback, the arrows step the playhead (±1 tick, or ±editorJump). Registered
     * on this editor, which is only visible — so only dispatched keys — in
     * animation mode; the guard just needs a selected animation.
     */
    private void registerPlaybackKeys()
    {
        Supplier<Boolean> active = () -> this.getSelectedAnimation() != null;
        IKey category = UIKeys.MODEL_EDITOR_TITLE;

        this.keys().register(Keys.PLAUSE, this::togglePlaying).active(active).category(category);
        this.keys().register(Keys.NEXT, () -> this.setTick(this.getTick() + 1)).active(active).category(category);
        this.keys().register(Keys.PREV, () -> this.setTick(this.getTick() - 1)).active(active).category(category);
        this.keys().register(Keys.JUMP_FORWARD, () -> this.setTick(this.getTick() + BBSSettings.editorJump.get())).active(active).category(category);
        this.keys().register(Keys.JUMP_BACKWARD, () -> this.setTick(this.getTick() - BBSSettings.editorJump.get())).active(active).category(category);
    }

    /* Mode lifecycle */

    @Override
    public void activate()
    {
        this.setVisible(true);

        /* animation edits an offset applied onto current via translateGroup, which
         * negates X — so the gizmo runs in channel space; the viewport samples the
         * playing animation at the playhead each frame */
        UIModelEditorRenderer renderer = this.panel.renderer;

        renderer.setupGizmo(() -> this.data != null, this::getSelectedGroup, this::getPoseTransform, this::pickViewportBone, () -> true);
        renderer.setPosePreparer(this::applyPlayback);

        /* the dope sheet takes the full-width bottom, so the sidebar (and the
         * viewport that follows its height) shrink to sit above it */
        this.panel.getSidebar().h(ANIMATION_VIEWPORT_HEIGHT);
        this.keyframeEditor.setVisible(true);
        this.playIcon.setVisible(true);

        /* rebuild the dope sheet so it matches the current bone hierarchy and
         * names — the model may have changed in model mode meanwhile */
        this.animationPicked(this.getSelectedAnimation());
    }

    @Override
    public void deactivate()
    {
        this.setVisible(false);

        this.panel.getSidebar().h(1F);
        this.keyframeEditor.setVisible(false);
        this.playIcon.setVisible(false);
        this.stop();
    }

    @Override
    public void tick()
    {
        this.updatePlayback();
    }

    public UIKeyframeEditor getKeyframeEditor()
    {
        return this.keyframeEditor;
    }

    public UIIcon getPlayIcon()
    {
        return this.playIcon;
    }

    public UIGizmoTransformEditor getPoseTransform()
    {
        return this.poseTransform;
    }

    /**
     * A bone was clicked in the animation viewport: pose it with the gizmo and
     * select, in the dope sheet, the keyframe nearest the playhead on the bone's
     * closest transform track.
     */
    private void pickViewportBone(String bone)
    {
        this.selectGroup(bone);
        this.selectBoneKeyframes(bone);
    }

    /* Selection */

    private Animations animations()
    {
        return this.data.getModelInstance().getAnimations();
    }

    public Animation getSelectedAnimation()
    {
        if (this.data == null)
        {
            return null;
        }

        String current = this.animations.getCurrentFirst();

        return current == null ? null : this.animations().get(current);
    }

    /**
     * The group the animation gizmo poses (picked by clicking a bone in the
     * viewport, or by selecting its track in the dope sheet).
     */
    public ModelGroup getSelectedGroup()
    {
        ModelInstance instance = this.data == null ? null : this.data.getModelInstance();

        if (instance != null && instance.getModel() instanceof Model model)
        {
            return model.getGroup(this.selectedGroup);
        }

        return null;
    }

    public void selectGroup(String id)
    {
        this.selectedGroup = id == null ? "" : id;

        this.refreshPose();
        this.refreshValueEditor();
    }

    /**
     * The dope sheet's keyframe selection changed: point the gizmo at the bone
     * that keyframe belongs to (so it edits that bone, not whichever was last
     * picked in the viewport), then mirror the keyframe into the value fields.
     */
    public void keyframeSelected()
    {
        Keyframe<?> keyframe = this.getSelectedKeyframe();

        if (keyframe != null && keyframe.getParent() instanceof KeyframeChannel)
        {
            String bone = this.boneOf((KeyframeChannel<?>) keyframe.getParent());

            if (bone != null && !bone.equals(this.selectedGroup))
            {
                /* selectGroup refreshes the pose + value fields for us */
                this.selectGroup(bone);

                return;
            }
        }

        this.refreshValueEditor();
    }

    /**
     * A keyframe was edited in the dope sheet: flag unsaved changes, re-sample
     * the pose editor (the viewport samples live anyway) and re-show the
     * selected keyframe's value.
     */
    public void keyframesChanged()
    {
        this.panel.animationChanged();
        this.refreshPose();
        this.refreshValueEditor();
    }

    /**
     * Route every edit on a dope sheet channel — adding, removing, dragging,
     * pasting and the bulk operations — through {@link #keyframesChanged()} so it
     * marks the document dirty and lands in the undo history. Unlike the film
     * editor, these channels aren't backed by a form property, so the timeline's
     * own callback ({@code triggerChange}, which only fires while dragging) would
     * be the sole hook; instead we listen on the channel itself, which announces
     * every mutation through the value tree (its {@code insert}/{@code remove}/
     * {@code postNotify} calls). Callbacks are reset first so re-entering the tab
     * or switching animations doesn't stack duplicate listeners on a channel that
     * survives the rebuild.
     */
    private void listenToChannel(KeyframeChannel<MolangVector> channel)
    {
        channel.resetCallbacks();
        channel.postCallback((value, flag) -> this.keyframesChanged());
    }

    /**
     * Rebuild the sidebar after an animation undo/redo restored the animation
     * set: the list may have changed (add/remove/rename) and the keyframe
     * objects are new, so re-fill from the restored data while keeping the
     * playhead and playback state where they were.
     */
    public void refreshAfterUndo()
    {
        float tick = this.tick;
        boolean playing = this.playing;

        this.fillAnimations();

        this.tick = tick;
        this.playing = playing;
        this.refreshPose();
        this.refreshValueEditor();
    }

    /* Playback */

    public boolean isPlaying()
    {
        return this.playing;
    }

    public void togglePlaying()
    {
        this.playing = !this.playing;
    }

    public void stop()
    {
        this.playing = false;
    }

    public float getTick()
    {
        return this.tick;
    }

    public void setTick(float tick)
    {
        Animation animation = this.getSelectedAnimation();
        int length = animation == null ? 0 : animation.getLengthInTicks();

        /* a zero-length animation is the "infinite" case — no upper bound to clamp to */
        this.tick = length > 0 ? MathUtils.clamp(tick, 0F, length) : Math.max(0F, tick);

        if (!this.playing)
        {
            this.refreshPose();
        }
    }

    /**
     * Advance the playhead once per game tick while playing (called from the
     * panel's update).
     */
    public void updatePlayback()
    {
        Animation animation = this.getSelectedAnimation();

        if (!this.playing || animation == null)
        {
            return;
        }

        int length = animation.getLengthInTicks();

        this.tick += 1F;

        /* Playback always loops. A positive length wraps back to the start; a
         * zero length has no end to wrap at, so the playhead just runs on
         * forever (infinite loop, for procedural/expression-driven animations). */
        if (length > 0 && this.tick > length)
        {
            this.tick = 0F;
        }
    }

    /**
     * Pose the working copy at the playhead (called by the viewport each
     * frame, after the bind pose reset).
     */
    public void applyPlayback(ModelInstance instance)
    {
        Animation animation = this.getSelectedAnimation();

        if (animation == null)
        {
            return;
        }

        float transition = this.playing ? MinecraftClient.getInstance().getTickDelta() : 0F;

        instance.getModel().apply(this.panel.renderer.getEntity(), animation, this.tick + transition, 1F, transition, false);
    }

    /* Posing at the playhead */

    /**
     * Re-sample the animated pose at the playhead into the pose editor's
     * proxy and remember it as the keyframing baseline. Skipped mid-edit so
     * a gizmo drag isn't reset under the user's cursor.
     */
    private void refreshPose()
    {
        Animation animation = this.getSelectedAnimation();
        ModelGroup group = this.getSelectedGroup();

        if (this.poseTransform.isEditing())
        {
            return;
        }

        if (animation == null || group == null)
        {
            this.poseTransform.setTransform(null);

            return;
        }

        float[] values = this.sampleChannels(animation.parts.get(group.id));

        System.arraycopy(values, 0, this.poseBaseline, 0, values.length);

        /* The proxy holds the FULL applied pose (bind + channel), not the raw
         * channel offset — so it lives in the same posed frame that
         * buildGizmoDrag samples (perturbing group.initial with the animation
         * re-applied). This is what keeps the translate Jacobian and rotation
         * axes consistent, exactly as model mode's proxy tracks group.initial.
         * Rotation x/y apply negated (see CubicModelAnimator), so the applied
         * value is -channel + initial. poseChanged extracts the channel back. */
        Transform initial = group.initial;

        this.poseProxy.translate.set(
            values[0] + initial.translate.x,
            values[1] + initial.translate.y,
            values[2] + initial.translate.z
        );
        this.poseProxy.scale.set(values[3], values[4], values[5]);
        this.poseProxy.rotate.set(
            MathUtils.toRad(-values[6] + initial.rotate.x),
            MathUtils.toRad(-values[7] + initial.rotate.y),
            MathUtils.toRad(values[8] + initial.rotate.z)
        );
        this.poseTransform.setTransform(this.poseProxy);
    }

    /* Editing the selected keyframe's value */

    /**
     * Mirror the dope sheet's currently selected keyframe into the value fields:
     * show its value, switch the fields to degrees for a rotation track, and
     * title the section with the bone and channel being edited. With nothing
     * selected the fields are disabled and the section falls back to the bone.
     */
    private void refreshValueEditor()
    {
        /* The dope sheet consumes clicks that change the selection, so a focused
         * value field never gets a click to unfocus it. Drop that focus here (on
         * every re-point) or the field freezes and its stale value would later
         * commit onto the wrong keyframe. Discards any half-typed edit. */
        UIContext context = this.getContext();

        if (context != null)
        {
            this.valueEditor.blur(context);
        }

        Keyframe<?> keyframe = this.getSelectedKeyframe();

        if (keyframe == null || !(keyframe.getValue() instanceof MolangVector vector))
        {
            this.valueEditor.setEnabled(false);
            this.transformSection.title(this.selectedGroup.isEmpty() ? UIKeys.MODEL_EDITOR_ANIMATION_NO_BONE : IKey.raw(this.selectedGroup));

            return;
        }

        KeyframeChannel<?> channel = (KeyframeChannel<?>) keyframe.getParent();
        String id = channel == null ? "" : channel.getId();

        this.valueEditor.setEnabled(true);
        this.valueEditor.setDegrees(id.equals("rotate"));
        this.valueEditor.display(vector);
        this.transformSection.title(this.selectionTitle(channel, id));
    }

    /**
     * The keyframe currently selected in the dope sheet, if any (a
     * {@link MolangVector} keyframe on one of this model's animation tracks).
     */
    private Keyframe<?> getSelectedKeyframe()
    {
        return this.keyframeEditor.view.getGraph().getSelected();
    }

    /**
     * A section title naming what the value fields edit: the owning bone and
     * the transform channel (e.g. {@code head · Rotate}).
     */
    private IKey selectionTitle(KeyframeChannel<?> channel, String id)
    {
        String bone = this.boneOf(channel);
        String name = this.channelName(id);

        return IKey.raw(bone == null ? name : bone + " · " + name);
    }

    /** Which bone's animation part owns the given channel, or null. */
    private String boneOf(KeyframeChannel<?> channel)
    {
        Animation animation = this.getSelectedAnimation();

        if (animation != null)
        {
            for (Map.Entry<String, AnimationPart> entry : animation.parts.entrySet())
            {
                AnimationPart part = entry.getValue();

                if (part.translate == channel || part.scale == channel || part.rotate == channel)
                {
                    return entry.getKey();
                }
            }
        }

        return null;
    }

    /** A friendly name for a transform channel. */
    private String channelName(String id)
    {
        return switch (id)
        {
            case "translate" -> UIKeys.TRANSFORMS_TRANSLATE.get();
            case "scale" -> UIKeys.TRANSFORMS_SCALE.get();
            case "rotate" -> UIKeys.TRANSFORMS_ROTATE.get();
            default -> id;
        };
    }

    /**
     * A value field was edited: write the whole vector straight back into the
     * selected keyframe, flag unsaved changes and re-sample the pose so the
     * gizmo follows.
     */
    @SuppressWarnings("unchecked")
    private void editSelectedKeyframe(MolangVector vector)
    {
        Keyframe<?> keyframe = this.getSelectedKeyframe();

        if (keyframe == null || !(keyframe.getValue() instanceof MolangVector))
        {
            return;
        }

        ((Keyframe<MolangVector>) keyframe).setValue(vector);
        this.panel.animationChanged();
        this.refreshPose();
    }

    /**
     * The pose values in channel space at the playhead, in the channel list's
     * order (x y z, sx sy sz, rx ry rz). A group without tracks sits at the
     * channel defaults (zero offsets, scale one).
     */
    private float[] sampleChannels(AnimationPart part)
    {
        float[] values = {0F, 0F, 0F, 1F, 1F, 1F, 0F, 0F, 0F};

        if (part != null)
        {
            Vector3d vector = new Vector3d();

            CubicModelAnimator.interpolateVector(vector, part.translate, this.tick, 0D);
            values[0] = (float) vector.x;
            values[1] = (float) vector.y;
            values[2] = (float) vector.z;

            CubicModelAnimator.interpolateVector(vector, part.scale, this.tick, 1D);
            values[3] = (float) vector.x;
            values[4] = (float) vector.y;
            values[5] = (float) vector.z;

            CubicModelAnimator.interpolateVector(vector, part.rotate, this.tick, 0D);
            values[6] = (float) vector.x;
            values[7] = (float) vector.y;
            values[8] = (float) vector.z;
        }

        return values;
    }

    /**
     * A pose edit came in (gizmo drag, hotkey op or numeric input): insert
     * keyframes at the playhead for every channel that moved off the
     * baseline, creating the group's animation part on first touch.
     */
    private void poseChanged()
    {
        Animation animation = this.getSelectedAnimation();
        ModelGroup group = this.getSelectedGroup();

        if (animation == null || group == null)
        {
            return;
        }

        AnimationPart part = animation.parts.get(group.id);

        if (part == null)
        {
            part = new AnimationPart(animation.parser);
            animation.parts.put(group.id, part);
            this.animationPicked(animation);
        }

        /* The proxy carries the full applied pose; strip the bind pose back out
         * to recover the channel offsets (mirror of refreshPose). */
        Transform initial = group.initial;

        float[] values = new float[9];

        values[0] = this.poseProxy.translate.x - initial.translate.x;
        values[1] = this.poseProxy.translate.y - initial.translate.y;
        values[2] = this.poseProxy.translate.z - initial.translate.z;
        values[3] = this.poseProxy.scale.x;
        values[4] = this.poseProxy.scale.y;
        values[5] = this.poseProxy.scale.z;
        values[6] = initial.rotate.x - MathUtils.toDeg(this.poseProxy.rotate.x);
        values[7] = initial.rotate.y - MathUtils.toDeg(this.poseProxy.rotate.y);
        values[8] = MathUtils.toDeg(this.poseProxy.rotate.z) - initial.rotate.z;

        /* One vector keyframe per transform, inserted only when any of its
         * three axes moved off the baseline (the others keep their sampled
         * value, so the pose is preserved). A gizmo gesture only ever touches
         * one transform, so the last channel that changed is the one the user
         * is editing — select its keyframe. */
        String changedChannel = null;

        if (this.insertVector(part.translate, animation.parser, values, 0)) changedChannel = "translate";
        if (this.insertVector(part.scale, animation.parser, values, 3)) changedChannel = "scale";
        if (this.insertVector(part.rotate, animation.parser, values, 6)) changedChannel = "rotate";

        if (changedChannel != null)
        {
            this.panel.animationChanged();
            this.selectChannelKeyframe(group.id, changedChannel, Math.round(this.tick));
        }

        this.refreshValueEditor();
    }

    /**
     * Insert a vector keyframe at the playhead for the transform whose three
     * axes start at {@code offset} in the value array, if any of them changed
     * off the baseline. Returns whether a keyframe was written.
     */
    private boolean insertVector(KeyframeChannel<MolangVector> channel, MolangParser parser, float[] values, int offset)
    {
        boolean changed = false;

        for (int i = 0; i < 3; i++)
        {
            if (Math.abs(values[offset + i] - this.poseBaseline[offset + i]) > 0.0001F)
            {
                changed = true;
            }
        }

        if (!changed)
        {
            return false;
        }

        MolangVector vector = new MolangVector(
            new MolangValue(parser, new Constant(values[offset])),
            new MolangValue(parser, new Constant(values[offset + 1])),
            new MolangValue(parser, new Constant(values[offset + 2]))
        );

        channel.insert(Math.round(this.tick), vector);

        for (int i = 0; i < 3; i++)
        {
            this.poseBaseline[offset + i] = values[offset + i];
        }

        return true;
    }

    /* Animation management */

    private void addAnimation()
    {
        this.prompt(UIKeys.MODEL_EDITOR_ANIMATION_ADD, (name) ->
        {
            Animation animation = new Animation(name, BBSModClient.getModels().parser);

            animation.setLength(1D);
            this.animations().add(animation);
            this.panel.animationChanged();
            this.fillAnimations();
            this.animations.setCurrentScroll(name);
            this.pickAnimation();
        });
    }

    private void renameAnimation(Animation animation)
    {
        this.prompt(UIKeys.MODEL_EDITOR_ANIMATION_RENAME, (name) ->
        {
            /* animation ids are final, so renaming re-wraps the same parts */
            Animation renamed = new Animation(name, animation.parser);

            renamed.parts = animation.parts;
            renamed.setLength(animation.getLength());

            this.animations().animations.remove(animation.id);
            this.animations().add(renamed);
            this.panel.animationChanged();
            this.fillAnimations();
            this.animations.setCurrentScroll(name);
            this.pickAnimation();
        });
    }

    private void dupeAnimation(Animation animation)
    {
        this.prompt(UIKeys.MODEL_EDITOR_ANIMATION_DUPE, (name) ->
        {
            /* serialization round trip = deep copy */
            Animation copy = new Animation(name, animation.parser);

            copy.fromData(animation.toData());
            this.animations().add(copy);
            this.panel.animationChanged();
            this.fillAnimations();
            this.animations.setCurrentScroll(name);
            this.pickAnimation();
        });
    }

    /**
     * Ask for a NEW animation name; empty, whitespace-only and taken names
     * are silently rejected.
     */
    private void prompt(IKey title, Consumer<String> callback)
    {
        UIPromptOverlayPanel panel = new UIPromptOverlayPanel(title, UIKeys.MODEL_EDITOR_MODEL_NAME_PROMPT, (name) ->
        {
            String trimmed = name.trim();

            if (this.data != null && !trimmed.isEmpty() && this.animations().get(trimmed) == null)
            {
                callback.accept(trimmed);
            }
        });

        UIOverlay.addOverlay(this.getContext(), panel);
    }

    /* Filling */

    public void fill(ModelEditorData data)
    {
        this.data = data;
        this.playing = false;
        this.tick = 0F;

        this.selectGroup("");
        this.fillAnimations();
    }

    private void fillAnimations()
    {
        String selected = this.animations.getCurrentFirst();

        this.animations.clear();

        if (this.data != null)
        {
            List<String> names = new ArrayList<>();

            for (Animation animation : this.animations().getAll())
            {
                names.add(animation.id);
            }

            names.sort(String.CASE_INSENSITIVE_ORDER);
            this.animations.add(names);

            if (selected != null && names.contains(selected))
            {
                this.animations.setCurrent(selected);
            }
            else if (!names.isEmpty())
            {
                /* default the selection to "idle" (the conventional resting
                 * animation), else the first one, so entering the tab lands
                 * on something editable */
                this.animations.setCurrent(this.defaultAnimation(names));
            }
        }

        this.pickAnimation();
    }

    /**
     * The animation to select when none was previously chosen: the one named
     * "idle" (case-insensitive), otherwise the first in the list.
     */
    private String defaultAnimation(List<String> names)
    {
        for (String name : names)
        {
            if (name.equalsIgnoreCase("idle"))
            {
                return name;
            }
        }

        return names.get(0);
    }

    private void pickAnimation()
    {
        Animation animation = this.getSelectedAnimation();

        this.playing = false;
        this.tick = 0F;
        this.duration.setEnabled(animation != null);

        if (animation != null)
        {
            this.duration.setValue(animation.getLength());
        }

        this.refreshPose();
        this.animationPicked(animation);
        this.refreshValueEditor();
    }

    /* Dope sheet */

    /**
     * The selected animation changed (or its parts did) — rebuild the dope sheet:
     * one collapsible group per animated bone with its three transform channels
     * (translate, scale, rotate).
     */
    private void animationPicked(Animation animation)
    {
        UIKeyframes view = this.keyframeEditor.view;

        view.removeAllSheets();

        this.playIcon.setEnabled(animation != null);

        if (animation != null && this.data != null && this.data.getModelInstance().getModel() instanceof Model model)
        {
            for (String key : model.getGroupKeysInHierarchyOrder())
            {
                AnimationPart part = animation.parts.get(key);

                /* every bone gets a track by default, so the whole rig shows in
                 * the dope sheet; empty parts are skipped on save */
                if (part == null)
                {
                    part = new AnimationPart(animation.parser);
                    animation.parts.put(key, part);
                }

                UIKeyframeGroup group = new UIKeyframeGroup(IKey.raw(key), Colors.WHITE);

                group.rememberAs("model_editor_animation_" + key);

                for (int i = 0; i < part.channels.size(); i++)
                {
                    KeyframeChannel<MolangVector> channel = part.channels.get(i);

                    this.listenToChannel(channel);
                    group.add(new UIKeyframeSheet(key + "/" + channel.getId(), this.channelLabel(channel.getId()), CHANNEL_COLORS[i % CHANNEL_COLORS.length], false, channel, null));
                }

                view.addElement(group);
            }
        }

        view.resetView();
    }

    /** A friendly label for a transform channel's dope sheet track. */
    private IKey channelLabel(String id)
    {
        return switch (id)
        {
            case "translate" -> UIKeys.TRANSFORMS_TRANSLATE;
            case "scale" -> UIKeys.TRANSFORMS_SCALE;
            case "rotate" -> UIKeys.TRANSFORMS_ROTATE;
            default -> IKey.raw(id);
        };
    }

    /**
     * Clicking a bone in the animation viewport selects, in the dope sheet, the
     * single keyframe nearest the playhead across all of the bone's transform
     * tracks (translate, scale or rotate — whichever has the closest one).
     */
    private void selectBoneKeyframes(String bone)
    {
        if (bone == null || bone.isEmpty())
        {
            return;
        }

        UIKeyframeDopeSheet dope = this.keyframeEditor.view.getDopeSheet();
        int tick = Math.round(this.getTick());

        UIKeyframeSheet bestSheet = null;
        Keyframe best = null;
        float bestDistance = Float.MAX_VALUE;

        for (UIKeyframeSheet sheet : dope.getSheets())
        {
            if (sheet.id == null || !this.sheetBone(sheet).equals(bone))
            {
                continue;
            }

            /* findSegment already returns a fully set-up segment */
            KeyframeSegment segment = sheet.channel.findSegment(tick);
            Keyframe closest = segment == null ? null : segment.getClosest();

            if (closest != null)
            {
                float distance = Math.abs(closest.getTick() - tick);

                if (distance < bestDistance)
                {
                    bestDistance = distance;
                    best = closest;
                    bestSheet = sheet;
                }
            }
        }

        this.selectSingleKeyframe(dope, bestSheet, best);
    }

    /**
     * Posing a bone with the gizmo selects, in the dope sheet, the keyframe it
     * just wrote on the matching channel ({@code translate}/{@code scale}/{@code
     * rotate}), so the value fields track the transform being edited.
     */
    private void selectChannelKeyframe(String bone, String channelId, int tick)
    {
        UIKeyframeDopeSheet dope = this.keyframeEditor.view.getDopeSheet();
        UIKeyframeSheet sheet = dope.getSheet(bone + "/" + channelId);
        Keyframe keyframe = null;

        if (sheet != null)
        {
            /* findSegment already returns a fully set-up segment */
            KeyframeSegment segment = sheet.channel.findSegment(tick);

            keyframe = segment == null ? null : segment.getClosest();
        }

        this.selectSingleKeyframe(dope, sheet, keyframe);
    }

    /** The bone id a dope sheet track belongs to (its id is {@code bone/channel}). */
    private String sheetBone(UIKeyframeSheet sheet)
    {
        int slash = sheet.id.lastIndexOf('/');

        return slash >= 0 ? sheet.id.substring(0, slash) : sheet.id;
    }

    /** Replace the dope sheet's selection with a single keyframe (or clear it if none). */
    private void selectSingleKeyframe(UIKeyframeDopeSheet dope, UIKeyframeSheet sheet, Keyframe keyframe)
    {
        dope.clearSelection();

        if (sheet != null && keyframe != null)
        {
            sheet.selection.add(keyframe);
            dope.reveal(sheet);
        }

        dope.pickSelected();
    }
}