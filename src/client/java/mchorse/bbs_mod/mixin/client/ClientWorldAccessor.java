package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Deque;

@Mixin(ClientWorld.class)
public interface ClientWorldAccessor
{
    /* Deferred chunk work (light data + render scheduling) that vanilla drains with a per-frame budget */
    @Accessor("chunkUpdaters")
    public Deque<Runnable> bbs$getChunkUpdaters();
}
