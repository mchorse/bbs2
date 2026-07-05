package mchorse.bbs_mod.cubic.model.config;

import mchorse.bbs_mod.cubic.model.ArmorSlot;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;

/**
 * An optional armor/item attachment slot. A null value means the slot
 * isn't configured, which serializes to nothing (see {@link ValueModelConfig}).
 */
public class ValueArmorSlot extends BaseValueBasic<ArmorSlot>
{
    public ValueArmorSlot(String id)
    {
        super(id, null);
    }

    /**
     * Silently unset the slot. Owners whose serialized form omits
     * default-valued properties call this before re-reading data.
     */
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