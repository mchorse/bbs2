package mchorse.bbs_mod.ui.model_editor;

import mchorse.bbs_mod.BBSModClient;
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
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.UIGizmoTransformEditor;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIStringList;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIPromptOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.MinecraftClient;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Animation mode's sidebar: the model's animation list with its management
 * operations, the selected animation's duration and playback controls. The
 * viewport samples the selected animation at the playhead each frame (see
 * {@link #applyPlayback}); the dope sheet below the viewport edits its
 * keyframes.
 */
public class UIModelAnimationEditor extends UIScrollView
{
    private final UIModelEditorPanel panel;

    private UIStringList animations;
    private UITrackpad duration;
    private UIIcon play;
    private UIToggle loop;
    private UILabel bone;
    private UIButton addTracks;

    /* The animated pose editor works on a proxy transform in channel space
     * (offsets from the bind pose, radians rotation); edits insert keyframes
     * at the playhead for the components that changed vs the baseline. It is
     * the bare gizmo controller (no trackpad widget) — the bone is posed only
     * through the viewport gizmo, and keyframe values are edited in the dope
     * sheet below. */
    private UIGizmoTransformEditor poseTransform;
    private final Transform poseProxy = new Transform();
    private final float[] poseBaseline = new float[9];

    /* Inline MoLang fields for the selected bone's three channels: they reflect
     * the value sampled at the playhead and, on edit, key it there (mirroring
     * the gizmo posing path). */
    private UIMolangVectorEditor translateEditor;
    private UIMolangVectorEditor scaleEditor;
    private UIMolangVectorEditor rotateEditor;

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
                    this.panel.markDirty();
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
                this.panel.markDirty();
            }
        });
        this.duration.limit(0D).increment(0.05D);

        this.play = new UIIcon(() -> this.playing ? Icons.PAUSE : Icons.PLAY, (b) -> this.togglePlaying());
        this.loop = new UIToggle(UIKeys.MODEL_EDITOR_ANIMATION_LOOP, (b) -> {});
        this.loop.setValue(true);

        this.bone = UI.label(UIKeys.MODEL_EDITOR_ANIMATION_NO_BONE);
        this.addTracks = new UIButton(UIKeys.MODEL_EDITOR_ANIMATION_ADD_TRACKS, (b) -> this.addTracksForSelected());

        /* No trackpad UI — the bone is posed through the viewport gizmo only.
         * The controller still lives in the tree (invisible) so it ticks the
         * drag, receives G/S/R + numeric keys and hosts the accept/reject
         * overlay. */
        this.poseTransform = new UIGizmoTransformEditor();
        this.poseTransform.enableHotkeys();
        this.poseTransform.callbacks(() -> {}, this::poseChanged);
        this.poseTransform.hotkeyDrag(() -> this.panel.renderer.buildGizmoDrag());

        this.translateEditor = new UIMolangVectorEditor(false, (v) -> this.editVector(0, v));
        this.scaleEditor = new UIMolangVectorEditor(false, (v) -> this.editVector(1, v));
        this.rotateEditor = new UIMolangVectorEditor(true, (v) -> this.editVector(2, v));

        this.add(UI.label(UIKeys.MODEL_EDITOR_ANIMATION_ANIMATIONS), this.animations);
        this.add(UI.label(UIKeys.MODEL_EDITOR_ANIMATION_DURATION), this.duration);
        this.add(UI.row(this.play, this.loop));
        this.add(this.bone, this.addTracks, this.poseTransform);
        this.add(UI.label(UIKeys.TRANSFORMS_TRANSLATE), this.translateEditor);
        this.add(UI.label(UIKeys.TRANSFORMS_SCALE), this.scaleEditor);
        this.add(UI.label(UIKeys.TRANSFORMS_ROTATE), this.rotateEditor);
    }

    public UIGizmoTransformEditor getPoseTransform()
    {
        return this.poseTransform;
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
        this.bone.label = this.selectedGroup.isEmpty() ? UIKeys.MODEL_EDITOR_ANIMATION_NO_BONE : IKey.raw(this.selectedGroup);

        this.refreshPose();
    }

    /**
     * A keyframe was edited in the dope sheet: flag unsaved changes and
     * re-sample the pose editor (the viewport samples live anyway).
     */
    public void keyframesChanged()
    {
        this.panel.markDirty();
        this.refreshPose();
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
        this.tick = Math.max(0F, tick);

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

        if (this.tick > length)
        {
            if (this.loop.getValue() && length > 0)
            {
                this.tick = 0F;
            }
            else
            {
                this.tick = length;
                this.playing = false;
            }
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
     * Give the selected bone its animation tracks, so it shows in the dope
     * sheet before any keyframe lands.
     */
    private void addTracksForSelected()
    {
        Animation animation = this.getSelectedAnimation();
        ModelGroup group = this.getSelectedGroup();

        if (animation != null && group != null && !animation.parts.containsKey(group.id))
        {
            animation.parts.put(group.id, new AnimationPart(animation.parser));
            this.panel.markDirty();
            this.panel.animationPicked(animation);
            this.refreshPose();
        }
    }

    /**
     * Re-sample the animated pose at the playhead into the pose editor's
     * proxy and remember it as the keyframing baseline. Skipped mid-edit so
     * a gizmo drag isn't reset under the user's cursor.
     */
    private void refreshPose()
    {
        Animation animation = this.getSelectedAnimation();
        ModelGroup group = this.getSelectedGroup();

        this.addTracks.setEnabled(animation != null && group != null && !animation.parts.containsKey(group.id));

        if (this.poseTransform.isEditing())
        {
            return;
        }

        if (animation == null || group == null)
        {
            this.poseTransform.setTransform(null);
            this.refreshFields();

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
        this.refreshFields();
    }

    /**
     * Push the values sampled at the playhead into the three MoLang field
     * editors: a keyframe sitting exactly at the playhead shows its own
     * expressions, otherwise the interpolated constants are shown. Never keys
     * anything (the fields only display here).
     */
    private void refreshFields()
    {
        Animation animation = this.getSelectedAnimation();
        ModelGroup group = this.getSelectedGroup();
        boolean has = animation != null && group != null;

        this.translateEditor.setEnabled(has);
        this.scaleEditor.setEnabled(has);
        this.rotateEditor.setEnabled(has);

        if (!has)
        {
            return;
        }

        AnimationPart part = animation.parts.get(group.id);
        float[] values = this.sampleChannels(part);
        MolangParser parser = animation.parser;
        int tick = Math.round(this.tick);

        this.displayField(this.translateEditor, part == null ? null : part.translate, values, 0, parser, tick);
        this.displayField(this.scaleEditor, part == null ? null : part.scale, values, 3, parser, tick);
        this.displayField(this.rotateEditor, part == null ? null : part.rotate, values, 6, parser, tick);
    }

    private void displayField(UIMolangVectorEditor editor, KeyframeChannel<MolangVector> channel, float[] values, int offset, MolangParser parser, int tick)
    {
        MolangVector atPlayhead = channel == null ? null : this.keyframeAt(channel, tick);

        if (atPlayhead != null)
        {
            editor.display(atPlayhead);
        }
        else
        {
            editor.display(new MolangVector(
                new MolangValue(parser, new Constant(values[offset])),
                new MolangValue(parser, new Constant(values[offset + 1])),
                new MolangValue(parser, new Constant(values[offset + 2]))
            ));
        }
    }

    private MolangVector keyframeAt(KeyframeChannel<MolangVector> channel, int tick)
    {
        for (Keyframe<MolangVector> keyframe : channel.getKeyframes())
        {
            if ((int) keyframe.getTick() == tick)
            {
                return keyframe.getValue();
            }
        }

        return null;
    }

    /**
     * A MoLang field was edited: key the whole transform vector at the playhead
     * on the matching channel (0 translate, 1 scale, 2 rotate), creating the
     * group's animation part on first touch. Mirrors {@link #poseChanged}.
     */
    private void editVector(int which, MolangVector vector)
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
            this.panel.animationPicked(animation);
            this.addTracks.setEnabled(false);
        }

        KeyframeChannel<MolangVector> channel = which == 0 ? part.translate : which == 1 ? part.scale : part.rotate;

        channel.insert(Math.round(this.tick), vector);
        this.panel.markDirty();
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
            this.panel.animationPicked(animation);
            this.addTracks.setEnabled(false);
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
         * value, so the pose is preserved) */
        boolean changed = false;

        changed |= this.insertVector(part.translate, animation.parser, values, 0);
        changed |= this.insertVector(part.scale, animation.parser, values, 3);
        changed |= this.insertVector(part.rotate, animation.parser, values, 6);

        if (changed)
        {
            this.panel.markDirty();
        }

        this.refreshFields();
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
            this.panel.markDirty();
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
            this.panel.markDirty();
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
            this.panel.markDirty();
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
        }

        this.pickAnimation();
    }

    private void pickAnimation()
    {
        Animation animation = this.getSelectedAnimation();

        this.playing = false;
        this.tick = 0F;
        this.duration.setEnabled(animation != null);
        this.play.setEnabled(animation != null);

        if (animation != null)
        {
            this.duration.setValue(animation.getLength());
        }

        this.refreshPose();
        this.panel.animationPicked(animation);
    }
}