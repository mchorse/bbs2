package mchorse.bbs_mod.utils.optifine;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * The loaded shader pack's options, for addons. OptiFine's options aren't read on 1.12.2,
 * so everything is empty and setting does nothing.
 */
public class ShaderOptions
{
    public static int revision()
    {
        return 0;
    }

    public static Map<String, String> values()
    {
        return Collections.emptyMap();
    }

    public static String get(String optionId)
    {
        return null;
    }

    public static List<String> allowedValues(String optionId)
    {
        return Collections.emptyList();
    }

    public static Map<String, Map<String, String>> profiles()
    {
        return Collections.emptyMap();
    }

    public static String currentProfile()
    {
        return null;
    }

    public static void set(Map<String, String> values, Runnable failed)
    {}
}
