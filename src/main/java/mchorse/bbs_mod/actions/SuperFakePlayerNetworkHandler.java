package mchorse.bbs_mod.actions;

import net.minecraft.network.NetworkManager;
import net.minecraft.network.EnumPacketDirection;
import net.minecraft.network.INetHandler;
import net.minecraft.network.Packet;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.entity.player.EntityPlayerMP;

import javax.annotation.Nullable;

public class SuperFakePlayerNetworkHandler extends NetHandlerPlayServer
{
    private static final NetworkManager FAKE_CONNECTION = new FakeClientConnection();

    public SuperFakePlayerNetworkHandler(EntityPlayerMP player)
    {
        super(player.getServer(), FAKE_CONNECTION, player);
    }

    @Override
    public void sendPacket(Packet<?> packet)
    {}

    private static final class FakeClientConnection extends NetworkManager
    {
        private FakeClientConnection()
        {
            super(EnumPacketDirection.CLIENTBOUND);
        }

        @Override
        public void setNetHandler(INetHandler packetListener)
        {}
    }
}