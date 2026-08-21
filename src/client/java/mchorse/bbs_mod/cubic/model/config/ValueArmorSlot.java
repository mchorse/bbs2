package mchorse.bbs_mod.cubic.model.config;

import mchorse.bbs_mod.cubic.model.ArmorSlot;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;

public class ValueArmorSlot extends BaseValueBasic<ArmorSlot>
{
    public ValueArmorSlot(String id)
    {
        super(id, null);
    }

    public void resetToDefault()
    {
        this.value = null;
    }

    @Override
    public BaseType toData()
    {
        return this.value == null ? new MapType() : this.value.toData();
    }

    @Override
    public void fromData(BaseType data)
    {
        ArmorSlot slot = new ArmorSlot();

        slot.fromData(data);

        this.value = slot;
    }
}