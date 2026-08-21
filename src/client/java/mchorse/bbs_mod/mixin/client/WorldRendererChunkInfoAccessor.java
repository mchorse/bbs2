package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.render.chunk.ChunkBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.minecraft.client.render.WorldRenderer$ChunkInfo")
public interface WorldRendererChunkInfoAccessor
{
    @Accessor("chunk")
    public ChunkBuilder.BuiltChunk bbs$getChunk();
}
