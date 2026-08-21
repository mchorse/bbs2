package mchorse.bbs_mod.mixin.client;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.ChunkRenderingDataPreparer;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.chunk.ChunkBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(WorldRenderer.class)
public interface WorldRendererAccessor
{
    /* Section occlusion graph that decides which chunk sections are part of the visible set */
    @Accessor("chunkRenderingDataPreparer")
    public ChunkRenderingDataPreparer bbs$getChunkDataPreparer();

    /* Frustum-filtered list of chunk sections that will be rendered this frame */
    @Accessor("builtChunks")
    public ObjectArrayList<ChunkBuilder.BuiltChunk> bbs$getVisibleChunks();

    @Accessor("frustum")
    public Frustum bbs$getFrustum();

    @Accessor("capturedFrustum")
    public Frustum bbs$getCapturedFrustum();

    @Invoker("setupTerrain")
    public void bbs$setupTerrain(Camera camera, Frustum frustum, boolean hasForcedFrustum, boolean spectator);
}
