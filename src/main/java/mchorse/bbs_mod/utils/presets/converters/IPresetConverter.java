package mchorse.bbs_mod.utils.presets.converters;

import mchorse.bbs_mod.data.types.MapType;

public interface IPresetConverter
{
    public boolean isOld(MapType data);

    public MapType convert(MapType data);
}
