package mchorse.bbs_mod.utils.keyframes.factories;

import mchorse.bbs_mod.cubic.data.animation.MolangVector;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.math.Constant;
import mchorse.bbs_mod.math.molang.MolangParser;
import mchorse.bbs_mod.math.molang.expressions.MolangExpression;
import mchorse.bbs_mod.math.molang.expressions.MolangValue;
import mchorse.bbs_mod.utils.interps.IInterp;

/**
 * Keyframe factory for cubic animation channels whose keyframes are three
 * component Molang vectors (translate, scale, rotate). Each component is a
 * Molang expression: constants serialize as plain numbers, anything else as
 * the expression source string, matching the {@code [x, y, z]} tail of the
 * model data format's {@code [timeSeconds, interp, x, y, z]} entry.
 *
 * <p>Like {@link MolangKeyframeFactory}, deserializing an expression needs
 * the parser whose variables the animation runtime updates every frame; the
 * model manager injects it via {@link #setParser(MolangParser)}.</p>
 */
public class MolangVectorKeyframeFactory implements IKeyframeFactory<MolangVector>
{
    /** The per component default (0 for translate/rotate, 1 for scale). */
    private final double defaultValue;

    private MolangParser parser;

    public MolangVectorKeyframeFactory(double defaultValue)
    {
        this.defaultValue = defaultValue;
    }

    public void setParser(MolangParser parser)
    {
        this.parser = parser;
    }

    /**
     * A constant Molang expression wrapping the given number.
     */
    public MolangExpression constant(double value)
    {
        return new MolangValue(this.parser, new Constant(value));
    }

    @Override
    public MolangVector fromData(BaseType data)
    {
        if (data.isList())
        {
            ListType list = data.asList();

            return new MolangVector(
                this.component(list.get(0)),
                this.component(list.get(1)),
                this.component(list.get(2))
            );
        }

        return this.createEmpty();
    }

    private MolangExpression component(BaseType data)
    {
        if (data == null)
        {
            return this.constant(this.defaultValue);
        }

        if (data.isNumeric())
        {
            return this.constant(data.asNumeric().doubleValue());
        }

        if (data.isString() && this.parser != null)
        {
            try
            {
                return this.parser.parseExpression(data.asString());
            }
            catch (Exception e)
            {
                e.printStackTrace();
            }
        }

        return this.constant(this.defaultValue);
    }

    @Override
    public BaseType toData(MolangVector value)
    {
        ListType list = new ListType();

        if (value == null)
        {
            value = this.createEmpty();
        }

        list.add(value.x.toData());
        list.add(value.y.toData());
        list.add(value.z.toData());

        return list;
    }

    @Override
    public MolangVector createEmpty()
    {
        MolangExpression fallback = this.constant(this.defaultValue);

        return new MolangVector(fallback, fallback, fallback);
    }

    @Override
    public MolangVector copy(MolangVector value)
    {
        return value.copy();
    }

    @Override
    public MolangVector interpolate(MolangVector preA, MolangVector a, MolangVector b, MolangVector postB, IInterp interpolation, float x)
    {
        return new MolangVector(
            this.constant(interpolation.interpolate(IInterp.context.set(preA.eval(0), a.eval(0), b.eval(0), postB.eval(0), x))),
            this.constant(interpolation.interpolate(IInterp.context.set(preA.eval(1), a.eval(1), b.eval(1), postB.eval(1), x))),
            this.constant(interpolation.interpolate(IInterp.context.set(preA.eval(2), a.eval(2), b.eval(2), postB.eval(2), x)))
        );
    }
}
