package mchorse.bbs_mod.film.replays;

import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;
import mchorse.bbs_mod.utils.pose.Transform;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

public class KeyframeLoop
{
    public static Replay getReplay(KeyframeChannel<?> channel)
    {
        BaseValue value = channel.getParent();

        while (value != null)
        {
            if (value instanceof Replay replay)
            {
                return replay;
            }

            value = value.getParent();
        }

        return null;
    }

    public static KeyframeSections sectionsOf(KeyframeChannel<?> channel)
    {
        BaseValue value = channel.getParent();

        while (value != null)
        {
            if (value instanceof ReplayKeyframes cluster)
            {
                return cluster.sections;
            }

            if (value instanceof Replay replay)
            {
                return replay.sections;
            }

            value = value.getParent();
        }

        return null;
    }

    public static String channelId(KeyframeChannel<?> channel)
    {
        BaseValue parent = channel.getParent();

        if (parent instanceof BaseKeyframeFactoryValue<?>)
        {
            return parent.getId();
        }

        return channel.getId();
    }

    public static KeyframeSection findSection(KeyframeChannel<?> channel, float tick)
    {
        KeyframeSections sections = sectionsOf(channel);

        if (sections == null)
        {
            return null;
        }

        String id = channelId(channel);

        for (KeyframeSection section : sections.getList())
        {
            if (section.hasChannel(id) && section.containsTick(tick))
            {
                return section;
            }
        }

        return null;
    }

    public static KeyframeSection findSectionForChannel(KeyframeChannel<?> channel)
    {
        KeyframeSections sections = sectionsOf(channel);

        if (sections == null)
        {
            return null;
        }

        String id = channelId(channel);

        for (KeyframeSection section : sections.getList())
        {
            if (section.hasChannel(id))
            {
                return section;
            }
        }

        return null;
    }

    public static boolean isGhostTick(KeyframeChannel<?> channel, float tick)
    {
        KeyframeSection section = findSection(channel, tick);

        return section != null && section.isGhostTick(tick);
    }

    @SuppressWarnings("unchecked")
    public static <T> T interpolate(KeyframeChannel<T> channel, float ticks, T orDefault)
    {
        KeyframeSections sections = sectionsOf(channel);

        if (sections == null)
        {
            return channel.interpolateUnmapped(ticks, orDefault);
        }

        String id = channelId(channel);
        KeyframeSection inside = null;
        KeyframeSection after = null;
        float afterEnd = Float.NEGATIVE_INFINITY;

        for (KeyframeSection section : sections.getList())
        {
            if (!section.hasChannel(id))
            {
                continue;
            }

            if (section.containsTick(ticks))
            {
                inside = section;

                break;
            }

            if (section.getRepeats() > 1)
            {
                float outputEnd = section.getOutputEnd();

                if (ticks >= outputEnd && outputEnd >= afterEnd)
                {
                    after = section;
                    afterEnd = outputEnd;
                }
            }
        }

        if (inside != null)
        {
            return interpolateInside(channel, inside, ticks, orDefault);
        }

        if (after != null)
        {
            return interpolateAfter(channel, after, ticks, orDefault);
        }

        return channel.interpolateUnmapped(ticks, orDefault);
    }

    private static <T> T interpolateInside(KeyframeChannel<T> channel, KeyframeSection section, float ticks, T orDefault)
    {
        float start = section.getStart();
        float duration = section.getDuration();
        int repeats = section.getRepeats();

        if (duration <= 0F)
        {
            return channel.interpolateUnmapped(ticks, orDefault);
        }

        float local = ticks - start;
        int loopIndex = (int) Math.floor(local / duration);

        loopIndex = Math.max(0, Math.min(repeats - 1, loopIndex));

        float sourceTick = start + (local - loopIndex * duration);
        T raw = channel.interpolateUnmapped(sourceTick, orDefault);

        if (loopIndex == 0 || raw == null)
        {
            return raw;
        }

        Keyframe<T> first = firstInSource(channel, section);
        Keyframe<T> last = lastInSource(channel, section);

        if (first == null || last == null || first == last)
        {
            return raw;
        }

        return (T) offset(raw, first.getValue(), last.getValue(), loopIndex);
    }

    private static <T> T interpolateAfter(KeyframeChannel<T> channel, KeyframeSection section, float ticks, T orDefault)
    {
        float outputEnd = section.getOutputEnd();
        T endValue = interpolateInside(channel, section, outputEnd - 0.0001F, orDefault);
        Keyframe<T> next = firstAtOrAfter(channel, outputEnd);

        if (next == null)
        {
            return endValue;
        }

        if (ticks >= next.getTick())
        {
            return channel.interpolateUnmapped(ticks, orDefault);
        }

        float span = next.getTick() - outputEnd;

        if (span <= 0F)
        {
            return endValue;
        }

        float x = (ticks - outputEnd) / span;
        IKeyframeFactory<T> factory = channel.getFactory();

        return factory.copy(factory.interpolate(endValue, endValue, next.getValue(), next.getValue(), next.getInterpolation(), x));
    }

    public static <T> Keyframe<T> firstInSource(KeyframeChannel<T> channel, KeyframeSection section)
    {
        float start = section.getStart();
        float end = start + section.getDuration();

        for (Keyframe<T> keyframe : channel.getKeyframes())
        {
            float tick = keyframe.getTick();

            if (tick >= start && tick <= end)
            {
                return keyframe;
            }
        }

        return null;
    }

    public static <T> Keyframe<T> lastInSource(KeyframeChannel<T> channel, KeyframeSection section)
    {
        float start = section.getStart();
        float end = start + section.getDuration();
        Keyframe<T> last = null;

        for (Keyframe<T> keyframe : channel.getKeyframes())
        {
            float tick = keyframe.getTick();

            if (tick >= start && tick <= end)
            {
                last = keyframe;
            }
        }

        return last;
    }

    public static <T> Keyframe<T> firstAtOrAfter(KeyframeChannel<T> channel, float tick)
    {
        for (Keyframe<T> keyframe : channel.getKeyframes())
        {
            if (keyframe.getTick() >= tick)
            {
                return keyframe;
            }
        }

        return null;
    }

    public static Object offset(Object value, Object first, Object last, int loops)
    {
        if (value == null || first == null || last == null || loops == 0)
        {
            return value;
        }

        if (value instanceof Double)
        {
            return (Double) value + loops * ((Double) last - (Double) first);
        }

        if (value instanceof Float)
        {
            return (Float) value + loops * ((Float) last - (Float) first);
        }

        if (value instanceof Integer)
        {
            return (Integer) value + loops * ((Integer) last - (Integer) first);
        }

        if (value instanceof Long)
        {
            return (Long) value + loops * ((Long) last - (Long) first);
        }

        if (value instanceof Vector3f vector)
        {
            Vector3f a = (Vector3f) first;
            Vector3f b = (Vector3f) last;

            return new Vector3f(vector).add((b.x - a.x) * loops, (b.y - a.y) * loops, (b.z - a.z) * loops);
        }

        if (value instanceof Transform transform)
        {
            Transform out = transform.copy();
            Transform a = (Transform) first;
            Transform b = (Transform) last;

            out.translate.add((b.translate.x - a.translate.x) * loops, (b.translate.y - a.translate.y) * loops, (b.translate.z - a.translate.z) * loops);
            out.rotate.add((b.rotate.x - a.rotate.x) * loops, (b.rotate.y - a.rotate.y) * loops, (b.rotate.z - a.rotate.z) * loops);

            return out;
        }

        return value;
    }

    public static boolean overlaps(KeyframeSections host, KeyframeSection candidate)
    {
        if (host == null)
        {
            return false;
        }

        for (KeyframeSection section : host.getList())
        {
            if (candidate.overlaps(section))
            {
                return true;
            }
        }

        return false;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void bake(KeyframeSection section)
    {
        if (!(section.getParent() instanceof KeyframeSections host))
        {
            return;
        }

        BaseValue owner = host.getParent();

        if (owner != null)
        {
            owner.preNotify();
        }

        for (String id : new ArrayList<>(section.getChannels()))
        {
            KeyframeChannel channel = channelOf(host, id);

            if (channel != null)
            {
                bakeChannel(channel, section);
            }
        }

        host.removeSection(section);

        if (owner != null)
        {
            owner.postNotify();
        }
    }

    public static KeyframeChannel<?> channelOf(KeyframeSections host, String id)
    {
        BaseValue parent = host.getParent();

        if (parent instanceof ReplayKeyframes cluster)
        {
            return cluster.get(id);
        }

        if (parent instanceof Replay replay)
        {
            BaseValue value = replay.props.get(id);

            if (value instanceof BaseKeyframeFactoryValue<?> property && property.hasTrack())
            {
                return property.getTrack();
            }

            for (BaseKeyframeFactoryValue<?> property : replay.getDisplayProperties())
            {
                if (property.getId().equals(id) && property.hasTrack())
                {
                    return property.getTrack();
                }
            }
        }

        return null;
    }

    private static <T> void bakeChannel(KeyframeChannel<T> channel, KeyframeSection section)
    {
        float start = section.getStart();
        float duration = section.getDuration();
        int repeats = section.getRepeats();
        Keyframe<T> first = firstInSource(channel, section);
        Keyframe<T> last = lastInSource(channel, section);
        List<Keyframe<T>> source = new ArrayList<>();

        for (Keyframe<T> keyframe : channel.getKeyframes())
        {
            float tick = keyframe.getTick();

            if (tick >= start && tick <= start + duration)
            {
                source.add(keyframe);
            }
        }

        for (int i = 1; i < repeats; i++)
        {
            for (Keyframe<T> keyframe : source)
            {
                T value = keyframe.getValue();

                if (first != null && last != null && first != last)
                {
                    value = (T) offset(value, first.getValue(), last.getValue(), i);
                }
                else
                {
                    value = channel.getFactory().copy(value);
                }

                float tick = keyframe.getTick() + i * duration;
                int index = channel.insert(tick, value);
                Keyframe<T> inserted = channel.get(index);

                inserted.copy(keyframe);
                inserted.setTick(tick);
                inserted.setValue(value);
            }
        }
    }
}
