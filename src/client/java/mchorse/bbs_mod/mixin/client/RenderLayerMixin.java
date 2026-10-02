package mchorse.bbs_mod.mixin.client;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexSorting;
import mchorse.bbs_mod.forms.CustomVertexConsumerProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderType.class)
public class RenderLayerMixin
{
    @Inject(method = "end", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/RenderType;setupRenderState()V", ordinal = 0, shift = At.Shift.AFTER))
    public void onDraw(BufferBuilder buffer, VertexSorting sorter, CallbackInfo info)
    {
        CustomVertexConsumerProvider.drawLayer((RenderType) (Object) this);
    }
}