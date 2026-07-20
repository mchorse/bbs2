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

    /**
     * Auto-key backfill for a freshly created pose bone channel: insert a keyframe
     * at every tick where any other bone of the same pose is already keyed in the
     * cluster, so the new bone joins every existing pose column. Each keyframe seeds
     * from the channel's own value at its tick (a fresh track holds one seed
     * keyframe, so they all keep the bone's current state) — nothing visibly
     * changes. Ticks the channel already keys are left as they are, and sibling
     * channels are only read. No-op when auto-key mode is off or the property is
     * not a pose bone.
     */
    public static <T> void backfillPoseColumns(ICursor cursor, ReplayKeyframes animation, BaseKeyframeFactoryValue<?> property, KeyframeChannel<T> channel)
    {
        if (!cursor.isAutoKey() || !(property.getParent() instanceof ValuePoseTree pose))
        {
            return;
        }

        /* The cluster keys channels by form-property path, and a pose bone's last
         * path segment is its bone id — so a sibling's channel lives at the same
         * path with only the bone swapped */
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
