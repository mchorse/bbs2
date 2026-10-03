package mchorse.bbs_mod.mixin.client.sodium;

import mchorse.bbs_mod.client.BBSWorldEnvironment;
import mchorse.bbs_mod.utils.ChunkRecordingSync;
import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SodiumWorldRenderer.class, remap = false)
public class SodiumWorldRendererMixin
{
    @Inject(method = "drawChunkLayer", at = @At("HEAD"), cancellable = true)
    private void bbs$terrain(CallbackInfo info)
    {
        BBSWorldEnvironment environment = BBSWorldEnvironment.current();

        if (environment.chroma() && !environment.terrain())
        {
            info.cancel();
        }
    }

    @ModifyVariable(method = "setupTerrain", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private boolean bbs$waitForChunks(boolean immediate)
    {
        return immediate || ChunkRecordingSync.isSynchronizing();
    }
}
