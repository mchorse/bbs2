package mchorse.bbs_mod.utils.keyframes;

import mchorse.bbs_mod.film.replays.KeyframeLoop;
import mchorse.bbs_mod.utils.interps.Interpolation;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;
import mchorse.bbs_mod.utils.keyframes.factories.MolangVectorKeyframeFactory;

public class VirtualKeyframes
{
    public static boolean supports(Keyframe<?> keyframe)
    {
        if (keyframe == null || keyframe.getFactory() instanceof MolangVectorKeyframeFactory)
        {
            return false;
        }

        Interpolation interpolation = keyframe.getInterpolation();

        return interpolation.has(Interpolations.AUTO)
            || interpolation.has(Interpolations.AUTO_CLAMPED)
            || interpolation.has(Interpolations.HERMITE)
            || interpolation.has(Interpolations.LINEAR);
    }

    public static float span(Keyframe<?> a, Keyframe<?> b)
    {
        float gap = b.getTick() - a.getTick();

        return a.getDuration() > 0F ? Math.min(gap, a.getDuration()) : gap;
    }

    public static <T> Keyframe<T> create(KeyframeChannel<T> channel, Keyframe<T> owner)
    {
        return KeyframeLoop.virtualKeyframe(channel, owner);
    }

    public static <T> Keyframe<T> createRaw(Keyframe<T> preA, Keyframe<T> a, Keyframe<T> b, Keyframe<T> postB)
    {
        if (a == null || b == null || !a.hasVirtualKeyframe() || !supports(a) || b.getTick() <= a.getTick())
        {
            return null;
        }

        float span = span(a, b);
        float duration = a.getDuration() > 0F ? a.getDuration() : span;
        float tick = a.getTick() + a.getVirtualTarget() * span;

        if (tick <= a.getTick() || tick >= b.getTick())
        {
            return null;
        }

        IKeyframeFactory<T> factory = a.getFactory();
        float factor = a.getVirtualSource() * span / duration;

        /* Sampling real neighbors prevents virtual points from recursively resampling each other. */
        T value = factory.copy(factory.interpolate(preA == null ? a : preA, a, b, postB == null ? b : postB, a.getInterpolation(), factor));
        Keyframe<T> point = new Keyframe<>("", factory, tick, value);

        point.getInterpolation().copy(a.getInterpolation());
        point.setDuration(a.getDuration() > 0F ? duration - (tick - a.getTick()) : 0F, false);

        return point;
    }

    public static <T> KeyframeSegment<T> resolve(KeyframeSegment<T> segment)
    {
        if (segment.isSame())
        {
            return segment;
        }

        Keyframe<T> a = segment.a;
        Keyframe<T> b = segment.b;
        Keyframe<T> before = null;
        Keyframe<T> after = null;
        Keyframe<T> point = segment.channel == null ? createRaw(segment.preA, a, b, segment.postB) : create(segment.channel, a);

        if (segment.preA != a)
        {
            before = segment.channel == null ? createRaw(null, segment.preA, a, b) : create(segment.channel, segment.preA);
        }

        if (segment.postB != b)
        {
            after = segment.channel == null ? createRaw(a, b, segment.postB, null) : create(segment.channel, b);
        }

        if (point == null && before == null && after == null)
        {
            return segment;
        }

        KeyframeSegment<T> result = new KeyframeSegment<>();

        result.x = segment.x;

        if (point == null)
        {
            result.set(before == null ? segment.preA : before, a, b, after == null ? segment.postB : after);
        }
        else
        {
            float split = (point.getTick() - a.getTick()) / segment.duration;

            if (segment.x < split)
            {
                result.set(before == null ? segment.preA : before, a, point, b);
                result.x = segment.x / split;
            }
            else
            {
                result.set(a, point, b, after == null ? segment.postB : after);
                result.x = (segment.x - split) / (1F - split);
            }
        }

        return result;
    }
}
