package mchorse.bbs_mod.utils.clips;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.utils.interps.IInterp;
import mchorse.bbs_mod.utils.interps.Interpolation;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.interps.Lerps;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

public class Envelope extends ValueGroup
{
    public final ValueBoolean enabled = new ValueBoolean("enabled");
    /** 0 = normal, 1 = fade in, 2 = fade out, 3 = keyframes */
    public final ValueInt mode = new ValueInt("mode", 0, 0, 3);

    public final ValueFloat fadeIn = new ValueFloat("fadeIn", 10F);
    public final ValueFloat fadeOut = new ValueFloat("fadeOut", 10F);

    public final Interpolation pre = new Interpolation("pre", Interpolations.MAP);
    public final Interpolation post = new Interpolation("post", Interpolations.MAP);

    /**
     * The keyframes mode's factor — a regular animatable property whose
     * embedded track drives the envelope over the clip's relative time (the UI
     * seeds a 0→1 ramp when the mode is first enabled).
     */
    public final ValueDouble factor = new ValueDouble("factor", 1D);

    public Envelope(String id)
    {
        super(id);

        this.add(this.enabled);
        this.add(this.mode);
        this.add(this.fadeIn);
        this.add(this.fadeOut);
        this.add(this.pre);
        this.add(this.post);
        this.add(this.factor);
    }

    public float getStartX(int duration)
    {
        return 0;
    }

    public float getStartDuration(int duration)
    {
        if (this.mode.get() == 1) return this.fadeIn.get() <= 0 ? duration : this.fadeIn.get();
        else if (this.mode.get() == 2) return 0;

        return this.fadeIn.get();
    }

    public float getEndX(int duration)
    {
        return duration;
    }

    public float getEndDuration(int duration)
    {
        if (this.mode.get() == 1) return duration;
        else if (this.mode.get() == 2) return duration - (this.fadeOut.get() <= 0 ? duration : this.fadeOut.get());

        return duration - this.fadeOut.get();
    }

    public float factorEnabled(int duration, float tick)
    {
        if (!this.enabled.get())
        {
            return 1;
        }

        return this.factor(duration, tick);
    }

    public float factor(int duration, float tick)
    {
        float envelope = 0;

        if (this.mode.get() == 3)
        {
            envelope = this.factor.evaluateAt(tick).floatValue();
        }
        else
        {
            float lowOut = this.getStartDuration(duration);

            envelope = Lerps.envelope(tick, this.getStartX(duration), lowOut, this.getEndDuration(duration), this.getEndX(duration));
            envelope = (float) (tick <= lowOut ? this.pre : this.post).interpolate(IInterp.context.set(0, 1, envelope));
        }

        return envelope;
    }

    public void breakDown(Clip original, int offset)
    {
        this.fadeIn.set(0F);
        original.envelope.fadeOut.set(0F);

        if (this.factor.isAnimated())
        {
            this.factor.getTrack().moveX(-offset);
        }
    }

    @Override
    public void fromData(BaseType data)
    {
        super.fromData(data);

        if (data.isMap())
        {
            MapType map = data.asMap();

            if (map.has("interpolation"))
            {
                BaseType interpolation = map.get("interpolation");

                this.pre.fromData(interpolation);
                this.post.fromData(interpolation);
            }

            /* Migrate the old separate "keyframes" flag into the mode (3 = keyframes) */
            if (map.getBool("keyframes"))
            {
                this.mode.set(3);
            }

            /* Migrate the old standalone keyframe channel into the factor's embedded track */
            if (map.has("channel") && !this.factor.hasTrack())
            {
                KeyframeChannel<Double> track = new KeyframeChannel<>(BaseKeyframeFactoryValue.TRACK_ID, KeyframeFactories.DOUBLE);

                track.fromData(map.get("channel"));

                if (!track.isEmpty())
                {
                    this.factor.createTrack().copyKeyframes(track);
                }
            }
        }
    }
}