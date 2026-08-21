package mchorse.bbs_mod.data.types;

public abstract class NumericType extends BaseType
{
    /**
     * Magnitude below which a floating-point value is written as a plain {@code 0} in text output.
     * Vanishingly small values (e.g. {@code 1.0E-6}) would otherwise serialize in scientific
     * notation, which isn't valid JSON and clutters the files; anything under this counts as zero.
     */
    public static final double ZERO_EPSILON = 1e-5;

    /**
     * Format a floating-point magnitude for text output, collapsing anything under
     * {@link #ZERO_EPSILON} to {@code "0.0"} (which also sidesteps scientific notation for tiny
     * values). Larger values use the default representation.
     */
    public static String stringify(double value)
    {
        return Math.abs(value) < ZERO_EPSILON ? "0.0" : Double.toString(value);
    }

    public static String stringify(float value)
    {
        return Math.abs(value) < ZERO_EPSILON ? "0.0" : Float.toString(value);
    }

    public boolean boolValue()
    {
        return this.intValue() != 0;
    }

    public byte byteValue()
    {
        return (byte) this.intValue();
    }

    public short shortValue()
    {
        return (short) this.intValue();
    }

    public abstract int intValue();

    public abstract float floatValue();

    public abstract long longValue();

    public abstract double doubleValue();
}