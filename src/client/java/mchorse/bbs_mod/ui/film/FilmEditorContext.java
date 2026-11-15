package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayKeyframes;
import mchorse.bbs_mod.film.replays.ReplayLayer;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;

import java.util.List;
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

        ReplayLayer layer = this.getActiveReplayLayer();

        return layer == null ? this.replay.animation : layer.keyframes;
    }

    /** The active layer, or null when the base cluster is active. */
    public ReplayLayer getActiveReplayLayer()
    {
        if (this.replay == null)
        {
            return null;
        }

        List<ReplayLayer> layers = this.replay.layers.getList();

        return this.activeLayer >= 0 && this.activeLayer < layers.size() ? layers.get(this.activeLayer) : null;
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

    /**
     * Whether the given property's edits go to the active layer (a layered factory
     * while a layer is selected). Those must never write the form's static pose.
     */
    public boolean isLayerEdit(BaseKeyframeFactoryValue<?> property)
    {
        return this.getActiveReplayLayer() != null && property != null && property.getFactory().isAdditive();
    }

    /** Whether the given property's edits on the active cluster are additive offsets rather than absolute values. */
    public boolean isLayerOffset(BaseKeyframeFactoryValue<?> property)
    {
        return this.isLayerEdit(property) && !this.getActiveReplayLayer().isOverride();
    }

    /**
     * The value a fresh keyframe on the active cluster should hold, so inserting a key
     * does not pop: identity on an additive layer, the composite below the layer on an
     * override layer, and the current value on the base cluster.
     */
    public <T> T seedKeyframe(BaseKeyframeFactoryValue<T> property, float tick)
    {
        IKeyframeFactory<T> factory = property.getFactory();

        if (this.isLayerOffset(property))
        {
            return factory.createEmpty();
        }

        if (this.isLayerEdit(property))
        {
            return this.replay.layers.evaluate(property, FormUtils.getPropertyPath(property), this.replay.getTick(tick), this.replay.animation, this.getActiveReplayLayer());
        }

        return factory.copy(property.get());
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

    public void markTracksChanged()
    {
        this.tracksRevision += 1;
        this.revision += 1;
    }
}
