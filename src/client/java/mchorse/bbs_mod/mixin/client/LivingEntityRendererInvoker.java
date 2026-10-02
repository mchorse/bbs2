package mchorse.bbs_mod.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LivingEntityRenderer.class)
public interface LivingEntityRendererInvoker
{
    @Invoker("getWhiteOverlayProgress")
    public float bbs$getAnimationCounter(LivingEntity entity, float tickDelta);

    @Invoker("getAttackAnim")
    public float bbs$getHandSwingProgress(LivingEntity entity, float tickDelta);

    @Invoker("setupRotations")
    public void bbs$setupTransforms(LivingEntity entity, PoseStack stack, float animationProgress, float bodyYaw, float tickDelta);

    @Invoker("scale")
    public void bbs$scale(LivingEntity entity, PoseStack stack, float tickDelta);
}
