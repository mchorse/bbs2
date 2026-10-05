package mchorse.bbs_mod.network;

import mchorse.bbs_mod.data.DataStorageUtils;
import mchorse.bbs_mod.data.types.BaseType;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.ResourceLocation;

import java.io.ByteArrayOutputStream;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

public abstract class PacketCrusher
{
    public static final int BUFFER_SIZE = 30_000;

    private Map<Integer, ByteArrayOutputStream> chunks = new HashMap<>();
    private Map<Integer, Integer> indices = new HashMap<>();
    private int counter;

    public void reset()
    {
        this.chunks.clear();
        this.indices.clear();
        this.counter = 0;
    }

    public void receive(PacketBuffer buf, IBufferReceiver receiver)
    {
        int id = buf.readInt();
        int index = buf.readInt();
        int total = buf.readInt();
        int size = buf.readInt();
        if (size < 0 || size > BUFFER_SIZE || size > buf.readableBytes() || total < 1 || total > 8948 || index < 0 || index >= total || index != this.indices.getOrDefault(id, 0) || index > 0 && !this.chunks.containsKey(id))
        {
            this.chunks.remove(id);
            this.indices.remove(id);

            throw new IllegalArgumentException("Invalid BBS packet fragment");
        }

        if (index == 0 && this.chunks.size() >= 32)
        {
            throw new IllegalArgumentException("Too many incomplete BBS packets");
        }

        byte[] bytes = new byte[size];

        buf.readBytes(bytes);

        ByteArrayOutputStream map = this.chunks.computeIfAbsent(id, (k) -> new ByteArrayOutputStream(BUFFER_SIZE));

        map.write(bytes, 0, bytes.length);
        this.indices.put(id, index + 1);

        if (index == total - 1)
        {
            byte[] finalBytes = map.toByteArray();

            if (finalBytes.length == 1 && finalBytes[0] == 69)
            {
                finalBytes = null;
            }

            this.chunks.remove(id);
            this.indices.remove(id);
            receiver.receiveBuffer(finalBytes, buf);
        }
    }

    public void send(EntityPlayer entity, ResourceLocation identifier, BaseType baseType, Consumer<PacketBuffer> consumer)
    {
        this.send(Collections.singleton(entity), identifier, baseType, consumer);
    }

    public void send(EntityPlayer entity, ResourceLocation identifier, byte[] bytes, Consumer<PacketBuffer> consumer)
    {
        this.send(Collections.singleton(entity), identifier, bytes, consumer);
    }

    public void send(Collection<EntityPlayer> entities, ResourceLocation identifier, BaseType baseType, Consumer<PacketBuffer> consumer)
    {
        this.send(entities, identifier, DataStorageUtils.writeToBytes(baseType), consumer);
    }

    public void send(Collection<EntityPlayer> entities, ResourceLocation identifier, byte[] bytes, Consumer<PacketBuffer> consumer)
    {
        if (bytes.length == 0)
        {
            bytes = new byte[]{69};
        }

        int total = Math.max((int) Math.ceil(bytes.length / (float) BUFFER_SIZE), 1);
        int counter = this.counter;

        for (int index = 0; index < total; index++)
        {
            int offset = index * BUFFER_SIZE;

            PacketBuffer buf = Network.createBuffer();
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

                for (EntityPlayer playerEntity : entities)
                {
                    this.sendBuffer(playerEntity, identifier, new PacketBuffer(buf.copy()));
                }
            }
            finally
            {
                buf.release();
            }
        }

        this.counter += 1;
    }

    protected abstract void sendBuffer(EntityPlayer entity, ResourceLocation identifier, PacketBuffer buf);
}
