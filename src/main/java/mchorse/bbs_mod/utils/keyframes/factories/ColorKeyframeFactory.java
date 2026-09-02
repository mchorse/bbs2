package mchorse.bbs_mod.utils.keyframes.factories;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.IntType;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.interps.AutoBezier;
import mchorse.bbs_mod.utils.interps.IInterp;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.BezierUtils;
import mchorse.bbs_mod.utils.keyframes.Keyframe;

public class ColorKeyframeFactory implements IKeyframeFactory<Color>, IKeyframeFlippable<Color>
{
    private Color i = new Color();

    private static void bezierLerp(Color target, Keyframe<Color> a, Keyframe<Color> b, float x)
    {
        for (int i = 0; i < Color.COMPONENTS; i++)
        {
            target.setComponent(i, MathUtils.clamp((float) BezierUtils.get(
                a.getValue().getComponent(i), b.getValue().getComponent(i),
                a.getTick(), b.getTick(),
                a.getRx(i), a.getRy(i),
                b.getLx(i), b.getLy(i),
                x
            ), 0F, 1F));
        }
    }

    @Override
    public Color fromData(BaseType data)
    {
        if (!data.isNumeric())
        {
            return new Color();
        }

        return Color.rgba(data.asNumeric().intValue());
    }

    @Override
    public BaseType toData(Color value)
    {
        return new IntType(value.getARGBColor());
    }

    @Override
    public Color createEmpty()
    {
        return new Color().set(Colors.WHITE);
    }

    @Override
    public Color copy(Color value)
    {
        return value.copy();
    }

    @Override
    public void flip(Keyframe<Color> keyframe)
    {
        Color color = keyframe.getValue();

        color.r = 1F - color.r;
        color.g = 1F - color.g;
        color.b = 1F - color.b;

        for (int axis = 0; axis < 3; axis++)
        {
            float ly = keyframe.getLy(axis);
            float ry = keyframe.getRy(axis);

            if (ly != 0F) keyframe.setLy(axis, -ly);
            if (ry != 0F) keyframe.setRy(axis, -ry);
        }
    }

    @Override
    public Color interpolate(Keyframe<Color> preA, Keyframe<Color> a, Keyframe<Color> b, Keyframe<Color> postB, IInterp interpolation, float x)
    {
        if (interpolation.has(Interpolations.BEZIER))
        {
            bezierLerp(this.i, a, b, x);

            return this.i;
        }

        if (interpolation.has(Interpolations.AUTO) || interpolation.has(Interpolations.AUTO_CLAMPED))
        {
            boolean clamped = interpolation.has(Interpolations.AUTO_CLAMPED);

            for (int i = 0; i < Color.COMPONENTS; i++)
            {
                this.i.setComponent(i, MathUtils.clamp((float) AutoBezier.get(
                    preA.getValue().getComponent(i), a.getValue().getComponent(i),
                    b.getValue().getComponent(i), postB.getValue().getComponent(i),
                    preA.getTick(), a.getTick(), b.getTick(), postB.getTick(),
                    clamped, x
                ), 0F, 1F));
            }

            return this.i;
        }

        return IKeyframeFactory.super.interpolate(preA, a, b, postB, interpolation, x);
    }

    @Override
    public Color interpolate(Color preA, Color a, Color b, Color postB, IInterp interpolation, float x)
    {
        this.i.r = MathUtils.clamp((float) interpolation.interpolate(IInterp.context.set(preA.r, a.r, b.r, postB.r, x)), 0F, 1F);
        this.i.g = MathUtils.clamp((float) interpolation.interpolate(IInterp.context.set(preA.g, a.g, b.g, postB.g, x)), 0F, 1F);
        this.i.b = MathUtils.clamp((float) interpolation.interpolate(IInterp.context.set(preA.b, a.b, b.b, postB.b, x)), 0F, 1F);
        this.i.a = MathUtils.clamp((float) interpolation.interpolate(IInterp.context.set(preA.a, a.a, b.a, postB.a, x)), 0F, 1F);

        return this.i;
    }
}