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
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

import java.util.List;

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
        /* the legacy vector format assumes x/y/z share keyframe times, so
         * writing always uses per-axis channels which round-trip anything */
        MapType channels = new MapType();

        for (KeyframeChannel<MolangExpression> channel : this.channels)
        {
            if (!channel.isEmpty())
            {
                channels.put(channel.getId(), channel.toData());
            }
        }

        data.put("channels", channels);
    }
}
