package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.client.RecordingClock;
import mchorse.bbs_mod.client.renderer.item.ItemRenderContext;
import mchorse.bbs_mod.forms.FormUtilsClient;
import net.minecraft.client.renderer.RenderItem;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderItem.class)
public class RenderItemMixin
{
    @Inject(method = "renderItemModel", at = @At("HEAD"))
    private void bbs$pushTransform(ItemStack stack, IBakedModel model, TransformType type, boolean left, CallbackInfo info)
    {
        ItemRenderContext.push(type);
    }

    @Inject(method = "renderItemModelIntoGUI", at = @At("HEAD"))
    private void bbs$pushGuiTransform(ItemStack stack, int x, int y, IBakedModel model, CallbackInfo info)
    {
        ItemRenderContext.push(TransformType.GUI);
    }

    @Inject(method = {"renderItemModel", "renderItemModelIntoGUI"}, at = @At("RETURN"))
    private void bbs$popTransform(CallbackInfo info)
    {
        ItemRenderContext.pop();
    }

    @Redirect(method = "renderEffect", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;getSystemTime()J"))
    private long bbs$glintTime()
    {
        return RecordingClock.getTime();
    }

    @Inject(method = "renderEffect", at = @At("HEAD"), cancellable = true)
    private void bbs$skipPickingGlint(IBakedModel model, CallbackInfo info)
    {
        if (FormUtilsClient.isPicking())
        {
            info.cancel();
        }
    }
}
