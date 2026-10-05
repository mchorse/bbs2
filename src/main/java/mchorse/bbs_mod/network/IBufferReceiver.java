package mchorse.bbs_mod.network;

import net.minecraft.network.PacketBuffer;

public interface IBufferReceiver
{
    public void receiveBuffer(byte[] bytes, PacketBuffer buf);
}