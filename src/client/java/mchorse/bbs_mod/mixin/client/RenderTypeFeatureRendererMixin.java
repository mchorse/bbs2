package mchorse.bbs_mod.mixin.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import mchorse.bbs_mod.graphics.BBSNativeDraw;
import net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RenderTypeFeatureRenderer.class)
public abstract class RenderTypeFeatureRendererMixin
{
    @Inject(method = "getVertexBuilder", at = @At("RETURN"), cancellable = true)
    private void onGetVertexBuilder(RenderType type, CallbackInfoReturnable<VertexConsumer> info)
    {
        info.setReturnValue(BBSNativeDraw.wrap(info.getReturnValue()));
    }
}
