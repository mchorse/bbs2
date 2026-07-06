package mchorse.bbs_mod.cubic.data.animation;

import mchorse.bbs_mod.math.molang.MolangParser;
import mchorse.bbs_mod.math.molang.expressions.MolangExpression;

/**
 * A three component vector of Molang expressions — the value stored by a
 * cubic animation channel's keyframe (translate, scale or rotate). Each
 * component is an independent Molang expression, so procedural gecko
 * animations (e.g. {@code math.sin(query.anim_time)}) survive a round trip.
 *
 * <p>The three axes share a single keyframe (one time, one interpolation),
 * which is exactly how the model data format stores them: one
 * {@code [timeSeconds, interp, x, y, z]} entry per keyframe.</p>
 */
public class MolangVector
{
    public MolangExpression x;
    public MolangExpression y;
    public MolangExpression z;

    public MolangVector()
    {
        this(MolangParser.ZERO, MolangParser.ZERO, MolangParser.ZERO);
    }

    public MolangVector(MolangExpression x, MolangExpression y, MolangExpression z)
    {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    /**
     * The Molang expression driving the given axis (0 = x, 1 = y, 2 = z).
     */
    public MolangExpression get(int axis)
    {
        return axis == 0 ? this.x : (axis == 1 ? this.y : this.z);
    }

    /**
     * Evaluate the given axis to a number (0 if the expression is missing).
     */
    public double eval(int axis)
    {
        MolangExpression expression = this.get(axis);

        return expression == null ? 0D : expression.get();
    }

    /**
     * Expressions are structurally immutable once parsed, so a shallow copy
     * that shares the component expressions is safe.
     */
    public MolangVector copy()
    {
        return new MolangVector(this.x, this.y, this.z);
    }

    @Override
    public boolean equals(Object obj)
    {
        if (this == obj)
        {
            return true;
        }

        if (obj instanceof MolangVector vector)
        {
            return this.same(this.x, vector.x) && this.same(this.y, vector.y) && this.same(this.z, vector.z);
        }

        return false;
    }

    private boolean same(MolangExpression a, MolangExpression b)
    {
        return a == b || (a != null && b != null && a.toString().equals(b.toString()));
    }
}
