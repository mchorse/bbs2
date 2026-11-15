package mchorse.bbs_mod.utils.keyframes.factories;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.utils.interps.IInterp;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.pose.PoseTransform;
import mchorse.bbs_mod.utils.pose.Transform;

import java.util.List;

public class PoseTransformKeyframeFactory implements IKeyframeFactory<PoseTransform>, IKeyframeFlippable<PoseTransform>
{
    private PoseTransform i = new PoseTransform();

    @Override
    public PoseTransform fromData(BaseType data)
    {
        PoseTransform transform = new PoseTransform();

        if (data.isMap())
        {
            transform.fromData(data.asMap());
        }

        return transform;
    }

    @Override
    public BaseType toData(PoseTransform value)
    {
        return value.toData();
    }

    @Override
    public PoseTransform createEmpty()
    {
        return new PoseTransform();
    }

    @Override
    public PoseTransform copy(PoseTransform value)
    {
        return (PoseTransform) value.copy();
    }

    @Override
    public void flip(Keyframe<PoseTransform> keyframe)
    {
        PoseTransform transform = keyframe.getValue();

        if (transform != null)
        {
            transform.flip();
        }

        for (int axis : Transform.FLIPPED_COMPONENTS)
        {
            float ly = keyframe.getLy(axis);
            float ry = keyframe.getRy(axis);

            if (ly != 0F) keyframe.setLy(axis, -ly);
            if (ry != 0F) keyframe.setRy(axis, -ry);
        }
    }

    @Override
    public void processKeyframes(List<Keyframe<PoseTransform>> keyframes)
    {
        TransformKeyframeFactory.restoreRotationContinuity(keyframes);
    }

    @Override
    public boolean isAdditive()
    {
        return true;
    }

    @Override
    public PoseTransform add(PoseTransform base, PoseTransform delta, float weight)
    {
        base.addOverlay(delta, weight);

        return base;
    }

    @Override
    public PoseTransform blend(PoseTransform base, PoseTransform value, float weight)
    {
        base.lerp(value, weight);

        return base;
    }

    @Override
    public PoseTransform difference(PoseTransform value, PoseTransform base)
    {
        PoseTransform offset = new PoseTransform();

        offset.setOverlay(value, base);

        return offset;
    }

    @Override
    public PoseTransform interpolate(Keyframe<PoseTransform> preA, Keyframe<PoseTransform> a, Keyframe<PoseTransform> b, Keyframe<PoseTransform> postB, IInterp interpolation, float x)
    {
        if (interpolation.has(Interpolations.BEZIER))
        {
            TransformKeyframeFactory.bezierLerp(this.i, a, b, x);

            this.i.lerpExtras(preA.getValue(), a.getValue(), b.getValue(), postB.getValue(), interpolation, x);

            return this.i;
        }

        if (interpolation.has(Interpolations.AUTO) || interpolation.has(Interpolations.AUTO_CLAMPED))
        {
            this.i.autoLerp(
                preA.getValue(), a.getValue(), b.getValue(), postB.getValue(),
                preA.getTick(), a.getTick(), b.getTick(), postB.getTick(),
                interpolation.has(Interpolations.AUTO_CLAMPED), x
            );

            return this.i;
        }

        return IKeyframeFactory.super.interpolate(preA, a, b, postB, interpolation, x);
    }

    @Override
    public PoseTransform interpolate(PoseTransform preA, PoseTransform a, PoseTransform b, PoseTransform postB, IInterp interpolation, float x)
    {
        this.i.lerp(preA, a, b, postB, interpolation, x);

        return this.i;
    }
}
