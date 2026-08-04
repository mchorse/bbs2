package mchorse.bbs_mod.data.types;

import mchorse.bbs_mod.data.storage.DataStorageReadContext;
import mchorse.bbs_mod.data.storage.DataStorageWriteContext;

import java.io.IOException;

public class DoubleType extends NumericType
{
    public double value;

    public DoubleType()
    {}

    public DoubleType(double value)
    {
        this.value = value;
    }

    /* Numeric type implementation */

    @Override
    public int intValue()
    {
        return (int) this.value;
    }

    @Override
    public float floatValue()
    {
        return (float) this.value;
    }

    @Override
    public long longValue()
    {
        return (long) this.value;
    }

    @Override
    public double doubleValue()
    {
        return this.value;
    }

    /* BaseType implementation */

    @Override
    public byte getTypeId()
    {
        return BaseType.TYPE_DOUBLE;
    }

    @Override
    public BaseType copy()
    {
        return new DoubleType(this.value);
    }

    @Override
    public void read(DataStorageReadContext context) throws IOException
    {
        this.value = context.in.readDouble();
    }

    @Override
    public void write(DataStorageWriteContext context) throws IOException
    {
        context.out.writeDouble(this.value);
    }

    @Override
    public boolean equals(Object obj)
    {
        if (obj instanceof DoubleType)
        {
            return this.value == ((DoubleType) obj).value;
        }

        return super.equals(obj);
    }

    @Override
    public String toString()
    {
        return stringify(this.value) + "d";
    }
}