package mchorse.bbs_mod.client;

import mchorse.bbs_mod.BBSSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import java.util.regex.Pattern;

public class CoreShaderOpacity
{
    private static final Pattern ALPHA_CUTOFF = Pattern.compile("(\\bif\\s*\\(\\s*(?:color\\.a|opacity)\\s*)<\\s*0\\.1(\\s*\\)\\s*\\{\\s*discard\\s*;\\s*\\})");

    private static boolean reloadRequested;

    public static void requestReload()
    {
        reloadRequested = true;
    }

    public static void reloadIfRequested(Minecraft client)
    {
        if (reloadRequested && client.gui.overlay() == null)
        {
            reloadRequested = false;

            client.reloadResourcePacks();
        }
    }

    public static String fixOpacity(Identifier location, String source)
    {
        return BBSSettings.fixCoreShaderOpacity != null && BBSSettings.fixCoreShaderOpacity.get() && isOpacityShader(location) ? fixOpacity(source) : source;
    }

    private static boolean isOpacityShader(Identifier id)
    {
        String namespace = id.getNamespace();
        String path = id.getPath();

        if (namespace.equals("minecraft"))
        {
            return path.equals("shaders/core/particle.fsh")
                || path.equals("shaders/core/text.fsh");
        }

        if (namespace.equals("bbs"))
        {
            return path.equals("shaders/core/model.fsh")
                || path.equals("shaders/core/unlit.fsh")
                || path.equals("shaders/core/particles.fsh")
                || path.equals("shaders/core/picker_models.fsh")
                || path.equals("shaders/core/picker_billboard.fsh")
                || path.equals("shaders/core/picker_billboard_no_shading.fsh")
                || path.equals("shaders/core/picker_particles.fsh")
                || path.equals("shaders/core/picker_native.fsh");
        }

        return false;
    }

    public static String fixOpacity(String source)
    {
        return ALPHA_CUTOFF.matcher(source).replaceAll("$1<= 0.0$2");
    }
}
