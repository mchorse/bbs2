package mchorse.bbs_mod.utils;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.entity.ActorEntity;
import mchorse.bbs_mod.entity.GunProjectileEntity;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.entity.Entity;

public class PermissionUtils
{
    public static boolean arePanelsAllowed(MinecraftServer server, ServerPlayer player)
    {
        return server.overworld().getGameRules().get(BBSMod.BBS_EDITING_RULE)
            || server.getPlayerList().isOp(new NameAndId(player.getGameProfile()));
    }

    public static CommandSourceStack commandSource(Entity entity)
    {
        if (entity instanceof ServerPlayer player)
        {
            return player.createCommandSourceStack();
        }

        CommandSourceStack source = entity.createCommandSourceStackForNameResolution((ServerLevel) entity.level());

        if (entity instanceof ActorEntity)
        {
            return source.withPermission(LevelBasedPermissionSet.OWNER);
        }
        else if (entity instanceof GunProjectileEntity)
        {
            return source.withPermission(LevelBasedPermissionSet.GAMEMASTER);
        }

        return source;
    }
}
