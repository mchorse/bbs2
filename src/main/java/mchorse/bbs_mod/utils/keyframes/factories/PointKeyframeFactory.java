package mchorse.bbs_mod.utils.keyframes.factories;

import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.utils.interps.AutoBezier;
import mchorse.bbs_mod.utils.interps.IInterp;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.BezierUtils;
import mchorse.bbs_mod.utils.keyframes.Keyframe;

public class PointKeyframeFactory implements IKeyframeFactory<Point>
{
    private Point i = new Point(0, 0, 0);

    @Override
    public Point fromData(BaseType data)
    {
        Point point = new Point(0, 0, 0);

        if (data.isMap())
        {
            point.fromData(data.asMap());
        }

        return point;
    }

    @Override
    public BaseType toData(Point value)
    {
        MapType data = new MapType();

        value.toData(data);

        return data;
    }

    @Override
    public Point createEmpty()
    {
        return new Point(0, 0, 0);
    }

    @Override
    public Point copy(Point value)
    {
        return value.copy();
    }

    @Override
    public Point interpolate(Keyframe<Point> preA, Keyframe<Point> a, Keyframe<Point> b, Keyframe<Point> postB, IInterp interpolation, float x)
    {
        if (interpolation.has(Interpolations.BEZIER))
        {
            this.i.x = BezierUtils.get(
                a.getValue().x, b.getValue().x,
                a.getTick(), b.getTick(),
                a.getRx(0), a.getRy(0),
                b.getLx(0), b.getLy(0),
                x
            );
            this.i.y = BezierUtils.get(
                a.getValue().y, b.getValue().y,
                a.getTick(), b.getTick(),
                a.getRx(1), a.getRy(1),
                b.getLx(1), b.getLy(1),
                x
            );
            this.i.z = BezierUtils.get(
                a.getValue().z, b.getValue().z,
                a.getTick(), b.getTick(),
                a.getRx(2), a.getRy(2),
                b.getLx(2), b.getLy(2),
                x
            );

            return this.i;
        }

        if (interpolation.has(Interpolations.AUTO) || interpolation.has(Interpolations.AUTO_CLAMPED))
        {
            boolean clamped = interpolation.has(Interpolations.AUTO_CLAMPED);

            this.i.x = AutoBezier.get(
                preA.getValue().x, a.getValue().x, b.getValue().x, postB.getValue().x,
                preA.getTick(), a.getTick(), b.getTick(), postB.getTick(),
                clamped, x
            );
            this.i.y = AutoBezier.get(
                preA.getValue().y, a.getValue().y, b.getValue().y, postB.getValue().y,
                preA.getTick(), a.getTick(), b.getTick(), postB.getTick(),
                clamped, x
            );
            this.i.z = AutoBezier.get(
                preA.getValue().z, a.getValue().z, b.getValue().z, postB.getValue().z,
                preA.getTick(), a.getTick(), b.getTick(), postB.getTick(),
                clamped, x
            );

            return this.i;
        }

        return IKeyframeFactory.super.interpolate(preA, a, b, postB, interpolation, x);
    }

    @Override
    public Point interpolate(Point preA, Point a, Point b, Point postB, IInterp interpolation, float x)
    {
        this.i.x = interpolation.interpolate(IInterp.context.set(preA.x, a.x, b.x, postB.x, x));
        this.i.y = interpolation.interpolate(IInterp.context.set(preA.y, a.y, b.y, postB.y, x));
        this.i.z = interpolation.interpolate(IInterp.context.set(preA.z, a.z, b.z, postB.z, x));

        return this.i;
    }
}
