package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.renderer.chunk.RenderChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.minecraft.client.renderer.RenderGlobal$ContainerLocalRenderInformation")
public interface RenderChunkInfoAccessor
{
    @Accessor("renderChunk")
    RenderChunk bbs$getChunk();
}
