package mchorse.bbs_mod.utils;

import net.minecraft.util.ResourceLocation;

public class IdentifierUtils
{
    public static ResourceLocation parse(String value)
    {
        if (value == null || !value.matches("([a-z0-9_.-]+:)?[a-z0-9/._-]+"))
        {
            return null;
        }

        return new ResourceLocation(value);
    }
}
