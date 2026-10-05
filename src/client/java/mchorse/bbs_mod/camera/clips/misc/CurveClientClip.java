package mchorse.bbs_mod.camera.clips.misc;

import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.ClipContext;
import mchorse.bbs_mod.utils.optifine.ShaderCurves;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;

public class CurveClientClip extends CurveClip
{
    public CurveClientClip()
    {}

    @Override
    protected void breakDownClip(Clip original, int offset)
    {
        super.breakDownClip(original, offset);

        for (BaseKeyframeFactoryValue<?> curve : this.curves.getAllCurves())
        {
            if (curve.isAnimated())
            {
                breakDownTrimAfterSplit(curve.getTrack(), offset);
            }
        }

        CurveClip curveClip = (CurveClip) original;

        for (BaseKeyframeFactoryValue<?> curve : curveClip.curves.getAllCurves())
        {
            if (curve.isAnimated())
            {
                breakDownTrimOriginalTail(curve.getTrack(), offset);
            }
        }
    }

    /** Shift keyframes after splitting: drop everything before tick 0 on the new clip. */
    private static void breakDownTrimAfterSplit(KeyframeChannel<?> channel, int offset)
    {
        channel.moveX(-offset);

        /* findSegment already returns a fully set-up segment */
        var segment = channel.findSegment(0);

        if (segment != null)
        {
            while (segment.a != channel.get(0))
            {
                channel.remove(0);
            }
        }
    }

    /** On the source clip, drop keyframes after the split point. */
    private static void breakDownTrimOriginalTail(KeyframeChannel<?> channel, int offset)
    {
        /* findSegment already returns a fully set-up segment */
        var segment = channel.findSegment(offset);

        if (segment == null)
        {
            return;
        }

        while (segment.b != channel.get(channel.getKeyframes().size() - 1))
        {
            channel.remove(channel.getKeyframes().size() - 1);
        }
    }

    @Override
    protected void applyClip(ClipContext context, Position position)
    {
        super.applyClip(context, position);

        for (BaseKeyframeFactoryValue<?> curve : this.curves.getAllCurves())
        {
            String id = curve.getId();

            if (curve instanceof ValueDouble number && id.startsWith(SHADER_CURVES_PREFIX))
            {
                ShaderCurves.ShaderVariable variable = ShaderCurves.variableMap.get(id.substring(SHADER_CURVES_PREFIX.length()));

                if (variable != null)
                {
                    variable.value = number.get().floatValue();
                }
            }
        }
    }

    @Override
    protected Clip create()
    {
        return new CurveClientClip();
    }
}
