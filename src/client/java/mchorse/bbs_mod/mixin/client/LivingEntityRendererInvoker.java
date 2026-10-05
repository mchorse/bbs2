package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.renderer.entity.RenderLivingBase;
import mchorse.bbs_mod.graphics.MatrixStack;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(RenderLivingBase.class)
public interface LivingEntityRendererInvoker
{
    @Invoker("handleRotationFloat")
    public float bbs$getAnimationCounter(EntityLivingBase entity, float tickDelta);

    @Invoker("getSwingProgress")
    public float bbs$getHandSwingProgress(EntityLivingBase entity, float tickDelta);

    @Invoker("applyRotations")
    public void bbs$setupTransforms(EntityLivingBase entity, float animationProgress, float bodyYaw, float tickDelta);

    @Invoker("preRenderCallback")
    public void bbs$scale(EntityLivingBase entity, float tickDelta);
}
