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

/**
 * Animation mode's dope sheet: the full-width {@link UIKeyframeEditor} that sits
 * below the viewport and edits the selected animation's keyframes. It builds one
 * collapsible group per animated bone (with its translate/scale/rotate channels)
 * and drives programmatic selection — clicking a bone in the viewport highlights
 * the nearest keyframe here, and posing one adds the keyframe it wrote to the
 * selection (Blender-style, without clearing what was selected).
 *
 * <p>The keyframe widget is created here and handed to the editor (which the panel
 * layers over the shared viewport); the editor asks this to rebuild on an
 * animation change and to select keyframes, while channel mutations funnel back
 * through the editor's {@code keyframesChanged()} chokepoint. The timeline reads
 * the playhead and reports selection/scrub through the editor too (see
 * {@link UIModelEditorKeyframes}).</p>
 */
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

    /**
     * Route every edit on a dope sheet channel — adding, removing, dragging,
     * pasting and the bulk operations — through the editor's
     * {@code keyframesChanged()} so it marks the document dirty and lands in the
     * undo history. Unlike the film editor, these channels aren't backed by a form
     * property, so the timeline's own callback ({@code triggerChange}, which only
     * fires while dragging) would be the sole hook; instead we listen on the
     * channel itself, which announces every mutation through the value tree (its
     * {@code insert}/{@code remove}/{@code postNotify} calls). Callbacks are reset
     * first so re-entering the tab or switching animations doesn't stack duplicate
     * listeners on a channel that survives the rebuild.
     */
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
            default -> IKey.raw(id);
        };
    }

    /**
     * Clicking a bone in the animation viewport selects, in the dope sheet, the
     * single keyframe nearest the playhead across all of the bone's transform
     * tracks (translate, scale or rotate — whichever has the closest one).
     */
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

    /**
     * Posing a bone wrote {@code keyframe} on one of its transform channels: add
     * it to the dope sheet selection and bring its row into view. Matching
     * Blender, the selection that was already there stays — the edited keyframe
     * only ever joins it. {@code inserted} tells the row to re-point its existing
     * selection past a fresh insert (see {@link UIKeyframeSheet#addToSelection}).
     */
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
