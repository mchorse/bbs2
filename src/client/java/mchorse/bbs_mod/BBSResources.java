package mchorse.bbs_mod;

import mchorse.bbs_mod.utils.watchdog.WatchDog;
import mchorse.bbs_mod.data.MinecraftData;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import java.io.File;

public class BBSResources
{
    private static WatchDog watchDog;

    public static void init()
    {
        setupWatchdog();

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> MinecraftData.withRegistries(handler.registryAccess(), () -> BBSModClient.getFormCategories().setup()));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> MinecraftData.withRegistries(handler.registryAccess(), () -> BBSModClient.getFormCategories().releaseWorld()));
    }

    public static void setupWatchdog()
    {
        File assetsFolder = BBSMod.getAssetsFolder();

        watchDog = new WatchDog(assetsFolder, false, (runnable) -> Minecraft.getInstance().execute(runnable));
        watchDog.getProxy().register(BBSModClient.getTextures());
        watchDog.getProxy().register(BBSModClient.getModels());
        watchDog.getProxy().register(BBSModClient.getSounds());
        watchDog.getProxy().register(BBSModClient.getFonts());
        watchDog.getProxy().register(BBSModClient.getFormCategories());

        watchDog.start();
    }

    public static void stopWatchdog()
    {
        if (watchDog != null)
        {
            watchDog.stop();
            watchDog = null;
        }
    }

    public static WatchDog getWatchDog()
    {
        return watchDog;
    }

    public static void tick()
    {
        if (watchDog != null)
        {
            watchDog.getProxy().tick();
        }
    }
}
