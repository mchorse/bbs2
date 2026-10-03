package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.client.BBSWorldEnvironment;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkSectionsToRender.class)
public class ChunkSectionsToRenderMixin
{
    @Inject(method = "renderLayers", at = @At("HEAD"), cancellable = true)
    private void bbs$chromaTerrain(CallbackInfo info)
    {
        BBSWorldEnvironment environment = BBSWorldEnvironment.current();

        if (environment.chroma() && !environment.terrain())
        {
            info.cancel();
        }
    }
}
