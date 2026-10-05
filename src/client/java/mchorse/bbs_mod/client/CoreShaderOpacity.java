package mchorse.bbs_mod.client;

import mchorse.bbs_mod.BBSSettings;
import net.minecraft.client.Minecraft;
import java.util.regex.Pattern;

public class CoreShaderOpacity
{
    private static final Pattern ALPHA_CUTOFF = Pattern.compile("(\\bif\\s*\\(\\s*color\\.a\\s*)<\\s*0\\.1(\\s*\\)\\s*\\{\\s*discard\\s*;\\s*\\})");

    private static boolean reloadRequested;

    public static void requestReload()
    {
        reloadRequested = true;
    }

    public static void reloadIfRequested(Minecraft client)
    {
        if (reloadRequested)
        {
            reloadRequested = false;
            BBSShaders.setup();
        }
    }

    public static String fixOpacity(String source)
    {
        return BBSSettings.fixCoreShaderOpacity != null && BBSSettings.fixCoreShaderOpacity.get() ? ALPHA_CUTOFF.matcher(source).replaceAll("$1<= 0.0$2") : source;
    }
}
