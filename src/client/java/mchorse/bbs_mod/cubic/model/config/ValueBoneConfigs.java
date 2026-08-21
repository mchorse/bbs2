package mchorse.bbs_mod.cubic.model.config;

import mchorse.bbs_mod.cubic.ik.ModelIKPhantoms;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

public class ValueBoneConfigs extends BaseValueBasic<Map<String, BoneConfig>>
{
    private static final String LEGACY_HIDDEN = "disabledBones";
    private static final String LEGACY_PHANTOMS = "phantom_groups";
    private static final String LEGACY_PICKING = "picking_overrides";
    private static final String LEGACY_OPPOSITES = "flipped_parts";

    public ValueBoneConfigs(String id)
    {
        super(id, new LinkedHashMap<>());
    }

    public void resetToDefault()
    {
        this.value.clear();
    }

    public boolean isEmpty()
    {
        return this.value.isEmpty();
    }

    public BoneConfig getBone(String bone)
    {
        return this.value.get(bone);
    }

    public BoneConfig getOrCreate(String bone)
    {
        return this.value.computeIfAbsent(bone, (key) -> new BoneConfig());
    }

    public void clean(String bone)
    {
        BoneConfig config = this.value.get(bone);

        if (config != null && config.isDefault())
        {
            this.value.remove(bone);
        }
    }

    public boolean isHidden(String bone)
    {
        BoneConfig config = this.value.get(bone);

        return config != null && config.hidden;
    }

    public String getPicking(String bone)
    {
        BoneConfig config = this.value.get(bone);

        return config == null || config.picking.trim().isEmpty() ? bone : config.picking;
    }

    public Map<String, String> getFlippedParts()
    {
        Map<String, String> flipped = new HashMap<>();

        for (Map.Entry<String, BoneConfig> entry : this.value.entrySet())
        {
            String opposite = entry.getValue().opposite;

            if (!opposite.trim().isEmpty())
            {
                flipped.put(entry.getKey(), opposite);
            }
        }

        return flipped;
    }

    public boolean hasPhantoms()
    {
        for (BoneConfig config : this.value.values())
        {
            if (config.phantom)
            {
                return true;
            }
        }

        return false;
    }

    public void rename(String from, String to)
    {
        /* rebuilt rather than re-keyed in place so the renamed bone keeps its slot in the order */
        Map<String, BoneConfig> renamed = new LinkedHashMap<>();

        for (Map.Entry<String, BoneConfig> entry : this.value.entrySet())
        {
            BoneConfig config = entry.getValue();

            if (config.picking.equals(from))
            {
                config.picking = to;
            }

            if (config.opposite.equals(from))
            {
                config.opposite = to;
            }

            renamed.put(entry.getKey().equals(from) ? to : entry.getKey(), config);
        }

        this.value.clear();
        this.value.putAll(renamed);
    }

    @Override
    public BaseType toData()
    {
        MapType map = new MapType();

        for (Map.Entry<String, BoneConfig> entry : this.value.entrySet())
        {
            BoneConfig config = entry.getValue();

            if (!config.isDefault())
            {
                map.put(entry.getKey(), config.toData());
            }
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

        for (Map.Entry<String, BaseType> entry : data.asMap())
        {
            BoneConfig config = new BoneConfig();

            config.fromData(entry.getValue());

            if (!config.isDefault())
            {
                this.value.put(entry.getKey(), config);
            }
        }
    }

    public void migrate(MapType data)
    {
        for (BaseType bone : data.getList(LEGACY_HIDDEN))
        {
            if (bone.isString())
            {
                this.getOrCreate(bone.asString()).hidden = true;
            }
        }

        for (Map.Entry<String, BaseType> entry : data.getMap(LEGACY_PHANTOMS))
        {
            BoneConfig config = this.getOrCreate(entry.getKey());
            /* the color used to be a hex string whose empty value meant "the default green" */
            Integer color = entry.getValue().isString() ? ModelIKPhantoms.parseHex(entry.getValue().asString()) : null;

            config.phantom = true;

            if (color != null)
            {
                config.phantomColor = color;
            }
        }

        for (Map.Entry<String, BaseType> entry : data.getMap(LEGACY_PICKING))
        {
            if (entry.getValue().isString())
            {
                this.getOrCreate(entry.getKey()).picking = entry.getValue().asString();
            }
        }

        for (Map.Entry<String, BaseType> entry : data.getMap(LEGACY_OPPOSITES))
        {
            if (entry.getValue().isString())
            {
                this.getOrCreate(entry.getKey()).opposite = entry.getValue().asString();
            }
        }
    }
}
