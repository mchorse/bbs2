package mchorse.bbs_mod.ui.film.utils;

import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.KeyframeSegment;

/**
 * The auto-key primitive: find or create a keyframe at a tick in a channel,
 * seeding a fresh keyframe from the channel's interpolated value at that tick
 * (so inserting a key doesn't visibly change the animation) and copying the
 * interpolation settings from the segment's start keyframe.
 */
public class AutoKey
{
    public static <T> Keyframe<T> ensureKeyframe(KeyframeChannel<T> channel, float tick)
    {
        for (Keyframe<T> keyframe : channel.getKeyframes())
        {
            if (keyframe.getTick() == tick)
            {
                return keyframe;
            }
        }

        /* findSegment already returns a fully set-up segment */
        KeyframeSegment<T> segment = channel.findSegment(tick);
        Keyframe<T> template = null;
        T value;

        if (segment != null)
        {
            /* Factories may interpolate into a shared buffer, so copy the seed */
            value = channel.getFactory().copy(segment.createInterpolated());
            template = segment.a;
        }
        else
        {
            value = channel.getFactory().createEmpty();
        }

        int index = channel.insert(tick, value);
        Keyframe<T> keyframe = channel.get(index);

        if (template != null && template != keyframe)
        {
            keyframe.copyOverExtra(template);
        }

        return keyframe;
    }
}
