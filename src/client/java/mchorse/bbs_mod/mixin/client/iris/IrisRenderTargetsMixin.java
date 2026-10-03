package mchorse.bbs_mod.mixin.client.iris;

import com.mojang.renderpearl.api.textures.GpuTexture;
import net.irisshaders.iris.gl.texture.DepthBufferFormat;
import net.irisshaders.iris.shaderpack.properties.PackDirectives;
import net.irisshaders.iris.targets.RenderTargets;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RenderTargets.class)
public class IrisRenderTargetsMixin
{
    @Shadow(remap = false)
    private GpuTexture currentDepthTexture;

    @Shadow(remap = false)
    private int cachedDepthBufferVersion;

    @Inject(method = "resizeIfNeeded", at = @At("HEAD"), remap = false)
    private void bbs$invalidateSwappedDepth(int version, GpuTexture depth, int width, int height, DepthBufferFormat format, PackDirectives directives, CallbackInfoReturnable<Boolean> info)
    {
        if (this.currentDepthTexture != depth && this.cachedDepthBufferVersion == version)
        {
            /* Texture swaps keep Iris's version unchanged, so force its attachment refresh. */
            this.cachedDepthBufferVersion--;
        }
    }
}
