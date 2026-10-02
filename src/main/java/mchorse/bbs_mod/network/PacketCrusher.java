package mchorse.bbs_mod.network;

import mchorse.bbs_mod.data.DataStorageUtils;
import mchorse.bbs_mod.data.types.BaseType;
import net.fabricmc.fabric.api.networking.v1.FriendlyByteBufs;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import java.io.ByteArrayOutputStream;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Consumer;

public abstract class PacketCrusher
{
    public static final int BUFFER_SIZE = 30_000;

    private final Map<Object, Map<Identifier, Map<Integer, Transfer>>> connections = new IdentityHashMap<>();
    private int counter;

    public void reset()
    {
        this.connections.clear();
        this.counter = 0;
    }

    public void reset(Object connection)
    {
        this.connections.remove(connection);
    }

    public void receive(Object connection, Identifier channel, FriendlyByteBuf buf, IBufferReceiver receiver)
    {
        int id = buf.readInt();
        int index = buf.readInt();
        int total = buf.readInt();
        int size = buf.readInt();
        Map<Identifier, Map<Integer, Transfer>> channels = this.connections.computeIfAbsent(connection, (key) -> new HashMap<>());
        Map<Integer, Transfer> chunks = channels.computeIfAbsent(channel, (key) -> new HashMap<>());

        if (total <= 0 || index < 0 || index >= total || size <= 0 || size > BUFFER_SIZE || size > buf.readableBytes() || (index < total - 1 && size != BUFFER_SIZE))
        {
            this.remove(connection, channel, id);

            throw new IllegalArgumentException("Invalid BBS packet chunk");
        }

        Transfer transfer = chunks.get(id);

        if (index == 0 && transfer == null)
        {
            transfer = new Transfer(total);

            chunks.put(id, transfer);
        }

        if (transfer == null || transfer.total != total || transfer.index != index || (long) transfer.bytes.size() + size > Integer.MAX_VALUE - 8)
        {
            this.remove(connection, channel, id);

            throw new IllegalArgumentException("Unexpected BBS packet chunk");
        }

        byte[] bytes = new byte[size];

        buf.readBytes(bytes);
        transfer.bytes.writeBytes(bytes);
        transfer.index += 1;

        if (index == total - 1)
        {
            byte[] finalBytes = transfer.bytes.toByteArray();

            this.remove(connection, channel, id);

            if (finalBytes.length == 1 && finalBytes[0] == 69)
            {
                finalBytes = null;
            }

            receiver.receiveBuffer(finalBytes, buf);
        }
    }

    private void remove(Object connection, Identifier channel, int id)
    {
        Map<Identifier, Map<Integer, Transfer>> channels = this.connections.get(connection);
        Map<Integer, Transfer> chunks = channels.get(channel);

        chunks.remove(id);

        if (chunks.isEmpty())
        {
            channels.remove(channel);
        }

        if (channels.isEmpty())
        {
            this.connections.remove(connection);
        }
    }

    public void send(Player entity, Identifier identifier, BaseType baseType, Consumer<FriendlyByteBuf> consumer)
    {
        this.send(Collections.singleton(entity), identifier, baseType, consumer);
    }

    public void send(Player entity, Identifier identifier, byte[] bytes, Consumer<FriendlyByteBuf> consumer)
    {
        this.send(Collections.singleton(entity), identifier, bytes, consumer);
    }

    public void send(Collection<Player> entities, Identifier identifier, BaseType baseType, Consumer<FriendlyByteBuf> consumer)
    {
        this.send(entities, identifier, DataStorageUtils.writeToBytes(baseType), consumer);
    }

    public void send(Collection<Player> entities, Identifier identifier, byte[] bytes, Consumer<FriendlyByteBuf> consumer)
    {
        if (bytes.length == 0)
        {
            bytes = new byte[]{69};
        }

        int total = (int) ((bytes.length + (long) BUFFER_SIZE - 1) / BUFFER_SIZE);
        int counter = this.counter++;

        for (int index = 0; index < total; index++)
        {
            int offset = index * BUFFER_SIZE;

            FriendlyByteBuf buf = FriendlyByteBufs.create();
            int size = Math.min(BUFFER_SIZE, bytes.length - offset);

            try
            {
                buf.writeInt(counter);
                buf.writeInt(index);
                buf.writeInt(total);
                buf.writeInt(size);
                buf.writeBytes(bytes, offset, size);

                if (consumer != null && index == total - 1)
                {
                    consumer.accept(buf);
                }

                for (Player playerEntity : entities)
                {
                    this.sendBuffer(playerEntity, identifier, new FriendlyByteBuf(buf.copy()));
                }
            }
            finally
            {
                buf.release();
            }
        }
    }

    protected abstract void sendBuffer(Player entity, Identifier identifier, FriendlyByteBuf buf);

    private static class Transfer
    {
        private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        private final int total;
        private int index;

        private Transfer(int total)
        {
            this.total = total;
        }
    }
}
