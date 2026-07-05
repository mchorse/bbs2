package mchorse.bbs_mod.settings.values.core;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;

import java.util.ArrayList;
import java.util.List;

/**
 * An ordered list of plain strings that serializes to a string {@link ListType}.
 */
public class ValueStringList extends BaseValueBasic<List<String>>
{
    public ValueStringList(String id)
    {
        super(id, new ArrayList<>());
    }

    /**
     * Silently empty the list. Owners whose serialized form omits
     * default-valued properties call this before re-reading data.
     */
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