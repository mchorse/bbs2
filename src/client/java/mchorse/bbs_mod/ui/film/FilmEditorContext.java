package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.utils.clips.Clip;

/**
 * Single source of truth for the film editor's editing state: the open film, the
 * editor mode (camera/replay), the selected replay, and the clip picked in each
 * timeline. Panels never notify each other about changes — they mutate this context
 * through its setters and <em>reconcile</em> against it once per frame (compare a
 * derived key at the start of {@code render()}, rebuild only when it changed).
 *
 * Two counters support that reconciliation:
 *
 * <ul>
 *     <li>{@link #revision()} — bumped by every setter that actually changes state;
 *     a cheap "anything moved" signal.</li>
 *     <li>{@link #tracksRevision()} — bumped when keyframe-track topology changes
 *     (track attached/removed, recording applied keyframes, undo/redo applied); the
 *     dopesheet keys on it to rebuild its rows.</li>
 * </ul>
 *
 * Setters do nothing besides storing and bumping — no fan-out. Reconciliation must
 * never mutate the context (no feedback loops). Panel-local UI state (scrolls,
 * expanded sections, active tab) stays in the panels.
 */
public class FilmEditorContext
{
    /** Which sub-editor the film editor is in: camera clips or replay recording. */
    public enum Mode
    {
        CAMERA, REPLAY
    }

    private Film film;
    private Mode mode = Mode.CAMERA;
    private Replay replay;
    private Clip cameraClip;
    private Clip actionClip;

    private int revision;
    private int tracksRevision;

    public Film getFilm()
    {
        return this.film;
    }

    /** A new film invalidates every selection made in the previous one. */
    public void setFilm(Film film)
    {
        if (this.film == film)
        {
            return;
        }

        this.film = film;
        this.replay = null;
        this.cameraClip = null;
        this.actionClip = null;
        this.revision += 1;
    }

    public Mode getMode()
    {
        return this.mode;
    }

    public boolean isReplayMode()
    {
        return this.mode == Mode.REPLAY;
    }

    public void setMode(Mode mode)
    {
        if (this.mode == mode || mode == null)
        {
            return;
        }

        this.mode = mode;
        this.revision += 1;
    }

    public Replay getReplay()
    {
        return this.replay;
    }

    /** The selected replay's form, or null without a selection. */
    public Form getForm()
    {
        return this.replay == null ? null : this.replay.form.get();
    }

    /** Selecting another replay invalidates the action clip pick (different clips source). */
    public void setReplay(Replay replay)
    {
        if (this.replay == replay)
        {
            return;
        }

        this.replay = replay;
        this.actionClip = null;
        this.revision += 1;
    }

    public Clip getCameraClip()
    {
        return this.cameraClip;
    }

    public void setCameraClip(Clip clip)
    {
        if (this.cameraClip == clip)
        {
            return;
        }

        this.cameraClip = clip;
        this.revision += 1;
    }

    public Clip getActionClip()
    {
        return this.actionClip;
    }

    public void setActionClip(Clip clip)
    {
        if (this.actionClip == clip)
        {
            return;
        }

        this.actionClip = clip;
        this.revision += 1;
    }

    /** The clip the current mode's timeline has picked. */
    public Clip getActiveClip()
    {
        return this.mode == Mode.REPLAY ? this.actionClip : this.cameraClip;
    }

    public int revision()
    {
        return this.revision;
    }

    public int tracksRevision()
    {
        return this.tracksRevision;
    }

    /**
     * Track topology changed (track attached/removed, recording applied, undo/redo
     * ran) — consumers listing tracks rebuild on their next reconcile.
     */
    public void markTracksChanged()
    {
        this.tracksRevision += 1;
        this.revision += 1;
    }
}
