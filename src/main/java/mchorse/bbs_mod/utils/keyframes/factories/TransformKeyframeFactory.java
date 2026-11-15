package mchorse.bbs_mod.utils.keyframes.factories;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.utils.interps.IInterp;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.joml.Matrices;
import mchorse.bbs_mod.utils.keyframes.BezierUtils;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.pose.Transform;

import java.util.List;

public class TransformKeyframeFactory implements IKeyframeFactory<Transform>
{
    private Transform i = new Transform();

    static void bezierLerp(Transform target, Keyframe<? extends Transform> a, Keyframe<? extends Transform> b, float x)
    {
        boolean normalize = Transform.isEulerNormalized();

        for (int i = 0; i < Transform.COMPONENTS; i++)
        {
            float aValue = a.getValue().getComponent(i);
            float bValue = b.getValue().getComponent(i);

            if (normalize && i >= 6)
            {
                bValue = Transform.normalizeEuler(aValue, bValue);
            }

            target.setComponent(i, (float) BezierUtils.get(
                aValue, bValue,
                a.getTick(), b.getTick(),
                a.getRx(i), a.getRy(i),
                b.getLx(i), b.getLy(i),
                x
            ));
        }
    }

    static void restoreRotationContinuity(List<? extends Keyframe<? extends Transform>> keyframes)
    {
        Transform previous = null;

        for (Keyframe<? extends Transform> keyframe : keyframes)
        {
            Transform value = keyframe.getValue();

            if (value == null)
            {
                continue;
            }

            if (value.combinedR2 && previous != null)
            {
                Matrices.makeEulerContinuousZYX(value.rotate, previous.rotate);
            }

            value.combinedR2 = false;
            previous = value;
        }
    }

    @Override
    public Transform fromData(BaseType data)
    {
        Transform transform = new Transform();

        if (data.isMap())
        {
            transform.fromData(data.asMap());
        }

        return transform;
    }

    @Override
    public BaseType toData(Transform value)
    {
        return value.toData();
    }

    @Override
    public Transform createEmpty()
    {
        return new Transform();
    }

    @Override
    public Transform copy(Transform value)
    {
        return value.copy();
    }

    @Override
    public void processKeyframes(List<Keyframe<Transform>> keyframes)
    {
        restoreRotationContinuity(keyframes);
    }

    @Override
    public boolean isAdditive()
    {
        return true;
    }

    @Override
    public Transform add(Transform base, Transform delta, float weight)
    {
        base.addOverlay(delta, weight);

        return base;
    }

    @Override
    public Transform blend(Transform base, Transform value, float weight)
    {
        base.lerp(value, weight);

        return base;
    }

    @Override
    public Transform difference(Transform value, Transform base)
    {
        Transform offset = new Transform();

        offset.setOverlay(value, base);

        return offset;
    }

    @Override
    public Transform interpolate(Keyframe<Transform> preA, Keyframe<Transform> a, Keyframe<Transform> b, Keyframe<Transform> postB, IInterp interpolation, float x)
    {
        if (interpolation.has(Interpolations.BEZIER))
        {
            bezierLerp(this.i, a, b, x);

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
    public Transform interpolate(Transform preA, Transform a, Transform b, Transform postB, IInterp interpolation, float x)
    {
        this.i.lerp(preA, a, b, postB, interpolation, x);

        return this.i;
    }
}