package mchorse.bbs_mod.cubic.data.animation;

import mchorse.bbs_mod.data.IMapSerializable;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.math.molang.MolangParser;
import mchorse.bbs_mod.math.molang.expressions.MolangExpression;
import mchorse.bbs_mod.utils.interps.IInterp;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

import java.util.List;
import java.util.TreeSet;

/**
 * A bone's animation channels. The three transforms — translate, scale and
 * rotate — are each a single {@link KeyframeChannel} of {@link MolangVector}
 * keyframes, one keyframe carrying all three axes at a shared time. That is
 * congruent with the model data format, which stores each keyframe as a
 * {@code [timeSeconds, interp, x, y, z]} entry, so serialization is a direct
 * one-to-one mapping (no per-axis merging).
 */
public class AnimationPart implements IMapSerializable
{
    public final KeyframeChannel<MolangVector> translate = new KeyframeChannel<>("translate", KeyframeFactories.MOLANG_VECTOR);
    public final KeyframeChannel<MolangVector> scale = new KeyframeChannel<>("scale", KeyframeFactories.MOLANG_VECTOR_SCALE);
    public final KeyframeChannel<MolangVector> rotate = new KeyframeChannel<>("rotate", KeyframeFactories.MOLANG_VECTOR);

    public final List<KeyframeChannel<MolangVector>> channels = List.of(this.translate, this.scale, this.rotate);

    private final MolangParser parser;

    public AnimationPart(MolangParser parser)
    {
        this.parser = parser;
    }

    /**
     * Whether none of the three channels holds a keyframe. The editor gives
     * every bone a part so it shows in the dope sheet, so empty parts are
     * skipped on save (see {@link Animation#toData}) to keep the file clean.
     */
    public boolean isEmpty()
    {
        return this.translate.isEmpty() && this.scale.isEmpty() && this.rotate.isEmpty();
    }

    @Override
    public void fromData(MapType data)
    {
        this.readChannel(this.translate, data.get("translate"));
        this.readChannel(this.scale, data.get("scale"));
        this.readChannel(this.rotate, data.get("rotate"));
    }

    /**
     * Read a gecko style vector track ({@code [[timeSeconds, interp, x, y, z], ...]})
     * into the given vector channel.
     */
    private void readChannel(KeyframeChannel<MolangVector> channel, BaseType data)
    {
        if (!BaseType.isList(data))
        {
            return;
        }

        for (BaseType element : (ListType) data)
        {
            if (!BaseType.isList(element))
            {
                continue;
            }

            ListType entry = (ListType) element;

            if (entry.size() < 5)
            {
                continue;
            }

            float tick = (float) (entry.getDouble(0) * 20D);
            IInterp interp = AnimationInterpolation.byName(entry.getString(1));

            ListType components = new ListType();

            components.add(entry.get(2));
            components.add(entry.get(3));
            components.add(entry.get(4));

            MolangVector value = channel.getFactory().fromData(components);
            int index = channel.insert(tick, value);

            channel.get(index).getInterpolation().setInterp(interp);
        }

        channel.sort();
    }

    @Override
    public void toData(MapType data)
    {
        this.writeChannel(data, "translate", this.translate);
        this.writeChannel(data, "scale", this.scale);
        this.writeChannel(data, "rotate", this.rotate);
    }

    /**
     * Write a vector channel as a gecko style vector track. Bezier handles
     * collapse to the keyframe's named easing — inherent to the format.
     */
    private void writeChannel(MapType data, String key, KeyframeChannel<MolangVector> channel)
    {
        if (channel.isEmpty())
        {
            return;
        }

        ListType list = new ListType();

        for (Keyframe<MolangVector> keyframe : channel.getKeyframes())
        {
            MolangVector value = keyframe.getValue();
            ListType entry = new ListType();

            entry.addDouble(keyframe.getTick() / 20D);
            entry.addString(this.interpName(keyframe));
            entry.add(value.x.toData());
            entry.add(value.y.toData());
            entry.add(value.z.toData());

            list.add(entry);
        }

        data.put(key, list);
    }

    /** The gecko easing name of this keyframe's interpolation, or linear. */
    private String interpName(Keyframe<MolangVector> keyframe)
    {
        String name = AnimationInterpolation.toName(keyframe.getInterpolation().getInterp());

        return name == null ? "linear" : name;
    }

    /**
     * Merge three per-axis scalar Molang channels into a vector channel over
     * the union of their keyframe times, sampling any axis that lacks a
     * keyframe at a shared time. Used by importers that produce independent
     * per-axis channels (e.g. the BOBJ loader).
     */
    public static void fillVectorFromAxes(KeyframeChannel<MolangVector> target, KeyframeChannel<MolangExpression> x, KeyframeChannel<MolangExpression> y, KeyframeChannel<MolangExpression> z, MolangExpression fallback)
    {
        TreeSet<Float> ticks = new TreeSet<>();

        collectTicks(ticks, x);
        collectTicks(ticks, y);
        collectTicks(ticks, z);

        for (float tick : ticks)
        {
            MolangVector value = new MolangVector(
                sampleAxis(x, tick, fallback),
                sampleAxis(y, tick, fallback),
                sampleAxis(z, tick, fallback)
            );

            int index = target.insert(tick, value);
            Keyframe<MolangVector> keyframe = target.get(index);

            Keyframe<MolangExpression> kx = keyframeAt(x, tick);
            Keyframe<MolangExpression> ky = keyframeAt(y, tick);
            Keyframe<MolangExpression> kz = keyframeAt(z, tick);

            /* one shared interpolation per vector keyframe: take the first axis
             * that actually has a keyframe here */
            Keyframe<MolangExpression> source = kx != null ? kx : (ky != null ? ky : kz);

            if (source != null)
            {
                keyframe.getInterpolation().copy(source.getInterpolation());
            }

            /* per-axis bezier handles are preserved via the multi-handle arrays */
            copyAxisHandles(keyframe, 0, kx);
            copyAxisHandles(keyframe, 1, ky);
            copyAxisHandles(keyframe, 2, kz);
        }

        target.sort();
    }

    private static void collectTicks(TreeSet<Float> ticks, KeyframeChannel<MolangExpression> channel)
    {
        for (Keyframe<MolangExpression> keyframe : channel.getKeyframes())
        {
            ticks.add(keyframe.getTick());
        }
    }

    private static MolangExpression sampleAxis(KeyframeChannel<MolangExpression> channel, float tick, MolangExpression fallback)
    {
        Keyframe<MolangExpression> keyframe = keyframeAt(channel, tick);

        if (keyframe != null)
        {
            return keyframe.getValue();
        }

        return channel.isEmpty() ? fallback : channel.interpolate(tick, fallback);
    }

    private static Keyframe<MolangExpression> keyframeAt(KeyframeChannel<MolangExpression> channel, float tick)
    {
        for (Keyframe<MolangExpression> keyframe : channel.getKeyframes())
        {
            if (keyframe.getTick() == tick)
            {
                return keyframe;
            }
        }

        return null;
    }

    private static void copyAxisHandles(Keyframe<MolangVector> target, int axis, Keyframe<MolangExpression> source)
    {
        if (source == null)
        {
            return;
        }

        target.setLx(axis, source.lx);
        target.setLy(axis, source.ly);
        target.setRx(axis, source.rx);
        target.setRy(axis, source.ry);
    }
}
