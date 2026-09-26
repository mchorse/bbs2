package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LivingEntityRenderer.class)
public interface LivingEntityRendererInvoker
{
    @Invoker("getAnimationCounter")
    public float bbs$getAnimationCounter(LivingEntity entity, float tickDelta);

    @Invoker("getAnimationProgress")
    public float bbs$getAnimationProgress(LivingEntity entity, float tickDelta);

    @Invoker("getHandSwingProgress")
    public float bbs$getHandSwingProgress(LivingEntity entity, float tickDelta);

    @Invoker("setupTransforms")
    public void bbs$setupTransforms(LivingEntity entity, MatrixStack stack, float animationProgress, float bodyYaw, float tickDelta, float scale);

    @Invoker("scale")
    public void bbs$scale(LivingEntity entity, MatrixStack stack, float tickDelta);
}
