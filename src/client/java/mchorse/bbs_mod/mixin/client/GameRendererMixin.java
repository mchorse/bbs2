package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.camera.controller.CameraController;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.ClientFrameClock;
import mchorse.bbs_mod.client.WorldCamera;
import mchorse.bbs_mod.items.GunZoom;
import mchorse.bbs_mod.utils.ChunkRecordingSync;
import mchorse.bbs_mod.graphics.DepthPicker;
import mchorse.bbs_mod.graphics.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderer.class)
public class GameRendererMixin
{
    @Inject(method = "updateCameraAndRender", at = @At("HEAD"))
    private void bbs$prepareFrame(float transition, long time, CallbackInfo info)
    {
        ClientFrameClock.update();
        WorldCamera.prepare(transition);
    }

    @Inject(method = {"applyBobbing", "hurtCameraEffect"}, at = @At("HEAD"), cancellable = true)
    private void bbs$cancelCameraEffect(float transition, CallbackInfo info)
    {
        if (WorldCamera.isControlled())
        {
            info.cancel();
        }
    }

    @Inject(method = "getFOVModifier", at = @At("RETURN"), cancellable = true)
    private void bbs$overrideFov(float transition, boolean useSetting, CallbackInfoReturnable<Float> info)
    {
        CameraController controller = BBSModClient.getCameraController();
        GunZoom zoom = BBSModClient.getGunZoom();

        if (WorldCamera.isControlled() && !BBSRendering.isShadowPass())
        {
            info.setReturnValue((float) controller.getFOV());
        }
        else if (zoom != null)
        {
            info.setReturnValue(zoom.getFOV(info.getReturnValue()));
        }
    }

    @Inject(method = "renderHand", at = @At("HEAD"), cancellable = true)
    private void bbs$hideHand(float transition, int pass, CallbackInfo info)
    {
        if (WorldCamera.isControlled())
        {
            info.cancel();
        }
    }

    @Inject(method = "renderWorld", at = @At("HEAD"))
    private void bbs$beginWorld(float transition, long time, CallbackInfo info)
    {
        BBSRendering.onWorldRenderBegin();
    }

    @Inject(method = "renderWorld", at = @At("RETURN"))
    private void bbs$endWorld(float transition, long time, CallbackInfo info)
    {
        BBSRendering.onWorldRenderEnd();
    }

    @Inject(method = "updateCameraAndRender", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/EntityRenderer;setupOverlayRendering()V", shift = At.Shift.AFTER))
    private void bbs$finishWorld(float transition, long time, CallbackInfo info)
    {
        BBSRendering.onRenderPostProcessing();

        if (Minecraft.getMinecraft().gameSettings.hideGUI)
        {
            BBSRendering.onRenderBeforeScreen();
        }
    }
    @Inject(method = "renderWorldPass", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/RenderGlobal;updateChunks(J)V", shift = At.Shift.AFTER))
    private void bbs$waitForChunks(int pass, float transition, long time, CallbackInfo info)
    {
        DepthPicker.INSTANCE.snapshotProjection(RenderSystem.getProjectionMatrix());
        ChunkRecordingSync.forceBakeVisibleChunks(Minecraft.getMinecraft().renderGlobal, WorldCamera.get());
    }

}
