package mchorse.bbs_mod.film.replays;

import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;

/**
 * A single additive animation layer on a {@link Replay}. It carries the same
 * path-keyed channel cluster as the base animation ({@link #keyframes}), but its
 * values are read as OFFSETS folded on top of the base pose rather than absolute
 * values — see {@link ReplayLayers#apply}. This restores the old pose/transform
 * overlays, except the layers now live on the replay (dynamic, per-actor) instead
 * of as fixed numbered slots baked into the form.
 */
public class ReplayLayer extends ValueGroup
{
    public final ValueString name = new ValueString("name", "");
    /** Influence of this layer's offsets, 0..1 (scales every folded delta). */
    public final ValueFloat weight = new ValueFloat("weight", 1F);
    /** When muted, the layer contributes nothing (and its runtime values self-heal). */
    public final ValueBoolean mute = new ValueBoolean("mute", false);
    /** The additive channels, keyed by form-property path exactly like the base cluster. */
    public final ReplayKeyframes keyframes = new ReplayKeyframes("keyframes");

    public ReplayLayer(String id)
    {
        super(id);

        this.add(this.name);
        this.add(this.weight);
        this.add(this.mute);
        this.add(this.keyframes);
    }

    public float getWeight()
    {
        return this.weight.get();
    }

    public boolean isMuted()
    {
        return this.mute.get();
    }
}
