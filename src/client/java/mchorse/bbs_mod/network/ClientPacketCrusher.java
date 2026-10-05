package mchorse.bbs_mod.network;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.ResourceLocation;

public class ClientPacketCrusher extends PacketCrusher
{
    @Override
    protected void sendBuffer(EntityPlayer entity, ResourceLocation identifier, PacketBuffer buf)
    {
        Network.sendToServer(identifier, buf);
    }
}