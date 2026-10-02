package mchorse.bbs_mod.network;

import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.function.Consumer;

public final class BBSPayload implements CustomPacketPayload
{
    private final Type<BBSPayload> type;
    private final byte[] bytes;

    public static Type<BBSPayload> type(Identifier identifier)
    {
        return new Type<>(identifier);
    }

    public static StreamCodec<RegistryFriendlyByteBuf, BBSPayload> codec(Type<BBSPayload> type)
    {
        return StreamCodec.of((buffer, payload) -> buffer.writeBytes(payload.bytes), (buffer) ->
        {
            byte[] bytes = new byte[buffer.readableBytes()];

            buffer.readBytes(bytes);

            return new BBSPayload(type, bytes);
        });
    }

    public static Type<BBSPayload> register(PayloadTypeRegistry<RegistryFriendlyByteBuf> registry, Identifier identifier)
    {
        Type<BBSPayload> type = type(identifier);

        registry.register(type, codec(type));

        return type;
    }

    /** Consumes and releases the caller's buffer after copying its readable bytes. */
    public static BBSPayload take(Identifier identifier, FriendlyByteBuf buffer)
    {
        try
        {
            byte[] bytes = new byte[buffer.readableBytes()];

            buffer.readBytes(bytes);

            return new BBSPayload(type(identifier), bytes);
        }
        finally
        {
            buffer.release();
        }
    }

    private BBSPayload(Type<BBSPayload> type, byte[] bytes)
    {
        this.type = type;
        this.bytes = bytes;
    }

    @Override
    public Type<BBSPayload> type()
    {
        return this.type;
    }

    /** The receiver must decode values before deferring work; its buffer is released on return. */
    public void handle(Consumer<FriendlyByteBuf> receiver)
    {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(this.bytes));

        try
        {
            receiver.accept(buffer);
        }
        finally
        {
            buffer.release();
        }
    }
}
