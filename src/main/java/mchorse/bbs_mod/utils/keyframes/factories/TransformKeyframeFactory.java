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

    /**
     * Interpolate all nine transform components with the keyframes' per-axis
     * bezier handles — the graph editor edits one handle pair per component, so
     * unlike the value-based interpolation path this one can honor them.
     */
    static void bezierLerp(Transform target, Keyframe<? extends Transform> a, Keyframe<? extends Transform> b, float x)
    {
        for (int i = 0; i < Transform.COMPONENTS; i++)
        {
            target.setComponent(i, (float) BezierUtils.get(
                a.getValue().getComponent(i), b.getValue().getComponent(i),
                a.getTick(), b.getTick(),
                a.getRx(i), a.getRy(i),
                b.getLx(i), b.getLy(i),
                x
            ));
        }
    }

    /**
     * Re-branch each r2-folded keyframe's euler toward its predecessor so the
     * channel interpolates the same arcs the removed two-rotation pipeline swept.
     * Values without the fold flag are left untouched (their branch is authored)
     * but still serve as reference anchors.
     */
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

            if (value.foldedRotation && previous != null)
            {
                Matrices.makeEulerContinuousZYX(value.rotate, previous.rotate);
            }

            value.foldedRotation = false;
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
    public void postProcessLoaded(List<Keyframe<Transform>> keyframes)
    {
        restoreRotationContinuity(keyframes);
    }

    @Override
    public boolean additive()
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