package mchorse.bbs_mod.ui.model_editor.animation;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.cubic.CubicModelAnimator;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.data.animation.Animation;
import mchorse.bbs_mod.cubic.data.animation.AnimationPart;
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
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.UIGizmoTransformEditor;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeEditor;
import mchorse.bbs_mod.ui.model_editor.IModelEditor;
import mchorse.bbs_mod.ui.model_editor.UIModelEditorPanel;
import mchorse.bbs_mod.ui.model_editor.UIModelEditorRenderer;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.MinecraftClient;
import org.joml.Vector3d;

import java.util.Map;
import java.util.function.Supplier;

/**
 * Animation mode's sidebar and viewport controls. The {@link UIAnimationList}
 * (the animation list plus its management operations) and the
 * {@link UIAnimationDopeSheet} (the full-width keyframe timeline below the
 * viewport) are extracted controllers; this editor owns the rest — the duration
 * field, the gizmo pose editor and the selected-keyframe value fields, plus
 * playback — and orchestrates the three as the selection changes (see
 * {@link #animationSelected()}). The viewport samples the selected animation at
 * the playhead each frame (see {@link #applyPlayback}).
 */
public class UIModelAnimationEditor extends UIScrollView implements IModelEditor
{
    /** Height fraction of the sidebar + viewport while the full-width dope sheet sits below them. */
    static final float ANIMATION_VIEWPORT_HEIGHT = 0.65F;

    /* package-visible so the extracted list and dope sheet controllers can reach
     * the shared panel (its animationChanged chokepoint and editor area) */
    final UIModelEditorPanel panel;

    /* The animation list (with its add/rename/dupe/remove) and the full-width dope
     * sheet along the bottom are extracted controllers; this editor owns the rest of
     * the sidebar (duration, pose and value fields) plus playback, and orchestrates
     * the three as the selection changes. */
    private final UIAnimationList list;
    private final UIAnimationDopeSheet dopeSheet;

    /* The play toggle is anchored to the viewport's bottom-left corner; it floats
     * over the shared viewport (it lives in the panel's editor area) but belongs to
     * animation mode, so this editor owns its state, visibility and layout. */
    private UIIcon playIcon;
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

    /* package-visible so the extracted controllers can read the open document */
    ModelEditorData data;
    private String selectedGroup = "";

    private boolean playing;
    private float tick;

    public UIModelAnimationEditor(UIModelEditorPanel panel)
    {
        super();

        this.panel = panel;

        this.column(UIConstants.MARGIN).vertical().stretch().scroll().padding(UIConstants.SCROLL_PADDING);
        this.scroll.cancelScrolling().opposite();

        this.list = new UIAnimationList(this);
        this.dopeSheet = new UIAnimationDopeSheet(this);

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

        this.add(UI.label(UIKeys.MODEL_EDITOR_ANIMATION_ANIMATIONS), this.list.getList());
        this.add(UI.label(UIKeys.MODEL_EDITOR_ANIMATION_DURATION).marginTop(UIConstants.MARGIN), this.duration);
        this.add(this.poseTransform, this.transformSection);

        this.createViewportControls();
        this.registerPlaybackKeys();

        /* hidden until animation mode is activated (see activate) */
        this.setVisible(false);
    }

    /**
     * Build the play toggle animation mode floats over the shared viewport
     * (bottom-left of the preview). It is added to the panel's editor area by the
     * panel (which orders the whole layer stack); this editor owns its state,
     * visibility and layout. The dope sheet is the other viewport control — see
     * {@link UIAnimationDopeSheet}.
     */
    private void createViewportControls()
    {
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
        this.dopeSheet.setVisible(true);
        this.playIcon.setVisible(true);

        /* rebuild the dope sheet so it matches the current bone hierarchy and
         * names — the model may have changed in model mode meanwhile */
        this.rebuildDopeSheet(this.getSelectedAnimation());
    }

    @Override
    public void deactivate()
    {
        this.setVisible(false);

        this.panel.getSidebar().h(1F);
        this.dopeSheet.setVisible(false);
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
        return this.dopeSheet.getEditor();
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
        this.dopeSheet.selectBoneKeyframes(bone);
    }

    /* Selection */

    public Animation getSelectedAnimation()
    {
        return this.list.getSelectedAnimation();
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

    /* UI state (for undo/redo focus restoration) */

    /** The selected animation's id, or null when none is selected. */
    public String getSelectedAnimationId()
    {
        Animation animation = this.getSelectedAnimation();

        return animation == null ? null : animation.id;
    }

    /** The posed group's id (empty when none). */
    public String getSelectedGroupId()
    {
        return this.selectedGroup;
    }

    /**
     * Restore the animation + posed-group selection after an undo/redo. Switching
     * to a different animation rebuilds the dope sheet (and resets the playhead);
     * re-selecting the same one keeps the playhead where it was.
     */
    public void restoreSelection(String animationId, String groupId)
    {
        String currentId = this.getSelectedAnimationId();

        if (animationId != null && !animationId.equals(currentId))
        {
            this.list.getList().setCurrent(animationId);
            this.animationSelected();
        }

        this.selectGroup(groupId);
    }

    /**
     * The dope sheet's keyframe selection changed: point the gizmo at the bone
     * that keyframe belongs to (so it edits that bone, not whichever was last
     * picked in the viewport), then mirror the keyframe into the value fields.
     */
    public void keyframeSelected()
    {
        Keyframe<?> keyframe = this.dopeSheet.getSelectedKeyframe();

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
     * Rebuild the sidebar after an animation undo/redo restored the animation
     * set: the list may have changed (add/remove/rename) and the keyframe
     * objects are new, so re-fill from the restored data while keeping the
     * playhead and playback state where they were.
     */
    public void refreshAfterUndo()
    {
        float tick = this.tick;
        boolean playing = this.playing;

        this.list.fill();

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

        Keyframe<?> keyframe = this.dopeSheet.getSelectedKeyframe();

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
        Keyframe<?> keyframe = this.dopeSheet.getSelectedKeyframe();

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
            this.rebuildDopeSheet(animation);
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
         * value, so the pose is preserved). Every written keyframe joins the
         * dope sheet selection (Blender-style — the existing selection stays),
         * which insertVector takes care of. */
        boolean changed = false;

        changed |= this.insertVector(part.translate, animation.parser, values, 0);
        changed |= this.insertVector(part.scale, animation.parser, values, 3);
        changed |= this.insertVector(part.rotate, animation.parser, values, 6);

        if (changed)
        {
            this.panel.animationChanged();
        }

        this.refreshValueEditor();
    }

    /**
     * Insert a vector keyframe at the playhead for the transform whose three
     * axes start at {@code offset} in the value array, if any of them changed
     * off the baseline. The written keyframe is added to the dope sheet
     * selection without clearing it. Returns whether a keyframe was written.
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

        int sizeBefore = channel.getKeyframes().size();
        int index = channel.insert(Math.round(this.tick), vector);

        this.dopeSheet.addEditedKeyframeToSelection(channel.get(index), channel.getKeyframes().size() != sizeBefore);

        for (int i = 0; i < 3; i++)
        {
            this.poseBaseline[offset + i] = values[offset + i];
        }

        return true;
    }

    /* Filling */

    public void fill(ModelEditorData data)
    {
        this.data = data;
        this.playing = false;
        this.tick = 0F;

        this.selectGroup("");
        this.list.fill();
    }

    /**
     * The selected animation changed (the list calls this on selection): reset
     * playback, re-sync the duration field, and refresh the pose, dope sheet and
     * value fields to the new selection.
     */
    void animationSelected()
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
        this.rebuildDopeSheet(animation);
        this.refreshValueEditor();
    }

    /** Rebuild the dope sheet for the given animation and enable playback iff one is selected. */
    private void rebuildDopeSheet(Animation animation)
    {
        this.playIcon.setEnabled(animation != null);
        this.dopeSheet.rebuild(animation);
    }
}