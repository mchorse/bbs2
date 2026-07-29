package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.FilmEditorContext;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.replays.UIReplaysEditorUtils.TrackCandidate;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.context.UISearchListContextMenu;
import mchorse.bbs_mod.ui.utils.Label;
import mchorse.bbs_mod.utils.clips.Clip;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The film dope sheet's "Add keyframe" picker: a searchable context menu offering every property
 * the sheet's current subject can animate &mdash; the selected replay with its whole form tree in
 * replay mode, the picked camera clip in camera mode.
 *
 * <p>Picking one keys it at the playhead, whether or not it is animated already: a property with
 * no track gets one first, seeded, so attaching alone changes nothing. The keyframe ends up
 * selected and picked with its row revealed (see
 * {@link UIReplaysEditor#insertAndFocusKeyframe}).</p>
 *
 * <p>Merely opening the menu creates nothing: dynamic leaves (pose bones, material textures,
 * IK/physics targets) are enumerated by name and only materialized once actually picked.</p>
 */
public class UIAddKeyframeMenu
{
    /** Open the picker for whichever dope sheet is up; a no-op when it has nothing to offer. */
    public static void open(UIContext context, UIFilmPanel panel)
    {
        FilmEditorContext state = panel.getEditorState();

        if (state.isReplayMode())
        {
            openReplay(context, panel, state.getReplay());
        }
        else
        {
            openClip(context, panel, state.getCameraClip());
        }
    }

    private static void openReplay(UIContext context, UIFilmPanel panel, Replay replay)
    {
        if (replay == null)
        {
            return;
        }

        offer(context, UIReplaysEditorUtils.collectReplayTrackCandidates(replay), (candidate) -> addReplayKeyframe(panel, replay, candidate));
    }

    private static void openClip(UIContext context, UIFilmPanel panel, Clip clip)
    {
        if (clip == null)
        {
            return;
        }

        offer(context, UIReplaysEditorUtils.collectClipTrackCandidates(clip), (candidate) -> addClipKeyframe(panel, candidate));
    }

    private static void offer(UIContext context, List<TrackCandidate> candidates, Consumer<TrackCandidate> callback)
    {
        List<Label<TrackCandidate>> labels = new ArrayList<>();

        for (TrackCandidate candidate : candidates)
        {
            labels.add(new Label<>(IKey.constant(candidate.label), candidate));
        }

        if (labels.isEmpty())
        {
            return;
        }

        context.replaceContextMenu(new UISearchListContextMenu<>(UIKeys.FILM_ADD_KEYFRAME, labels, (label) -> callback.accept(label.value)));
    }

    /**
     * Key the picked replay property at the playhead: a form property animates through the
     * replay's animation cluster, a replay-level one (position, equipment, name tag, ...) through
     * an embedded track. The track is attached first when the property has none &mdash; seeded, so
     * attaching alone changes nothing.
     */
    private static void addReplayKeyframe(UIFilmPanel panel, Replay replay, TrackCandidate candidate)
    {
        BaseKeyframeFactoryValue<?> property = candidate.resolve.get();

        if (property == null)
        {
            return;
        }

        /* The cluster the candidate would land in is the active layer only for the additive
         * factories, and that is what says whether it is animated here yet */
        if (!candidate.hasTrack(panel.getEditorState().getActiveAnimation(candidate.factory)))
        {
            if (candidate.form)
            {
                UIReplaysEditorUtils.attachFormTrack(panel, replay, property, candidate.seed);
            }
            else
            {
                UIFieldBinding.attachTrack(panel, property, candidate.seed);
            }

            panel.getEditorState().markTracksChanged();
        }

        panel.replayEditor.insertAndFocusKeyframe(candidate.id, UIFieldBinding.cursorTick(panel, property));
    }

    /** The same for the picked clip property &mdash; a clip property always keeps its track embedded. */
    private static void addClipKeyframe(UIFilmPanel panel, TrackCandidate candidate)
    {
        BaseKeyframeFactoryValue<?> property = candidate.resolve.get();

        if (property == null)
        {
            return;
        }

        /* Clip properties keep embedded tracks — no cluster is involved */
        if (!candidate.hasTrack(null))
        {
            UIFieldBinding.attachTrack(panel, property, candidate.seed);

            panel.getEditorState().markTracksChanged();
        }

        panel.replayEditor.insertAndFocusKeyframe(candidate.id, UIFieldBinding.cursorTick(panel, property));
    }
}
