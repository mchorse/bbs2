package mchorse.bbs_mod.cubic.model.config;

import mchorse.bbs_mod.cubic.ik.ModelIKPhantoms;
import mchorse.bbs_mod.data.IDataSerializable;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;

public class BoneConfig implements IDataSerializable
{
    public static final int DEFAULT_PHANTOM_COLOR = ModelIKPhantoms.defaultColor();

    public boolean hidden;
    public boolean phantom;
    public int phantomColor = DEFAULT_PHANTOM_COLOR;
    public String picking = "";
    public String opposite = "";

    public boolean isDefault()
    {
        return !this.hidden
            && !this.phantom
            && this.phantomColor == DEFAULT_PHANTOM_COLOR
            && this.picking.isEmpty()
            && this.opposite.isEmpty();
    }

    @Override
    public BaseType toData()
    {
        MapType map = new MapType();

        if (this.hidden) map.putBool("hidden", true);
        if (this.phantom) map.putBool("phantom", true);
        if (this.phantomColor != DEFAULT_PHANTOM_COLOR) map.putString("phantom_color", String.format("%06x", this.phantomColor & 0xFFFFFF));
        if (!this.picking.isEmpty()) map.putString("picking", this.picking);
        if (!this.opposite.isEmpty()) map.putString("opposite", this.opposite);

        return map;
    }

    @Override
    public void fromData(BaseType data)
    {
        if (!data.isMap())
        {
            return;
        }

        MapType map = data.asMap();
        Integer color = ModelIKPhantoms.parseHex(map.getString("phantom_color"));

        this.hidden = map.getBool("hidden");
        this.phantom = map.getBool("phantom");
        this.phantomColor = color == null ? DEFAULT_PHANTOM_COLOR : color;
        this.picking = map.getString("picking");
        this.opposite = map.getString("opposite");
    }
}
