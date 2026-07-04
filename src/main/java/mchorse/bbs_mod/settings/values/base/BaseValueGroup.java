package mchorse.bbs_mod.settings.values.base;

import mchorse.bbs_mod.utils.DataPath;

import java.util.List;

public abstract class BaseValueGroup extends BaseValue
{
    public BaseValueGroup(String id)
    {
        super(id);
    }

    public abstract List<BaseValue> getAll();

    public abstract BaseValue get(String key);

    @Override
    public BaseValue getChild(String id)
    {
        return this.get(id);
    }

    public BaseValue findRecursively(DataPath path)
    {
        BaseValue value = this.get(path.size() <= 0 ? "" : path.strings.get(0));

        if (value == null && !path.strings.isEmpty())
        {
            value = this.searchRecursively(path);
        }

        return value;
    }

    public BaseValue getRecursively(DataPath path)
    {
        BaseValue value = this.findRecursively(path);

        if (value == null)
        {
            throw new IllegalStateException("Property by path " + path + " can't be found!");
        }

        return value;
    }

    private BaseValue searchRecursively(DataPath splits)
    {
        int i = 0;
        BaseValue current = this;

        /* Descend through the generic child hook so embedded keyframe tracks
         * inside factory leaves are just as addressable as group children */
        while (current != null && i < splits.size() - 1)
        {
            i += 1;
            current = current.getChild(splits.strings.get(i));
        }

        return current;
    }

    public abstract void copy(BaseValueGroup group);
}
