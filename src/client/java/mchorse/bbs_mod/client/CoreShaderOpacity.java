package mchorse.bbs_mod.client;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.mixin.client.GameRendererInvoker;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceProvider;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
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
        if (reloadRequested && client.gui.overlay() == null)
        {
            reloadRequested = false;

            ((GameRendererInvoker) client.gameRenderer).bbs$loadPrograms(client.getResourceManager());
        }
    }

    public static ResourceProvider wrapFactory(ResourceProvider factory)
    {
        if (BBSSettings.fixCoreShaderOpacity == null || !BBSSettings.fixCoreShaderOpacity.get())
        {
            return factory;
        }

        return (id) ->
        {
            Optional<Resource> resource = factory.getResource(id);

            if (isOpacityShader(id))
            {
                return resource.map((original) -> new Resource(original.source(), () ->
                {
                    try (InputStream stream = original.open())
                    {
                        String source = new String(stream.readAllBytes(), StandardCharsets.UTF_8);

                        return new ByteArrayInputStream(fixOpacity(source).getBytes(StandardCharsets.UTF_8));
                    }
                }, original::metadata));
            }

            return resource;
        };
    }

    private static boolean isOpacityShader(Identifier id)
    {
        if (!id.getNamespace().equals("minecraft") || !id.getPath().endsWith(".fsh"))
        {
            return false;
        }

        String path = id.getPath();

        return path.startsWith("shaders/core/position_")
            || path.startsWith("shaders/core/rendertype_text")
            || path.startsWith("shaders/core/rendertype_entity_translucent")
            || path.equals("shaders/core/particle.fsh")
            || path.equals("shaders/core/rendertype_item_entity_translucent_cull.fsh")
            || path.equals("shaders/core/rendertype_energy_swirl.fsh")
            || path.equals("shaders/core/rendertype_breeze_wind.fsh")
            || path.equals("shaders/core/rendertype_tripwire.fsh");
    }

    public static String fixOpacity(String source)
    {
        return ALPHA_CUTOFF.matcher(source).replaceAll("$1<= 0.0$2");
    }
}
