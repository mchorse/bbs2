package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.render.ChunkRenderingDataPreparer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.concurrent.Future;

@Mixin(ChunkRenderingDataPreparer.class)
public interface ChunkRenderingDataPreparerAccessor
{
    /* Pending full occlusion graph rebuild that vanilla submits to the main worker executor */
    @Accessor("field_45622")
    public Future<?> bbs$getFullUpdateFuture();
}
