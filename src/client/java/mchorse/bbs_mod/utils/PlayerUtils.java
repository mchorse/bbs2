package mchorse.bbs_mod.utils;

import com.mojang.authlib.GameProfile;
import mchorse.bbs_mod.network.ClientNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public class PlayerUtils
{
    public static void teleport(double x, double y, double z, float yaw, float pitch)
    {
        teleport(x, y, z, yaw, yaw, pitch);
    }

    public static void teleport(double x, double y, double z, float yaw, float bodyYaw, float pitch)
    {
        EntityPlayerSP player = Minecraft.getMinecraft().player;

        if (!ClientNetwork.isIsBBSModOnServer())
        {
            String command = "tp " + player.getGameProfile().getName() + " " + x + " " + y + " " + z + " " + yaw + " " + pitch;

            player.sendChatMessage("/" + command);
        }
        else
        {
            ClientNetwork.sendTeleport(x, y, z, yaw, bodyYaw, pitch);
            player.rotationYaw = yaw;
            player.setRotationYawHead(yaw);
            player.renderYawOffset = bodyYaw;
            player.rotationPitch = pitch;
        }
    }

    public static void teleport(double x, double y, double z)
    {
        EntityPlayerSP player = Minecraft.getMinecraft().player;

        if (!ClientNetwork.isIsBBSModOnServer())
        {
            player.sendChatMessage("/tp " + player.getGameProfile().getName() + " " + x + " " + y + " " + z);
        }
        else
        {
            ClientNetwork.sendTeleport(player, x, y, z);
        }
    }

    public static class ProtectedAccess extends EntityPlayer
    {
        public static DataParameter<Byte> getModelParts()
        {
            return PLAYER_MODEL_FLAG;
        }

        public ProtectedAccess(World world, BlockPos pos, float yaw, GameProfile gameProfile)
        {
            super(world, gameProfile);

            this.setLocationAndAngles(pos.getX(), pos.getY(), pos.getZ(), yaw, 0F);
        }

        @Override
        public boolean isSpectator()
        {
            return false;
        }

        @Override
        public boolean isCreative()
        {
            return false;
        }
    }
}