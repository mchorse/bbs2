package mchorse.bbs_mod.utils.keyframes.factories;

import mchorse.bbs_mod.camera.data.Angle;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.utils.interps.AutoBezier;
import mchorse.bbs_mod.utils.interps.IInterp;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.BezierUtils;
import mchorse.bbs_mod.utils.keyframes.Keyframe;

public class AngleKeyframeFactory implements IKeyframeFactory<Angle>
{
    private Angle i = new Angle(0, 0);

    @Override
    public Angle fromData(BaseType data)
    {
        Angle angle = new Angle(0, 0);

        if (data.isMap())
        {
            angle.fromData(data.asMap());
        }

        return angle;
    }

    @Override
    public BaseType toData(Angle value)
    {
        MapType data = new MapType();

        value.toData(data);

        return data;
    }

    @Override
    public Angle createEmpty()
    {
        return new Angle(0, 0);
    }

    @Override
    public Angle copy(Angle value)
    {
        return value.copy();
    }

    @Override
    public Angle interpolate(Keyframe<Angle> preA, Keyframe<Angle> a, Keyframe<Angle> b, Keyframe<Angle> postB, IInterp interpolation, float x)
    {
        if (interpolation.has(Interpolations.BEZIER))
        {
            this.i.yaw = (float) BezierUtils.get(
                a.getValue().yaw, b.getValue().yaw,
                a.getTick(), b.getTick(),
                a.getRx(0), a.getRy(0),
                b.getLx(0), b.getLy(0),
                x
            );
            this.i.pitch = (float) BezierUtils.get(
                a.getValue().pitch, b.getValue().pitch,
                a.getTick(), b.getTick(),
                a.getRx(1), a.getRy(1),
                b.getLx(1), b.getLy(1),
                x
            );
            this.i.roll = (float) BezierUtils.get(
                a.getValue().roll, b.getValue().roll,
                a.getTick(), b.getTick(),
                a.getRx(2), a.getRy(2),
                b.getLx(2), b.getLy(2),
                x
            );
            this.i.fov = (float) BezierUtils.get(
                a.getValue().fov, b.getValue().fov,
                a.getTick(), b.getTick(),
                a.getRx(3), a.getRy(3),
                b.getLx(3), b.getLy(3),
                x
            );

            return this.i;
        }

        if (interpolation.has(Interpolations.AUTO) || interpolation.has(Interpolations.AUTO_CLAMPED))
        {
            boolean clamped = interpolation.has(Interpolations.AUTO_CLAMPED);

            this.i.yaw = (float) AutoBezier.get(
                preA.getValue().yaw, a.getValue().yaw, b.getValue().yaw, postB.getValue().yaw,
                preA.getTick(), a.getTick(), b.getTick(), postB.getTick(),
                clamped, x
            );
            this.i.pitch = (float) AutoBezier.get(
                preA.getValue().pitch, a.getValue().pitch, b.getValue().pitch, postB.getValue().pitch,
                preA.getTick(), a.getTick(), b.getTick(), postB.getTick(),
                clamped, x
            );
            this.i.roll = (float) AutoBezier.get(
                preA.getValue().roll, a.getValue().roll, b.getValue().roll, postB.getValue().roll,
                preA.getTick(), a.getTick(), b.getTick(), postB.getTick(),
                clamped, x
            );
            this.i.fov = (float) AutoBezier.get(
                preA.getValue().fov, a.getValue().fov, b.getValue().fov, postB.getValue().fov,
                preA.getTick(), a.getTick(), b.getTick(), postB.getTick(),
                clamped, x
            );

            return this.i;
        }

        return IKeyframeFactory.super.interpolate(preA, a, b, postB, interpolation, x);
    }

    @Override
    public Angle interpolate(Angle preA, Angle a, Angle b, Angle postB, IInterp interpolation, float x)
    {
        this.i.yaw = (float) interpolation.interpolate(IInterp.context.set(preA.yaw, a.yaw, b.yaw, postB.yaw, x));
        this.i.pitch = (float) interpolation.interpolate(IInterp.context.set(preA.pitch, a.pitch, b.pitch, postB.pitch, x));
        this.i.roll = (float) interpolation.interpolate(IInterp.context.set(preA.roll, a.roll, b.roll, postB.roll, x));
        this.i.fov = (float) interpolation.interpolate(IInterp.context.set(preA.fov, a.fov, b.fov, postB.fov, x));

        return this.i;
    }
}
