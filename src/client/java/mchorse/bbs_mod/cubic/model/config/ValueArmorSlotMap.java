package mchorse.bbs_mod.cubic.model.config;

import mchorse.bbs_mod.cubic.model.ArmorType;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValueGroup;

/**
 * Armor attachment slots keyed by {@link ArmorType}. Every type has a fixed
 * child value; unset slots are skipped when serializing.
 */
public class ValueArmorSlotMap extends ValueGroup
{
    public ValueArmorSlotMap(String id)
    {
        super(id);

        for (ArmorType type : ArmorType.values())
        {
            this.add(new ValueArmorSlot(type.name().toLowerCase()));
        }
    }

    public ValueArmorSlot getSlot(ArmorType type)
    {
        return (ValueArmorSlot) this.get(type.name().toLowerCase());
    }

    public boolean hasAny()
    {
        for (ArmorType type : ArmorType.values())
        {
            if (this.getSlot(type).get() != null)
            {
                return true;
            }
        }

        return false;
    }

    /**
     * Silently unset every slot. Owners whose serialized form omits
     * default-valued properties call this before re-reading data.
     */
    public void resetToDefault()
    {
        for (ArmorType type : ArmorType.values())
        {
            this.getSlot(type).resetToDefault();
        }
    }

    @Override
    protected boolean canPersist(BaseValue value)
    {
        return value instanceof ValueArmorSlot slot && slot.get() != null;
    }
}