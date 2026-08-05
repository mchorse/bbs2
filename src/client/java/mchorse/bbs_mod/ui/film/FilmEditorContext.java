package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayKeyframes;
import mchorse.bbs_mod.film.replays.ReplayLayer;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;

import java.util.List;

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

    /** Which animation layer the dope sheet edits: -1 = the base cluster, else an index into the replay's additive layers. */
    private int activeLayer = -1;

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
        this.activeLayer = -1;
        this.revision += 1;
    }

    /** Which animation layer edits route to: -1 = base animation, else an index into {@code replay.layers}. */
    public int getActiveLayer()
    {
        return this.activeLayer;
    }

    public void setActiveLayer(int activeLayer)
    {
        if (this.activeLayer == activeLayer)
        {
            return;
        }

        this.activeLayer = activeLayer;

        /* The dope sheet lists the active layer's channels, so treat the switch
         * like a topology change and let it rebuild on the next reconcile. */
        this.tracksRevision += 1;
        this.revision += 1;
    }

    /**
     * The cluster edits and the dope sheet route to: the active additive layer's
     * keyframes, or the base animation when no (valid) layer is active.
     */
    public ReplayKeyframes getActiveAnimation()
    {
        if (this.replay == null)
        {
            return null;
        }

        List<ReplayLayer> layers = this.replay.layers.getList();

        if (this.activeLayer >= 0 && this.activeLayer < layers.size())
        {
            return layers.get(this.activeLayer).keyframes;
        }

        return this.replay.animation;
    }

    /**
     * The cluster the given property edits to. Non-additive properties (color,
     * material links, IK/physics, ...) can't be layered, so they always route to
     * the base even when a layer is active; additive ones follow the active layer.
     */
    public ReplayKeyframes getActiveAnimation(BaseKeyframeFactoryValue<?> property)
    {
        return this.getActiveAnimation(property == null ? null : property.getFactory());
    }

    /**
     * The same routing keyed by the factory alone, for callers that know what a track
     * would hold before its property leaf exists (the dope sheet's add-track picker
     * enumerates bones and targets that are only materialized once picked).
     */
    public ReplayKeyframes getActiveAnimation(IKeyframeFactory<?> factory)
    {
        if (this.activeLayer >= 0 && factory != null && !factory.isAdditive())
        {
            return this.replay == null ? null : this.replay.animation;
        }

        return this.getActiveAnimation();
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
