package mchorse.bbs_mod.audio;

import mchorse.bbs_mod.data.IDataSerializable;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.utils.colors.Colors;

public class ColorCode implements IDataSerializable<ListType>
{
    public float start;
    public float end;
    public int color;

    public static ColorCode create(float time)
    {
        ColorCode code = new ColorCode();

        code.start = time;
        code.end = time + 0.3F;
        code.color = Colors.HSVtoRGB((float) Math.random(), 1F, 1F).getRGBColor();

        return code;
    }

    public ColorCode()
    {}

    public ColorCode copy()
    {
        ColorCode code = new ColorCode();

        code.start = this.start;
        code.end = this.end;
        code.color = this.color;

        return code;
    }

    public boolean matches(ColorCode other)
    {
        return other != null && this.start == other.start && this.end == other.end && this.color == other.color;
    }

    public boolean isInside(float time)
    {
        return time >= this.start && time < this.end;
    }

    @Override
    public ListType toData()
    {
        ListType list = new ListType();

        list.addFloat(this.start);
        list.addFloat(this.end);
        list.addInt(this.color);

        return list;
    }

    @Override
    public void fromData(ListType data)
    {
        if (data.size() >= 3)
        {
            this.start = data.getFloat(0);
            this.end = data.getFloat(1);
            this.color = data.getInt(2);
        }
    }
}