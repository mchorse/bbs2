package mchorse.bbs_mod.film.replays;

import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;

public class ReplayLayer extends ValueGroup
{
    public final ValueString name = new ValueString("name", "");
    public final ValueFloat weight = new ValueFloat("weight", 1F);
    public final ValueBoolean mute = new ValueBoolean("mute", false);
    public final ReplayKeyframes keyframes = new ReplayKeyframes("keyframes", true);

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
