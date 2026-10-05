package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;
import net.minecraft.client.shader.Framebuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import java.util.List;

@Mixin(RenderGlobal.class)
public interface WorldRendererAccessor
{
    @Accessor("renderInfos")
    List<?> bbs$getVisibleChunks();

    @Accessor("renderDispatcher")
    ChunkRenderDispatcher bbs$getChunkDispatcher();

    @Accessor("entityOutlineFramebuffer")
    Framebuffer bbs$getOutlineFramebuffer();
}
