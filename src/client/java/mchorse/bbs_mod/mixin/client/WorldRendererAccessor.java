package mchorse.bbs_mod.mixin.client;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SectionOcclusionGraph;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LevelRenderer.class)
public interface WorldRendererAccessor
{
    /* Section occlusion graph that decides which chunk sections are part of the visible set */
    @Accessor("sectionOcclusionGraph")
    public SectionOcclusionGraph bbs$getChunkDataPreparer();

    /* Frustum-filtered list of chunk sections that will be rendered this frame */
    @Accessor("visibleSections")
    public ObjectArrayList<SectionRenderDispatcher.RenderSection> bbs$getVisibleChunks();

    @Accessor("cullingFrustum")
    public Frustum bbs$getFrustum();

    @Accessor("capturedFrustum")
    public Frustum bbs$getCapturedFrustum();

    @Invoker("setupRender")
    public void bbs$setupTerrain(Camera camera, Frustum frustum, boolean hasForcedFrustum, boolean spectator);
}
