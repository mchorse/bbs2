package mchorse.bbs_mod.ui.film.utils;

import mchorse.bbs_mod.film.replays.ReplayKeyframes;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValuePoseTransform;
import mchorse.bbs_mod.settings.values.core.ValuePoseTree;
import mchorse.bbs_mod.ui.film.ICursor;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.KeyframeSegment;

import java.util.Set;
import java.util.TreeSet;

/**
 * The auto-key primitive: find or create a keyframe at a tick in a channel,
 * seeding a fresh keyframe from the channel's interpolated value at that tick
 * (so inserting a key doesn't visibly change the animation) and copying the
 * interpolation settings from the segment's start keyframe.
 */
public class AutoKey
{
    /** The keyframe sitting exactly at the tick, or null when the channel has none there. */
    public static <T> Keyframe<T> findKeyframe(KeyframeChannel<T> channel, float tick)
    {
        for (Keyframe<T> keyframe : channel.getKeyframes())
        {
            if (keyframe.getTick() == tick)
            {
                return keyframe;
            }
        }

        return null;
    }

    public static <T> Keyframe<T> ensureKeyframe(KeyframeChannel<T> channel, float tick)
    {
        Keyframe<T> existing = findKeyframe(channel, tick);

        if (existing != null)
        {
            return existing;
        }

        /* findSegment already returns a fully set-up segment */
        KeyframeSegment<T> segment = channel.findSegment(tick);
        Keyframe<T> template = null;
        T value;

        if (segment != null)
        {
            T sampled = channel.interpolate(tick);

            value = sampled == null ? channel.getFactory().copy(segment.createInterpolated()) : channel.getFactory().copy(sampled);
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

    public static <T> void backfillPoseColumns(ICursor cursor, ReplayKeyframes animation, BaseKeyframeFactoryValue<?> property, KeyframeChannel<T> channel)
    {
        if (!cursor.isAutoKey() || !(property.getParent() instanceof ValuePoseTree pose))
        {
            return;
        }
        String path = channel.getId();
        int cut = path.lastIndexOf('/');
        String prefix = cut < 0 ? "" : path.substring(0, cut + 1);
        Set<Float> ticks = new TreeSet<>();

        for (BaseValue sibling : pose.getAll())
        {
            if (sibling == property || !(sibling instanceof ValuePoseTransform))
            {
                continue;
            }

            KeyframeChannel<?> other = animation.get(prefix + sibling.getId());

            if (other == null)
            {
                continue;
            }

            for (Keyframe<?> keyframe : other.getKeyframes())
            {
                ticks.add(keyframe.getTick());
            }
        }

        for (Float tick : ticks)
        {
            ensureKeyframe(channel, tick);
        }
    }
}
