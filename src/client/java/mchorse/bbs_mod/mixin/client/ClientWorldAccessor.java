package mchorse.bbs_mod.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Deque;
import net.minecraft.client.multiplayer.ClientLevel;

@Mixin(ClientLevel.class)
public interface ClientWorldAccessor
{
    /* Deferred chunk work (light data + render scheduling) that vanilla drains with a per-frame budget */
    @Accessor("lightUpdateQueue")
    public Deque<Runnable> bbs$getChunkUpdaters();
}
