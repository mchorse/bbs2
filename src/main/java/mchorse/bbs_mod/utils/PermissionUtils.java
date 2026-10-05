package mchorse.bbs_mod.utils;

import mchorse.bbs_mod.BBSMod;
import net.minecraft.server.MinecraftServer;
import net.minecraft.entity.player.EntityPlayerMP;

public class PermissionUtils
{
    public static boolean arePanelsAllowed(MinecraftServer server, EntityPlayerMP player)
    {
        return server.getWorld(0).getGameRules().getBoolean(BBSMod.BBS_EDITING_RULE) || server.getPlayerList().canSendCommands(player.getGameProfile());
    }
}