package mchorse.bbs_mod.forms.renderers.mob;

import mchorse.bbs_mod.mixin.client.LivingEntityRendererInvoker;
import mchorse.bbs_mod.mixin.client.PlayerEntityRendererInvoker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

public class VanillaPose
{
    public static LivingEntityRenderer renderer(Entity entity)
    {
        if (MobRenderContext.current() != null || !(entity instanceof LivingEntity))
        {
            return null;
        }

        return Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity) instanceof LivingEntityRenderer renderer ? renderer : null;
    }

    public static void animate(LivingEntityRenderer renderer, LivingEntity living, float transition)
    {
        EntityModel model = renderer.getModel();
        LivingEntityRendererInvoker invoker = (LivingEntityRendererInvoker) renderer;

        if (renderer instanceof PlayerEntityRendererInvoker playerRenderer && living instanceof AbstractClientPlayer player)
        {
            playerRenderer.bbs$setModelPose(player);
        }

        model.attackTime = invoker.bbs$getHandSwingProgress(living, transition);
        model.riding = living.isPassenger();
        model.young = living.isBaby();

        float bodyYaw = Mth.rotLerp(transition, living.yBodyRotO, living.yBodyRot);
        float headYaw = Mth.rotLerp(transition, living.yHeadRotO, living.yHeadRot);
        float pitch = Mth.lerp(transition, living.xRotO, living.getXRot());
        float animationProgress = invoker.bbs$getAnimationCounter(living, transition);
        float limbDistance = 0F;
        float limbAngle = 0F;

        if (!living.isPassenger() && living.isAlive())
        {
            limbDistance = Math.min(living.walkAnimation.speed(transition), 1F);
            limbAngle = living.walkAnimation.position(transition) * (living.isBaby() ? 3F : 1F);
        }

        model.prepareMobModel(living, limbAngle, limbDistance, transition);
        model.setupAnim(living, limbAngle, limbDistance, animationProgress, headYaw - bodyYaw, pitch);
    }
}
