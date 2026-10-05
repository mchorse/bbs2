package mchorse.bbs_mod.network;

import io.netty.buffer.Unpooled;
import mchorse.bbs_mod.BBSMod;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.PacketBuffer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.FMLEventChannel;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.internal.FMLProxyPacket;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Network
{
    private static final Map<ResourceLocation, ServerReceiver> RECEIVERS = new HashMap<>();
    private static FMLEventChannel channel;

    public static void setup()
    {
        channel = NetworkRegistry.INSTANCE.newEventDrivenChannel(BBSMod.MOD_ID);
        channel.register(new Network());
    }

    public static void registerListener(Object listener)
    {
        channel.register(listener);
    }

    public static void registerServerReceiver(ResourceLocation id, ServerReceiver receiver)
    {
        RECEIVERS.put(id, receiver);
    }

    public static PacketBuffer createBuffer()
    {
        return new PacketBuffer(Unpooled.buffer());
    }

    private static FMLProxyPacket packet(ResourceLocation id, PacketBuffer data)
    {
        PacketBuffer payload = createBuffer();

        try
        {
            payload.writeString(id.toString());
            payload.writeBytes(data, data.readerIndex(), data.readableBytes());
        }
        finally
        {
            data.release();
        }

        return new FMLProxyPacket(payload, BBSMod.MOD_ID);
    }

    public static void sendToPlayer(EntityPlayerMP player, ResourceLocation id, PacketBuffer data)
    {
        channel.sendTo(packet(id, data), player);
    }

    public static void sendToServer(ResourceLocation id, PacketBuffer data)
    {
        channel.sendToServer(packet(id, data));
    }

    public static List<EntityPlayerMP> tracking(Entity entity)
    {
        List<EntityPlayerMP> result = new ArrayList<>();

        if (entity.world instanceof WorldServer world)
        {
            for (EntityPlayer player : world.getEntityTracker().getTrackingPlayers(entity))
            {
                if (player instanceof EntityPlayerMP)
                {
                    result.add((EntityPlayerMP) player);
                }
            }
        }

        return result;
    }

    public static List<EntityPlayerMP> all(MinecraftServer server)
    {
        return server.getPlayerList().getPlayers();
    }

    @SubscribeEvent
    public void onPacket(FMLNetworkEvent.ServerCustomPacketEvent event)
    {
        EntityPlayerMP player = ((NetHandlerPlayServer) event.getHandler()).player;
        MinecraftServer server = player.getServer();
        PacketBuffer buffer = new PacketBuffer(event.getPacket().payload().copy());

        server.addScheduledTask(() ->
        {
            try
            {
                ResourceLocation id = new ResourceLocation(buffer.readString(256));
                ServerReceiver receiver = RECEIVERS.get(id);

                if (receiver != null)
                {
                    receiver.receive(server, player, buffer);
                }
            }
            catch (RuntimeException e)
            {
                e.printStackTrace();
            }
            finally
            {
                buffer.release();
            }
        });
    }

    public interface ServerReceiver
    {
        void receive(MinecraftServer server, EntityPlayerMP player, PacketBuffer buffer);
    }
}
