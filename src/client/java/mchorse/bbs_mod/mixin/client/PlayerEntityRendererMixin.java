package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.client.WorldCamera;
import mchorse.bbs_mod.client.renderer.MorphRenderer;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.FormRenderer;
import mchorse.bbs_mod.graphics.MatrixStack;
import mchorse.bbs_mod.morphing.Morph;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumHandSide;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderPlayer.class)
public class PlayerEntityRendererMixin
{
    @Inject(method = "doRender(Lnet/minecraft/client/entity/AbstractClientPlayer;DDDFF)V", at = @At("HEAD"), cancellable = true)
    public void onRender(AbstractClientPlayer player, double x, double y, double z, float yaw, float transition, CallbackInfo info)
    {
        MatrixStack matrices = new MatrixStack();

        matrices.translate(x, y, z);

        if (MorphRenderer.renderPlayer(player, yaw, transition, matrices, FormUtilsClient.getProvider(), player.getBrightnessForRender()))
        {
            info.cancel();
        }
    }

    @Redirect(method = "doRender(Lnet/minecraft/client/entity/AbstractClientPlayer;DDDFF)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/entity/AbstractClientPlayer;isUser()Z"))
    public boolean renderPlayerFromCamera(AbstractClientPlayer player)
    {
        return !WorldCamera.isControlled() && player.isUser();
    }

    @Inject(method = "renderRightArm", at = @At("HEAD"), cancellable = true)
    public void onRightArm(AbstractClientPlayer player, CallbackInfo info)
    {
        this.bbs$renderArm(player, EnumHandSide.RIGHT, info);
    }

    @Inject(method = "renderLeftArm", at = @At("HEAD"), cancellable = true)
    public void onLeftArm(AbstractClientPlayer player, CallbackInfo info)
    {
        this.bbs$renderArm(player, EnumHandSide.LEFT, info);
    }

    @Unique
    private void bbs$renderArm(AbstractClientPlayer player, EnumHandSide side, CallbackInfo info)
    {
        Morph morph = Morph.getMorph(player);
        Form form = morph == null ? null : morph.getForm();

        if (form != null)
        {
            FormRenderer renderer = FormUtilsClient.getRenderer(form);
            EnumHand hand = player.getPrimaryHand() == side ? EnumHand.MAIN_HAND : EnumHand.OFF_HAND;

            if (renderer != null && renderer.renderArm(new MatrixStack(), player.getBrightnessForRender(), player, hand))
            {
                info.cancel();
            }
        }
    }
}
