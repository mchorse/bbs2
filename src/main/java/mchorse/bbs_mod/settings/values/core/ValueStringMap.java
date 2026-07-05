package mchorse.bbs_mod.settings.values.core;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A string to string map that serializes to a {@link MapType} of strings.
 */
public class ValueStringMap extends BaseValueBasic<Map<String, String>>
{
    public ValueStringMap(String id)
    {
        super(id, new LinkedHashMap<>());
    }

    /**
     * Silently empty the map. Owners whose serialized form omits
     * default-valued properties call this before re-reading data.
     */
    public void resetToDefault()
    {
        this.value.clear();
    }

    @Override
    public BaseType toData()
    {
        MapType map = new MapType();

        for (Map.Entry<String, String> entry : this.value.entrySet())
        {
            map.putString(entry.getKey(), entry.getValue());
        }

        return map;
    }

    @Override
    public void fromData(BaseType data)
    {
        this.value.clear();

        if (!data.isMap())
        {
            return;
        }

        MapType map = data.asMap();

        for (String key : map.keys())
        {
            this.value.put(key, map.getString(key));
        }
    }
}