package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.camera.controller.CameraController;
import mchorse.bbs_mod.client.WorldCamera;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.GlStateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
public abstract class CameraMixin
{
    @Inject(method = "orientCamera", at = @At("HEAD"), cancellable = true)
    private void bbs$orientCamera(float transition, CallbackInfo info)
    {
        if (WorldCamera.isControlled())
        {
            CameraController controller = BBSModClient.getCameraController();

            GlStateManager.rotate(controller.getRoll(), 0F, 0F, 1F);
            GlStateManager.rotate(controller.getPitch(), 1F, 0F, 0F);
            GlStateManager.rotate(controller.getYaw() + 180F, 0F, 1F, 0F);
            WorldCamera.capture(transition);
            info.cancel();
        }
    }

    @Inject(method = "orientCamera", at = @At("RETURN"))
    private void bbs$captureCamera(float transition, CallbackInfo info)
    {
        WorldCamera.capture(transition);
    }
}
