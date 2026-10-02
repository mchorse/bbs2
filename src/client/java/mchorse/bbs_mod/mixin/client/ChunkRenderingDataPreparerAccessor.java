package mchorse.bbs_mod.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.concurrent.Future;
import net.minecraft.client.renderer.SectionOcclusionGraph;

@Mixin(SectionOcclusionGraph.class)
public interface ChunkRenderingDataPreparerAccessor
{
    /* Pending full occlusion graph rebuild that vanilla submits to the main worker executor */
    @Accessor("fullUpdateTask")
    public Future<?> bbs$getFullUpdateFuture();
}
