package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.ui.film.FilmEditorContext;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.replays.UIReplaysEditorUtils.TrackCandidate;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIAddKeyframeUtils;
import mchorse.bbs_mod.utils.clips.Clip;


public class UIAddKeyframeMenu
{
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

        UIAddKeyframeUtils.openMenu(context, "film_replay_add_keyframe", UIReplaysEditorUtils.collectReplayTrackCandidates(replay), (candidate) -> candidate.label, (candidate) -> addReplayKeyframe(panel, replay, candidate));
    }

    private static void openClip(UIContext context, UIFilmPanel panel, Clip clip)
    {
        if (clip == null)
        {
            return;
        }

        UIAddKeyframeUtils.openMenu(context, "film_clip_add_keyframe", UIReplaysEditorUtils.collectClipTrackCandidates(clip), (candidate) -> candidate.label, (candidate) -> addClipKeyframe(panel, candidate));
    }

    private static void addReplayKeyframe(UIFilmPanel panel, Replay replay, TrackCandidate candidate)
    {
        BaseKeyframeFactoryValue<?> property = candidate.resolve.get();

        if (property == null)
        {
            return;
        }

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

    private static void addClipKeyframe(UIFilmPanel panel, TrackCandidate candidate)
    {
        BaseKeyframeFactoryValue<?> property = candidate.resolve.get();

        if (property == null)
        {
            return;
        }
        if (!candidate.hasTrack(null))
        {
            UIFieldBinding.attachTrack(panel, property, candidate.seed);

            panel.getEditorState().markTracksChanged();
        }

        panel.replayEditor.insertAndFocusKeyframe(candidate.id, UIFieldBinding.cursorTick(panel, property));
    }
}
