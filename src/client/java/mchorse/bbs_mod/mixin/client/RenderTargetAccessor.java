package mchorse.bbs_mod.mixin.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(RenderTarget.class)
public interface RenderTargetAccessor
{
    @Accessor("colorTexture")
    void bbs$setColorTexture(GpuTexture texture);

    @Accessor("colorTextureView")
    void bbs$setColorTextureView(GpuTextureView view);

    @Accessor("depthTexture")
    void bbs$setDepthTexture(GpuTexture texture);

    @Accessor("depthTextureView")
    void bbs$setDepthTextureView(GpuTextureView view);
}
