package mchorse.bbs_mod.film.replays;

import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.utils.interps.Interpolation;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.KeyframeSegment;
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

    public static List<KeyframeSection> sectionsForChannel(KeyframeChannel<?> channel)
    {
        KeyframeSections sections = sectionsOf(channel);
        List<KeyframeSection> result = new ArrayList<>();

        if (sections == null)
        {
            return result;
        }

        String id = channelId(channel);

        for (KeyframeSection section : sections.getList())
        {
            if (section.hasChannel(id))
            {
                result.add(section);
            }
        }

        return result;
    }

    public static boolean isGhostTick(KeyframeChannel<?> channel, float tick)
    {
        KeyframeSection section = findSection(channel, tick);

        return section != null && section.isGhostTick(tick);
    }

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

        KeyframeSegment<T> segment = channel.findSegment(ticks);

        return segment == null ? orDefault : interpolateSegment(channel, segment, ticks);
    }

    @SuppressWarnings("unchecked")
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
        KeyframeSegment<T> segment = channel.findSegment(sourceTick);

        if (segment == null)
        {
            return orDefault;
        }

        if (!section.isAccumulating())
        {
            return interpolateSegment(channel, segment, sourceTick);
        }

        Keyframe<T> first = firstInSource(channel, section);
        Keyframe<T> last = lastInSource(channel, section);

        if (first == null || last == null || first == last)
        {
            return segment.createInterpolated();
        }

        if (!needsNeighbors(segment))
        {
            return (T) offset(segment.createInterpolated(), first.getValue(), last.getValue(), loopIndex);
        }

        if (loopIndex > 0)
        {
            Keyframe<T> a = repeatedKeyframe(segment.a, section, first, last, loopIndex);
            Keyframe<T> b = repeatedKeyframe(segment.b, section, first, last, loopIndex);

            segment.set(null, a, b, null);
        }

        return interpolateSegment(channel, segment, ticks);
    }

    private static boolean needsNeighbors(KeyframeSegment<?> segment)
    {
        Interpolation interpolation = segment.a.getInterpolation();

        return !segment.isSame()
            && (interpolation.has(Interpolations.AUTO)
            || interpolation.has(Interpolations.HERMITE)
            || interpolation.has(Interpolations.AUTO_CLAMPED));
    }

    public static <T> T interpolateSegment(KeyframeChannel<T> channel, KeyframeSegment<T> segment, float ticks)
    {
        KeyframeSections sections = sectionsOf(channel);

        if (sections != null && !sections.getList().isEmpty() && needsNeighbors(segment))
        {
            KeyframeSection isolated = isolatingSection(channel, segment);

            if (isolated != null)
            {
                segment.set(sourceNeighbor(channel, isolated, segment.a, false), segment.a, segment.b, sourceNeighbor(channel, isolated, segment.b, true));
            }
            else
            {
                segment.set(neighbor(channel, segment.a.getTick(), false), segment.a, segment.b, neighbor(channel, segment.b.getTick(), true));
            }
        }

        segment.setup(ticks);

        return segment.createInterpolated();
    }

    private static <T> KeyframeSection isolatingSection(KeyframeChannel<T> channel, KeyframeSegment<T> segment)
    {
        for (KeyframeSection section : sectionsForChannel(channel))
        {
            if (!section.isAccumulating() && section.isSourceTick(segment.a.getTick()) && section.isSourceTick(segment.b.getTick()))
            {
                return section;
            }
        }

        return null;
    }

    /**
     * Without accumulation, loops don't join, so the neighbors stay inside the source
     * range: the first keyframe is its own previous one and the last is its own next.
     */
    private static <T> Keyframe<T> sourceNeighbor(KeyframeChannel<T> channel, KeyframeSection section, Keyframe<T> keyframe, boolean next)
    {
        Keyframe<T> result = keyframe;
        float tick = keyframe.getTick();

        for (Keyframe<T> candidate : channel.getKeyframes())
        {
            float candidateTick = candidate.getTick();

            if (!section.isSourceTick(candidateTick))
            {
                continue;
            }

            if (next && candidateTick > tick)
            {
                return candidate;
            }

            if (!next && candidateTick < tick)
            {
                result = candidate;
            }
        }

        return result;
    }

    private static <T> Keyframe<T> neighbor(KeyframeChannel<T> channel, float tick, boolean next)
    {
        List<KeyframeSection> sections = sectionsForChannel(channel);
        Keyframe<T> result = null;
        KeyframeSection repeated = null;
        int repeat = 0;
        float closest = next ? Float.POSITIVE_INFINITY : Float.NEGATIVE_INFINITY;

        for (Keyframe<T> keyframe : channel.getKeyframes())
        {
            float candidate = keyframe.getTick();
            boolean hidden = false;

            for (KeyframeSection section : sections)
            {
                if (section.containsTick(candidate) && section.isGhostTick(candidate))
                {
                    hidden = true;

                    break;
                }
            }

            if (!hidden && (next ? candidate > tick && candidate < closest : candidate < tick && candidate > closest))
            {
                result = keyframe;
                closest = candidate;
            }
        }

        for (KeyframeSection section : sections)
        {
            float duration = section.getDuration();

            if (duration <= 0F || section.getRepeats() <= 1)
            {
                continue;
            }

            for (Keyframe<T> keyframe : channel.getKeyframes())
            {
                float source = keyframe.getTick();

                if (source < section.getStart() || source > section.getStart() + duration)
                {
                    continue;
                }

                float position = (tick - source) / duration;
                int loop = next ? (int) Math.floor(position) + 1 : (int) Math.ceil(position) - 1;

                loop = next ? Math.max(0, loop) : Math.min(section.getRepeats() - 1, loop);

                if (loop < 0 || loop >= section.getRepeats())
                {
                    continue;
                }

                float candidate = source + loop * duration;

                if (next ? candidate > tick && candidate < closest : candidate < tick && candidate > closest)
                {
                    result = keyframe;
                    closest = candidate;
                    repeated = section;
                    repeat = loop;
                }
            }
        }

        return repeated == null ? result : repeatedKeyframe(result, repeated, firstInSource(channel, repeated), lastInSource(channel, repeated), repeat);
    }

    private static <T> T interpolateAfter(KeyframeChannel<T> channel, KeyframeSection section, float ticks, T orDefault)
    {
        float outputEnd = section.getOutputEnd();
        T endValue = interpolateInside(channel, section, outputEnd, orDefault);
        Keyframe<T> next = firstAtOrAfter(channel, outputEnd);

        if (next == null)
        {
            return endValue;
        }

        if (ticks >= next.getTick())
        {
            KeyframeSegment<T> segment = channel.findSegment(ticks);

            return segment == null ? orDefault : interpolateSegment(channel, segment, ticks);
        }

        Keyframe<T> last = lastInSource(channel, section);

        if (last == null)
        {
            return endValue;
        }

        Keyframe<T> first = firstInSource(channel, section);
        Keyframe<T> end = repeatedKeyframe(last, section, first, last, section.getRepeats() - 1);

        end.setTick(outputEnd);
        end.setValue(endValue);

        KeyframeSegment<T> segment = new KeyframeSegment<>();

        segment.set(null, end, next, null);

        return interpolateSegment(channel, segment, ticks);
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
            return offsetComponent((Double) value, (Double) first, (Double) last, loops);
        }

        if (value instanceof Float)
        {
            return offsetComponent((Float) value, (Float) first, (Float) last, loops);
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
            return offsetVector(new Vector3f(vector), (Vector3f) first, (Vector3f) last, loops);
        }

        if (value instanceof Transform transform)
        {
            Transform out = transform.copy();
            Transform a = (Transform) first;
            Transform b = (Transform) last;

            offsetVector(out.translate, a.translate, b.translate, loops);
            offsetVector(out.rotate, a.rotate, b.rotate, loops);

            return out;
        }

        return value;
    }

    public static Object loopValue(KeyframeSection section, Object value, Keyframe<?> first, Keyframe<?> last, int loop)
    {
        if (!section.isAccumulating() || first == null || last == null || first == last)
        {
            return value;
        }

        return offset(value, first.getValue(), last.getValue(), loop);
    }

    private static double offsetComponent(double value, double first, double last, int loops)
    {
        return value == first ? last + (loops - 1) * (last - first) : value + loops * (last - first);
    }

    private static float offsetComponent(float value, float first, float last, int loops)
    {
        return value == first ? last + (loops - 1) * (last - first) : value + loops * (last - first);
    }

    private static Vector3f offsetVector(Vector3f value, Vector3f first, Vector3f last, int loops)
    {
        return value.set(offsetComponent(value.x, first.x, last.x, loops), offsetComponent(value.y, first.y, last.y, loops), offsetComponent(value.z, first.z, last.z, loops));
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

    /**
     * Turn the section's repeated loops into real keyframes. With only last, just the
     * last loop gets baked and the section keeps one repeat less.
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void bake(KeyframeSection section, boolean onlyLast)
    {
        if (!(section.getParent() instanceof KeyframeSections host))
        {
            return;
        }

        int repeats = section.getRepeats();

        if (onlyLast && repeats <= 1)
        {
            return;
        }

        int from = onlyLast ? repeats - 1 : 1;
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
                bakeChannel(channel, section, from);
            }
        }

        if (onlyLast)
        {
            section.repeats.set(repeats - 1);
        }
        else
        {
            host.removeSection(section);
        }

        if (owner != null)
        {
            owner.postNotify();
        }
    }

    /**
     * Move the section together with the keyframes of its source range. Refused when
     * the moved section overlaps another section, or when its new source range would
     * take in keyframes that don't move with it.
     */
    @SuppressWarnings("rawtypes")
    public static boolean move(KeyframeSection section, float start)
    {
        if (!(section.getParent() instanceof KeyframeSections host) || start == section.getStart())
        {
            return false;
        }

        KeyframeSection moved = new KeyframeSection("");

        moved.copy(section);
        moved.start.set(start);

        for (KeyframeSection other : host.getList())
        {
            if (other != section && moved.overlaps(other))
            {
                return false;
            }
        }

        List<KeyframeChannel> channels = new ArrayList<>();

        for (String id : section.getChannels())
        {
            KeyframeChannel channel = channelOf(host, id);

            if (channel == null)
            {
                continue;
            }

            for (Object object : channel.getKeyframes())
            {
                float tick = ((Keyframe) object).getTick();

                if (!section.isSourceTick(tick) && moved.isSourceTick(tick))
                {
                    return false;
                }
            }

            channels.add(channel);
        }

        BaseValue owner = host.getParent();
        float delta = start - section.getStart();

        if (owner != null)
        {
            owner.preNotify();
        }

        for (KeyframeChannel channel : channels)
        {
            for (Object object : channel.getKeyframes())
            {
                Keyframe keyframe = (Keyframe) object;

                if (section.isSourceTick(keyframe.getTick()))
                {
                    keyframe.setTick(keyframe.getTick() + delta);
                }
            }

            channel.sort();
        }

        section.start.set(start);

        if (owner != null)
        {
            owner.postNotify();
        }

        return true;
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

    @SuppressWarnings("unchecked")
    private static <T> Keyframe<T> repeatedKeyframe(Keyframe<T> source, KeyframeSection section, Keyframe<T> first, Keyframe<T> last, int loop)
    {
        Keyframe<T> copy = new Keyframe<>("", source.getFactory());
        float tick = source.getTick();

        copy.copy(source);

        if (tick == section.getStart())
        {
            copy.setTick(section.getOutputEnd(loop));
        }
        else if (tick == section.getOutputEnd(1))
        {
            copy.setTick(section.getOutputEnd(loop + 1));
        }
        else
        {
            copy.setTick(tick + loop * section.getDuration());
        }

        copy.setValue(source.getFactory().copy((T) loopValue(section, source.getValue(), first, last, loop)));

        return copy;
    }

    private static <T> void bakeChannel(KeyframeChannel<T> channel, KeyframeSection section, int from)
    {
        float start = section.getStart();
        float duration = section.getDuration();
        int repeats = section.getRepeats();

        if (duration <= 0F || repeats <= 1 || channel.isEmpty())
        {
            return;
        }

        KeyframeChannel<T> snapshot = new KeyframeChannel<>("", channel.getFactory());

        snapshot.copyKeyframes(channel);

        Keyframe<T> first = firstInSource(snapshot, section);
        Keyframe<T> last = lastInSource(snapshot, section);
        List<Keyframe<T>> source = new ArrayList<>();

        for (Keyframe<T> keyframe : snapshot.getKeyframes())
        {
            float tick = keyframe.getTick();

            if (tick >= start && tick <= start + duration)
            {
                source.add(keyframe);
            }
        }

        float removeFrom = section.getOutputEnd(from);

        for (int i = channel.getKeyframes().size() - 1; i >= 0; i--)
        {
            float tick = channel.get(i).getTick();

            if (!section.isSourceTick(tick) && tick >= removeFrom && tick < section.getOutputEnd())
            {
                channel.remove(i);
            }
        }

        for (int i = from; i < repeats; i++)
        {
            for (Keyframe<T> keyframe : source)
            {
                Keyframe<T> copy = repeatedKeyframe(keyframe, section, first, last, i);
                float tick = copy.getTick();
                Keyframe<T> existing = firstAtOrAfter(channel, tick);

                if (existing != null && existing.getTick() == tick)
                {
                    if (tick == section.getOutputEnd())
                    {
                        continue;
                    }

                    if (channel.getFactory().compare(existing.getValue(), copy.getValue()))
                    {
                        copy.lx = existing.lx;
                        copy.ly = existing.ly;
                        copy.lx_m = existing.lx_m == null ? null : new ArrayList<>(existing.lx_m);
                        copy.ly_m = existing.ly_m == null ? null : new ArrayList<>(existing.ly_m);
                    }
                    else
                    {
                        /* Separate the incoming endpoint from a discontinuous loop restart. */
                        existing.setTick(Math.nextDown(tick));
                        channel.sort();
                    }
                }

                int index = channel.insert(tick, copy.getValue());

                channel.get(index).copy(copy);
            }
        }
    }
}
