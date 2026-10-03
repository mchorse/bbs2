package mchorse.bbs_mod.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import mchorse.bbs_mod.client.BBSFirstPersonRendering;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
public class FirstPersonRendererMixin
{
    @Inject(method = "renderPlayerHand", at = @At("HEAD"), cancellable = true)
    private void bbs$arm(PoseStack pose, SubmitNodeCollector collector, int light, HumanoidArm arm, PlayerRenderState state, CallbackInfo info)
    {
        if (BBSFirstPersonRendering.submitArm(state, arm, pose))
        {
            info.cancel();
        }
    }
}
