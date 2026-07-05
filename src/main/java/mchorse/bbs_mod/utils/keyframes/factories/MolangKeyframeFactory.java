package mchorse.bbs_mod.utils.keyframes.factories;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.DoubleType;
import mchorse.bbs_mod.math.Constant;
import mchorse.bbs_mod.math.molang.MolangParser;
import mchorse.bbs_mod.math.molang.expressions.MolangExpression;
import mchorse.bbs_mod.math.molang.expressions.MolangValue;
import mchorse.bbs_mod.utils.interps.IInterp;

/**
 * Keyframe factory for cubic animation channels whose values are Molang
 * expressions. Constants serialize as plain numbers, anything else as the
 * expression source string.
 *
 * <p>Deserializing an expression needs the parser whose variables the
 * animation runtime updates every frame; the model manager injects its
 * parser via {@link #setParser(MolangParser)} at client init, before any
 * animation data flows through this factory.</p>
 */
public class MolangKeyframeFactory implements IKeyframeFactory<MolangExpression>
{
    private MolangParser parser;

    public void setParser(MolangParser parser)
    {
        this.parser = parser;
    }

    @Override
    public MolangExpression fromData(BaseType data)
    {
        if (data.isNumeric())
        {
            return new MolangValue(this.parser, new Constant(data.asNumeric().doubleValue()));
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

        return MolangParser.ZERO;
    }

    @Override
    public BaseType toData(MolangExpression value)
    {
        return value == null ? new DoubleType(0D) : value.toData();
    }

    @Override
    public MolangExpression createEmpty()
    {
        return MolangParser.ZERO;
    }

    @Override
    public MolangExpression copy(MolangExpression value)
    {
        /* expressions are structurally immutable once parsed, so they can be shared */
        return value;
    }

    @Override
    public boolean compare(Object a, Object b)
    {
        if (a instanceof MolangExpression expressionA && b instanceof MolangExpression expressionB)
        {
            return expressionA.toString().equals(expressionB.toString());
        }

        return IKeyframeFactory.super.compare(a, b);
    }

    @Override
    public MolangExpression interpolate(MolangExpression preA, MolangExpression a, MolangExpression b, MolangExpression postB, IInterp interpolation, float x)
    {
        double value = interpolation.interpolate(IInterp.context.set(preA.get(), a.get(), b.get(), postB.get(), x));

        return new MolangValue(this.parser, new Constant(value));
    }

    @Override
    public double getY(MolangExpression value)
    {
        return MolangExpression.isExpressionConstant(value) ? value.get() : 0D;
    }

    @Override
    public Object yToValue(double y)
    {
        return new MolangValue(this.parser, new Constant(y));
    }
}