package mchorse.bbs_mod.mixin.client;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.WorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(WorldRenderer.class)
public interface WorldRendererAccessor
{
    /* Visible chunk infos filled by setupTerrain for this frame */
    @Accessor("chunkInfos")
    public ObjectArrayList<?> bbs$getVisibleChunks();

    @Accessor("frustum")
    public Frustum bbs$getFrustum();

    @Accessor("capturedFrustum")
    public Frustum bbs$getCapturedFrustum();

    @Invoker("setupTerrain")
    public void bbs$setupTerrain(Camera camera, Frustum frustum, boolean hasForcedFrustum, boolean spectator);
}
