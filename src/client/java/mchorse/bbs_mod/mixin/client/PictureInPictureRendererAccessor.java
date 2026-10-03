package mchorse.bbs_mod.mixin.client;

import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(PictureInPictureRenderer.class)
public interface PictureInPictureRendererAccessor
{
    @Accessor("textureView")
    GpuTextureView bbs$getTextureView();

    @Accessor("depthTextureView")
    GpuTextureView bbs$getDepthTextureView();
}
