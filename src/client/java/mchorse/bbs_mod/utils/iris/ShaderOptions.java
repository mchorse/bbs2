package mchorse.bbs_mod.utils.iris;

import mchorse.bbs_mod.client.BBSRendering;
import net.minecraft.client.MinecraftClient;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The loaded shader pack's options, for addons and the editor: reading them, the values they
 * allow, the pack's profiles, and setting them. Free of Iris types, so it can be used with Iris
 * missing (everything is empty then and setting does nothing).
 *
 * <p>Options the pack turned into uniforms ({@link ShaderCurves}) are set at once; the rest
 * with one reload of the pack, done at the start of the next frame rather than in the middle
 * of input handling, where a long compile could time out the connection to the server.</p>
 */
public class ShaderOptions
{
    /** Counts the option changes made here, to tell anything that depends on them */
    private static int revision;

    public static int revision()
    {
        return revision;
    }

    public static Map<String, String> values()
    {
        return BBSRendering.isIrisPresent() ? IrisUtils.getAppliedOptions() : Collections.emptyMap();
    }

    /** An option's applied value ("true"/"false" for a switch), or null */
    public static String get(String optionId)
    {
        return values().get(optionId);
    }

    public static List<String> allowedValues(String optionId)
    {
        return BBSRendering.isIrisPresent() ? IrisUtils.getAllowedValues(optionId) : Collections.emptyList();
    }

    public static Map<String, Map<String, String>> profiles()
    {
        return BBSRendering.isIrisPresent() ? IrisUtils.getProfiles() : Collections.emptyMap();
    }

    /**
     * The profile the applied options match, the way Iris finds it: the one that sets the most
     * options goes first. Null when none matches.
     */
    public static String currentProfile()
    {
        Map<String, Map<String, String>> profiles = profiles();
        Map<String, String> values = values();
        List<String> order = new ArrayList<>(profiles.keySet());

        order.sort(Comparator.comparingInt((profile) -> -profiles.get(profile).size()));

        for (String profile : order)
        {
            boolean matches = true;

            for (Map.Entry<String, String> entry : profiles.get(profile).entrySet())
            {
                String value = values.get(entry.getKey());

                if (value != null && !value.equals(entry.getValue()))
                {
                    matches = false;

                    break;
                }
            }

            if (matches)
            {
                return profile;
            }
        }

        return null;
    }

    /**
     * Set the options: the ones the pack turned into uniforms at once, the rest in one reload.
     * The failure callback runs (on the render thread) when the pack couldn't be reloaded.
     */
    public static void set(Map<String, String> values, Runnable failed)
    {
        if (!BBSRendering.isIrisPresent() || values.isEmpty())
        {
            return;
        }

        Map<String, String> applied = values();
        Map<String, String> live = new HashMap<>();
        Map<String, String> reload = new HashMap<>();

        for (Map.Entry<String, String> entry : values.entrySet())
        {
            String current = applied.get(entry.getKey());

            if (current == null || current.equals(entry.getValue()))
            {
                continue;
            }

            if (ShaderCurves.variableMap.containsKey(entry.getKey()))
            {
                live.put(entry.getKey(), entry.getValue());
            }
            else
            {
                reload.put(entry.getKey(), entry.getValue());
            }
        }

        if (live.isEmpty() && reload.isEmpty())
        {
            return;
        }

        revision += 1;

        MinecraftClient.getInstance().send(() ->
        {
            try
            {
                if (!live.isEmpty())
                {
                    IrisUtils.setOptionsLive(live);
                }

                if (!reload.isEmpty())
                {
                    IrisUtils.applyOptions(reload);
                }
            }
            catch (Exception e)
            {
                e.printStackTrace();

                if (failed != null)
                {
                    failed.run();
                }
            }
        });
    }
}
