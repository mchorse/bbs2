package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.client.renderer.MorphRenderer;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.graphics.MatrixStack;
import mchorse.bbs_mod.graphics.OverlayTexture;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderManager.class)
public class EntityRenderDispatcherMixin
{
    @Inject(method = "renderEntity", at = @At("HEAD"), cancellable = true)
    private void bbs$hidePlayer(Entity entity, double x, double y, double z, float yaw, float transition, boolean hideDebug, CallbackInfo info)
    {
        if (MorphRenderer.shouldHidePlayer(entity))
        {
            info.cancel();
        }
    }

    @Redirect(method = "renderEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/Render;doRender(Lnet/minecraft/entity/Entity;DDDFF)V"))
    private <E extends Entity> void renderMorph(Render<E> renderer, E entity, double x, double y, double z, float yaw, float transition)
    {
        if (entity instanceof EntityLivingBase living)
        {
            MatrixStack matrices = new MatrixStack();

            matrices.translate(x, y, z);

            int overlay = OverlayTexture.getUv(0F, living.hurtTime > 0 || living.deathTime > 0);

            if (MorphRenderer.renderLivingEntity(living, yaw, transition, matrices, FormUtilsClient.getProvider(), living.getBrightnessForRender(), overlay))
            {
                return;
            }
        }

        renderer.doRender(entity, x, y, z, yaw, transition);
    }
}
