package mchorse.bbs_mod.ui.model_editor.animation;

import mchorse.bbs_mod.cubic.data.animation.Animation;
import mchorse.bbs_mod.cubic.data.animation.AnimationPart;
import mchorse.bbs_mod.cubic.data.animation.MolangVector;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeEditor;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeGroup;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.graphs.UIKeyframeDopeSheet;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.KeyframeSegment;
public class UIAnimationDopeSheet
{
    /** Track colors for the dope sheet's translate/scale/rotate channels. */
    private static final int[] CHANNEL_COLORS = {Colors.RED, Colors.GREEN, Colors.BLUE};

    private final UIModelAnimationEditor editor;
    private final UIKeyframeEditor keyframeEditor;

    public UIAnimationDopeSheet(UIModelAnimationEditor editor)
    {
        this.editor = editor;

        this.keyframeEditor = new UIKeyframeEditor((consumer) -> new UIModelEditorKeyframes(editor, consumer));
        this.keyframeEditor.relative(editor.panel.getEditorArea()).x(0F).y(UIModelAnimationEditor.ANIMATION_VIEWPORT_HEIGHT).w(1F).h(1F - UIModelAnimationEditor.ANIMATION_VIEWPORT_HEIGHT);
        this.keyframeEditor.view.duration(() ->
        {
            Animation animation = this.editor.getSelectedAnimation();

            return animation == null ? 0 : animation.getLengthInTicks();
        });
        /* Tint the selected bone's transform rows so the tracks being posed are easy to find */
        this.keyframeEditor.view.highlighted(this::isSelectedBoneRow);
        this.keyframeEditor.setVisible(false);
    }

    public UIKeyframeEditor getEditor()
    {
        return this.keyframeEditor;
    }

    public void setVisible(boolean visible)
    {
        this.keyframeEditor.setVisible(visible);
    }

    /**
     * The keyframe currently selected in the dope sheet, if any (a
     * {@link MolangVector} keyframe on one of this model's animation tracks).
     */
    public Keyframe<?> getSelectedKeyframe()
    {
        return this.keyframeEditor.view.getGraph().getSelected();
    }

    /**
     * Rebuild the dope sheet for {@code animation}: one collapsible group per
     * animated bone with its three transform channels (translate, scale, rotate).
     */
    public void rebuild(Animation animation)
    {
        UIKeyframes view = this.keyframeEditor.view;

        view.removeAllSheets();

        if (animation != null && this.editor.data != null && this.editor.data.getModelInstance().getModel() instanceof Model model)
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

                UIKeyframeGroup group = new UIKeyframeGroup(IKey.constant(key), Colors.WHITE);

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

    private void listenToChannel(KeyframeChannel<MolangVector> channel)
    {
        channel.resetCallbacks();
        channel.postCallback((value, flag) -> this.editor.keyframesChanged());
    }

    /** A friendly label for a transform channel's dope sheet track. */
    private IKey channelLabel(String id)
    {
        return switch (id)
        {
            case "translate" -> UIKeys.TRANSFORMS_TRANSLATE;
            case "scale" -> UIKeys.TRANSFORMS_SCALE;
            case "rotate" -> UIKeys.TRANSFORMS_ROTATE;
            default -> IKey.constant(id);
        };
    }

    public void selectBoneKeyframes(String bone)
    {
        if (bone == null || bone.isEmpty())
        {
            return;
        }

        UIKeyframeDopeSheet dope = this.keyframeEditor.view.getDopeSheet();
        int tick = Math.round(this.editor.getTick());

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

    public void addEditedKeyframeToSelection(Keyframe keyframe, boolean inserted)
    {
        UIKeyframeDopeSheet dope = this.keyframeEditor.view.getDopeSheet();
        UIKeyframeSheet sheet = dope.getSheet(keyframe);

        if (sheet != null)
        {
            sheet.addToSelection(keyframe, inserted);
            dope.reveal(sheet);
        }
    }

    /** The bone id a dope sheet track belongs to (its id is {@code bone/channel}). */
    private String sheetBone(UIKeyframeSheet sheet)
    {
        int slash = sheet.id.lastIndexOf('/');

        return slash >= 0 ? sheet.id.substring(0, slash) : sheet.id;
    }

    /** Whether a row belongs to the bone the pose gizmo is pointed at, for the editing highlight. */
    private boolean isSelectedBoneRow(UIKeyframeSheet sheet)
    {
        String bone = this.editor.getSelectedGroupId();

        return !bone.isEmpty() && sheet.id != null && this.sheetBone(sheet).equals(bone);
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
