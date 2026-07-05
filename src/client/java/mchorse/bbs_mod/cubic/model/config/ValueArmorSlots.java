package mchorse.bbs_mod.cubic.model.config;

import mchorse.bbs_mod.cubic.model.ArmorSlot;
import mchorse.bbs_mod.settings.values.core.ValueList;

import java.util.ArrayList;
import java.util.List;

/**
 * A variable length list of armor/item attachment slots (held item hosts).
 */
public class ValueArmorSlots extends ValueList<ValueArmorSlot>
{
    public ValueArmorSlots(String id)
    {
        super(id);
    }

    public List<ArmorSlot> getSlots()
    {
        List<ArmorSlot> slots = new ArrayList<>();

        for (ValueArmorSlot value : this.list)
        {
            if (value.get() != null)
            {
                slots.add(value.get());
            }
        }

        return slots;
    }

    /**
     * Silently empty the list. Owners whose serialized form omits
     * default-valued properties call this before re-reading data.
     */
    public void resetToDefault()
    {
        this.list.clear();
    }

    @Override
    protected ValueArmorSlot create(String id)
    {
        return new ValueArmorSlot(id);
    }
}