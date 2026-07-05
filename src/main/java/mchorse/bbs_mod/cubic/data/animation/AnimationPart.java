package mchorse.bbs_mod.cubic.data.animation;

import mchorse.bbs_mod.data.IMapSerializable;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.data.types.StringType;
import mchorse.bbs_mod.math.Constant;
import mchorse.bbs_mod.math.molang.MolangParser;
import mchorse.bbs_mod.math.molang.expressions.MolangExpression;
import mchorse.bbs_mod.math.molang.expressions.MolangValue;
import mchorse.bbs_mod.utils.interps.IInterp;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

import java.util.List;
import java.util.TreeSet;

public class AnimationPart implements IMapSerializable
{
    public final KeyframeChannel<MolangExpression> x = new KeyframeChannel<>("x", KeyframeFactories.MOLANG);
    public final KeyframeChannel<MolangExpression> y = new KeyframeChannel<>("y", KeyframeFactories.MOLANG);
    public final KeyframeChannel<MolangExpression> z = new KeyframeChannel<>("z", KeyframeFactories.MOLANG);

    public final KeyframeChannel<MolangExpression> sx = new KeyframeChannel<>("sx", KeyframeFactories.MOLANG);
    public final KeyframeChannel<MolangExpression> sy = new KeyframeChannel<>("sy", KeyframeFactories.MOLANG);
    public final KeyframeChannel<MolangExpression> sz = new KeyframeChannel<>("sz", KeyframeFactories.MOLANG);

    public final KeyframeChannel<MolangExpression> rx = new KeyframeChannel<>("rx", KeyframeFactories.MOLANG);
    public final KeyframeChannel<MolangExpression> ry = new KeyframeChannel<>("ry", KeyframeFactories.MOLANG);
    public final KeyframeChannel<MolangExpression> rz = new KeyframeChannel<>("rz", KeyframeFactories.MOLANG);

    public final List<KeyframeChannel<MolangExpression>> channels = List.of(this.x, this.y, this.z, this.sx, this.sy, this.sz, this.rx, this.ry, this.rz);

    private MolangParser parser;

    public AnimationPart(MolangParser parser)
    {
        this.parser = parser;
    }

    @Override
    public void fromData(MapType data)
    {
        /* the native per-axis format written by toData */
        if (data.has("channels"))
        {
            MapType channels = data.getMap("channels");

            for (KeyframeChannel<MolangExpression> channel : this.channels)
            {
                if (channels.has(channel.getId()))
                {
                    channel.fromData(channels.get(channel.getId()));
                }
            }

            return;
        }

        /* legacy gecko-style vector keyframes ([time, interp, x, y, z] per entry) */
        if (data.has("translate")) parseChannel(this.x, this.y, this.z, data.get("translate"), MolangParser.ZERO);
        if (data.has("scale")) parseChannel(this.sx, this.sy, this.sz, data.get("scale"), MolangParser.ONE);
        if (data.has("rotate")) parseChannel(this.rx, this.ry, this.rz, data.get("rotate"), MolangParser.ZERO);
    }

    private void parseChannel(KeyframeChannel<MolangExpression> x, KeyframeChannel<MolangExpression> y, KeyframeChannel<MolangExpression> z, BaseType data, MolangExpression defaultValue)
    {
        if (BaseType.isList(data))
        {
            for (BaseType keyframe : (ListType) data)
            {
                this.parseAnimationVector(x, y, z, keyframe, defaultValue);
            }
        }

        x.sort();
        y.sort();
        z.sort();
    }

    private void parseAnimationVector(KeyframeChannel<MolangExpression> x, KeyframeChannel<MolangExpression> y, KeyframeChannel<MolangExpression> z, BaseType data, MolangExpression defaultValue)
    {
        ListType values = (ListType) data;

        if (values.size() >= 5)
        {
            double time = values.getDouble(0) * 20F;
            IInterp interp = AnimationInterpolation.byName(values.getString(1));

            int xIndex = x.insert((float) time, this.parseValue(this.parser, values.get(2), defaultValue));
            int yIndex = y.insert((float) time, this.parseValue(this.parser, values.get(3), defaultValue));
            int zIndex = z.insert((float) time, this.parseValue(this.parser, values.get(4), defaultValue));

            x.get(xIndex).getInterpolation().setInterp(interp);
            y.get(yIndex).getInterpolation().setInterp(interp);
            z.get(zIndex).getInterpolation().setInterp(interp);
        }
    }

    private MolangExpression parseValue(MolangParser parser, BaseType element, MolangExpression defaultValue)
    {
        if (element.isNumeric())
        {
            return new MolangValue(parser, new Constant(element.asNumeric().doubleValue()));
        }

        try
        {
            return parser.parseExpression(((StringType) element).value);
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }

        return defaultValue;
    }

    @Override
    public void toData(MapType data)
    {
        /* Gecko-style vector tracks ([timeSeconds, interp, x, y, z] per
         * keyframe) — the format the loader and every shipped model use. The
         * three axes keep independent keyframe times internally, so on write
         * they are merged over the union of their times, sampling whichever
         * axis lacks a keyframe at a shared time so the pose is preserved. */
        this.writeVector(data, "translate", this.x, this.y, this.z, MolangParser.ZERO);
        this.writeVector(data, "scale", this.sx, this.sy, this.sz, MolangParser.ONE);
        this.writeVector(data, "rotate", this.rx, this.ry, this.rz, MolangParser.ZERO);
    }

    private void writeVector(MapType data, String key, KeyframeChannel<MolangExpression> x, KeyframeChannel<MolangExpression> y, KeyframeChannel<MolangExpression> z, MolangExpression fallback)
    {
        if (x.isEmpty() && y.isEmpty() && z.isEmpty())
        {
            return;
        }

        TreeSet<Float> ticks = new TreeSet<>();

        this.collectTicks(ticks, x);
        this.collectTicks(ticks, y);
        this.collectTicks(ticks, z);

        ListType list = new ListType();

        for (float tick : ticks)
        {
            ListType entry = new ListType();

            entry.addDouble(tick / 20D);
            entry.addString(this.interpName(x, y, z, tick));
            entry.add(this.valueAt(x, tick, fallback));
            entry.add(this.valueAt(y, tick, fallback));
            entry.add(this.valueAt(z, tick, fallback));

            list.add(entry);
        }

        data.put(key, list);
    }

    private void collectTicks(TreeSet<Float> ticks, KeyframeChannel<MolangExpression> channel)
    {
        for (Keyframe<MolangExpression> keyframe : channel.getKeyframes())
        {
            ticks.add(keyframe.getTick());
        }
    }

    /** The gecko easing name of the first axis with a keyframe at this time, or linear. */
    private String interpName(KeyframeChannel<MolangExpression> x, KeyframeChannel<MolangExpression> y, KeyframeChannel<MolangExpression> z, float tick)
    {
        for (KeyframeChannel<MolangExpression> channel : List.of(x, y, z))
        {
            Keyframe<MolangExpression> keyframe = this.keyframeAt(channel, tick);

            if (keyframe != null)
            {
                String name = AnimationInterpolation.toName(keyframe.getInterpolation().getInterp());

                if (name != null)
                {
                    return name;
                }
            }
        }

        return "linear";
    }

    /** The axis value at this time: the exact keyframe if present, else the interpolated (or default) value. */
    private BaseType valueAt(KeyframeChannel<MolangExpression> channel, float tick, MolangExpression fallback)
    {
        Keyframe<MolangExpression> keyframe = this.keyframeAt(channel, tick);

        if (keyframe != null)
        {
            return keyframe.getValue().toData();
        }

        MolangExpression value = channel.isEmpty() ? fallback : channel.interpolate(tick, fallback);

        return value.toData();
    }

    private Keyframe<MolangExpression> keyframeAt(KeyframeChannel<MolangExpression> channel, float tick)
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
}
