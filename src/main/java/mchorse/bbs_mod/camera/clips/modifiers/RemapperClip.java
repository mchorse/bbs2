package mchorse.bbs_mod.camera.clips.modifiers;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.clips.CameraClip;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.ClipContext;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;

/**
 * Time remapping modifier
 *
 * Remaps playback of the clips underneath: its {@link #factor} is a regular
 * animatable property whose 0-to-1 curve is sampled across this clip's duration,
 * so keyframing it speeds up, slows down or reverses the underlying clips. A
 * brand new remapper seeds the identity 0..1 ramp, so it starts as a straight
 * passthrough — and the curve is edited through the shared dope sheet like any
 * other property track.
 */
public class RemapperClip extends CameraClip
{
    public final ValueDouble factor = new ValueDouble("factor", 0D);

    public RemapperClip()
    {
        super();

        this.add(this.factor);

        KeyframeChannel<Double> track = this.factor.createTrack();

        track.insert(0, 0D);
        track.insert(BBSSettings.getDefaultDuration(), 1D);
    }

    @Override
    public void applyClip(ClipContext context, Position position)
    {
        double factor = this.factor.evaluateAt(context.relativeTick + context.transition);
        int duration = this.duration.get();

        factor *= duration;
        factor = MathUtils.clamp(factor, 0, duration - 0.0001F);

        context.applyUnderneath(this.tick.get() + (int) factor, (float) (factor % 1), position);
    }

    @Override
    public Clip create()
    {
        return new RemapperClip();
    }

    @Override
    protected void breakDownClip(Clip original, int offset)
    {
        super.breakDownClip(original, offset);

        if (this.factor.isAnimated())
        {
            this.factor.getTrack().moveX(-offset);
        }
    }
}
