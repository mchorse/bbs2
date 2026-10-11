package mchorse.bbs_mod.forms.renderers.mob;

import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.VanillaAccess;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.model.ModelBase;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.math.MathHelper;

public class VanillaPose
{
    public static RenderLivingBase renderer(Entity entity)
    {
        if (MobRenderContext.current() != null || !(entity instanceof EntityLivingBase))
        {
            return null;
        }

        return Minecraft.getMinecraft().getRenderManager().getEntityRenderObject(entity) instanceof RenderLivingBase renderer ? renderer : null;
    }

    public static void animate(RenderLivingBase renderer, EntityLivingBase living, float transition)
    {
        ModelBase model = renderer.getMainModel();

        if (renderer instanceof RenderPlayer playerRenderer && living instanceof AbstractClientPlayer player)
        {
            VanillaAccess.setModelVisibilities(playerRenderer, player);
        }

        model.swingProgress = VanillaAccess.getSwingProgress(renderer, living, transition);
        model.isRiding = living.isRiding();
        model.isChild = living.isChild();

        float bodyYaw = MathUtils.lerpAngleDegrees(transition, living.prevRenderYawOffset, living.renderYawOffset);
        float headYaw = MathUtils.lerpAngleDegrees(transition, living.prevRotationYawHead, living.rotationYawHead);
        float pitch = MathUtils.lerp(transition, living.prevRotationPitch, living.rotationPitch);
        float animationProgress = VanillaAccess.handleRotationFloat(renderer, living, transition);
        float limbDistance = 0F;
        float limbAngle = 0F;

        if (!living.isRiding() && living.isEntityAlive())
        {
            limbDistance = Math.min(MathUtils.lerp(transition, living.prevLimbSwingAmount, living.limbSwingAmount), 1F);
            limbAngle = (living.limbSwing - living.limbSwingAmount * (1F - transition)) * (living.isChild() ? 3F : 1F);
        }

        model.setLivingAnimations(living, limbAngle, limbDistance, transition);
        model.setRotationAngles(limbAngle, limbDistance, animationProgress, headYaw - bodyYaw, pitch, 1F / 16F, living);
    }
}
