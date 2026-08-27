package mchorse.bbs_mod.audio;

import mchorse.bbs_mod.data.IDataSerializable;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class ColorCodes implements IDataSerializable<ListType>, Iterable<ColorCode>
{
    private final List<ColorCode> codes = new ArrayList<>();

    public ColorCodes()
    {}

    public ColorCodes copy()
    {
        ColorCodes copy = new ColorCodes();

        copy.set(this);

        return copy;
    }

    public void set(ColorCodes other)
    {
        this.codes.clear();

        for (ColorCode code : other.codes)
        {
            this.codes.add(code.copy());
        }
    }

    public boolean matches(ColorCodes other)
    {
        if (other == null || this.codes.size() != other.codes.size())
        {
            return false;
        }

        for (int i = 0; i < this.codes.size(); i++)
        {
            if (!this.codes.get(i).matches(other.codes.get(i)))
            {
                return false;
            }
        }

        return true;
    }

    public ColorCode at(float time)
    {
        for (ColorCode code : this.codes)
        {
            if (code.isInside(time))
            {
                return code;
            }
        }

        return null;
    }

    public void shift(float cursor, float duration)
    {
        for (ColorCode code : this.codes)
        {
            if (code.start >= cursor)
            {
                code.start += duration;
                code.end += duration;
            }
            else if (code.end > cursor)
            {
                code.end += duration;
            }
        }
    }

    public ColorCode add(ColorCode code)
    {
        this.codes.add(code);

        return code;
    }

    public ColorCode add(float time)
    {
        return this.add(ColorCode.create(time));
    }

    public void remove(ColorCode code)
    {
        this.codes.remove(code);
    }

    public void clear()
    {
        this.codes.clear();
    }

    public ColorCode get(int index)
    {
        return this.codes.get(index);
    }

    public int size()
    {
        return this.codes.size();
    }

    public int indexOf(ColorCode code)
    {
        return this.codes.indexOf(code);
    }

    public boolean isEmpty()
    {
        return this.codes.isEmpty();
    }

    @Override
    public Iterator<ColorCode> iterator()
    {
        return this.codes.iterator();
    }

    @Override
    public ListType toData()
    {
        ListType data = new ListType();

        for (ColorCode code : this.codes)
        {
            data.add(code.toData());
        }

        return data;
    }

    @Override
    public void fromData(ListType data)
    {
        this.codes.clear();

        for (BaseType type : data)
        {
            if (!type.isList())
            {
                continue;
            }

            ColorCode code = new ColorCode();

            code.fromData(type.asList());
            this.codes.add(code);
        }
    }
}
