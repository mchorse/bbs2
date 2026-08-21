package mchorse.bbs_mod.settings.values.core;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;

import java.util.ArrayList;
import java.util.List;

public class ValueStringList extends BaseValueBasic<List<String>>
{
    public ValueStringList(String id)
    {
        super(id, new ArrayList<>());
    }

    public void resetToDefault()
    {
        this.value.clear();
    }

    @Override
    public BaseType toData()
    {
        ListType list = new ListType();

        for (String string : this.value)
        {
            list.addString(string);
        }

        return list;
    }

    @Override
    public void fromData(BaseType data)
    {
        this.value.clear();

        if (!data.isList())
        {
            return;
        }

        for (BaseType type : data.asList())
        {
            if (type.isString())
            {
                this.value.add(type.asString());
            }
        }
    }
}