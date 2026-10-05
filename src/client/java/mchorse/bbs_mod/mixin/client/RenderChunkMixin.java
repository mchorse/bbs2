package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.renderer.chunk.RenderChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderChunk.class)
public abstract class RenderChunkMixin
{
    @Shadow
    public abstract void setNeedsUpdate(boolean immediate);

    @Inject(method = "setPosition", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/chunk/RenderChunk;stopCompileTask()V", shift = At.Shift.AFTER))
    private void bbs$rebuildMovedChunk(int x, int y, int z, CallbackInfo info)
    {
        this.setNeedsUpdate(false);
    }
}
