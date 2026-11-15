package mchorse.bbs_mod.film.replays;

import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.keyframes.Keyframe;

public class ReplayLayer extends ValueGroup
{
    public final ValueString name = new ValueString("name", "");
    public final ValueFloat weight = new ValueFloat("weight", 1F);
    public final ValueBoolean mute = new ValueBoolean("mute", false);
    public final ValueBoolean override = new ValueBoolean("override", false);
    public final ReplayKeyframes keyframes = new ReplayKeyframes("keyframes", true);

    public ReplayLayer(String id)
    {
        super(id);

        this.add(this.name);
        this.add(this.weight);
        this.add(this.mute);
        this.add(this.override);
        this.add(this.keyframes);
    }

    public float getWeight()
    {
        return this.weight.get();
    }

    public float getWeight(float tick)
    {
        float weight = this.weight.evaluateAt(tick);

        return this.isOverride() ? MathUtils.clamp(weight, 0F, 1F) : weight;
    }

    public boolean isMuted()
    {
        return this.mute.get();
    }

    public boolean isOverride()
    {
        return this.override.get();
    }

    public void shift(float tick)
    {
        this.keyframes.shift(tick);

        if (this.weight.hasTrack())
        {
            for (Keyframe<Float> keyframe : this.weight.getTrack().getKeyframes())
            {
                keyframe.setTick(keyframe.getTick() + tick);
            }
        }
    }
}
