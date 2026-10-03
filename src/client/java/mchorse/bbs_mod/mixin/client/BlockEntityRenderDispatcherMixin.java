package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.client.BBSWorldEnvironment;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockEntityRenderDispatcher.class)
public class BlockEntityRenderDispatcherMixin
{
    @Inject(method = "submit", at = @At("HEAD"), cancellable = true)
    private void bbs$chromaTerrain(CallbackInfo info)
    {
        BBSWorldEnvironment environment = BBSWorldEnvironment.current();

        if (environment.chroma() && !environment.terrain() && !BBSRenderContext.isActive())
        {
            info.cancel();
        }
    }
}
