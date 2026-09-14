package mchorse.bbs_mod.forms.entities;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.utils.AABB;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LimbAnimator;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Interface that provides access to an "Entity" within forms for rendering
 * and updating.
 */
public interface IEntity
{
    public void setWorld(World world);

    public World getWorld();

    public Form getForm();

    public void setForm(Form form);

    public default boolean isVisible(float transition)
    {
        return true;
    }

    public ItemStack getEquipmentStack(EquipmentSlot slot);

    public void setEquipmentStack(EquipmentSlot slot, ItemStack stack);

    public int getSelectedSlot();

    public boolean isSneaking();

    public void setSneaking(boolean sneaking);

    public boolean isSprinting();

    public void setSprinting(boolean sprinting);

    public boolean isOnGround();

    public void setOnGround(boolean ground);

    public void swingArm();

    public float getHandSwingProgress(float tickDelta);

    public int getAge();

    public void setAge(int ticks);

    public float getFallDistance();

    public void setFallDistance(float fallDistance);

    public int getHurtTimer();

    public void setHurtTimer(int hurtTimer);

    public double getX();

    public double getPrevX();

    public void setPrevX(double x);

    public double getY();

    public double getPrevY();

    public void setPrevY(double y);

    public double getZ();

    public double getPrevZ();

    public void setPrevZ(double z);

    public void setPosition(double x, double y, double z);

    public double getEyeHeight();

    public Vec3d getVelocity();

    public void setVelocity(float x, float y, float z);

    public Vec3d getPrevVelocity();

    public void setPrevVelocity(float x, float y, float z);

    public float getYaw();

    public float getPrevYaw();

    public void setYaw(float yaw);

    public void setPrevYaw(float prevYaw);

    public float getHeadYaw();

    public float getPrevHeadYaw();

    public void setHeadYaw(float headYaw);

    public void setPrevHeadYaw(float prevHeadYaw);

    public float getPitch();

    public float getPrevPitch();

    public void setPitch(float pitch);

    public void setPrevPitch(float prevPitch);

    public float getBodyYaw();

    public float getPrevBodyYaw();

    public float getPrevPrevBodyYaw();

    public void setBodyYaw(float bodyYaw);

    public void setPrevBodyYaw(float prevBodyYaw);

    public void setPrevPrevBodyYaw(float prevPrevBodyYaw);

    public float[] getExtraVariables();

    public float[] getPrevExtraVariables();

    public AABB getPickingHitbox();

    public void update();

    public default void copy(IEntity entity)
    {
        this.setForm(entity.getForm());
        this.copyMovement(entity);

        float[] extraVariables = this.getExtraVariables();
        float[] prevExtraVariables = this.getPrevExtraVariables();

        for (int i = 0; i < extraVariables.length; i++)
        {
            extraVariables[i] = entity.getExtraVariables()[i];
            prevExtraVariables[i] = entity.getPrevExtraVariables()[i];
        }
    }

    /**
     * Copy only the kinematic state (transform, previous transform, velocity and
     * movement flags) from the given entity, leaving the form, equipment and
     * extra variables untouched. Used to mirror a physics puppet onto the actor's
     * stub entity while it is being controlled.
     */
    public default void copyMovement(IEntity entity)
    {
        this.setSneaking(entity.isSneaking());
        this.setSprinting(entity.isSprinting());
        this.setOnGround(entity.isOnGround());
        this.setSwimming(entity.isSwimming());
        this.setRiding(entity.isRiding());
        this.setLivingVehicle(entity.hasLivingVehicle());
        this.setPrevVehicleBodyYaw(entity.getPrevVehicleBodyYaw());
        this.setVehicleBodyYaw(entity.getVehicleBodyYaw());
        this.setFlying(entity.isFlying());
        this.setFallFlying(entity.isFallFlying());
        this.setRoll(entity.getRoll());
        this.setFallDistance(entity.getFallDistance());
        this.setHurtTimer(entity.getHurtTimer());

        this.setPrevX(entity.getPrevX());
        this.setPrevY(entity.getPrevY());
        this.setPrevZ(entity.getPrevZ());
        this.setPosition(entity.getX(), entity.getY(), entity.getZ());

        this.setPrevYaw(entity.getPrevYaw());
        this.setPrevHeadYaw(entity.getPrevHeadYaw());
        this.setPrevPitch(entity.getPrevPitch());
        this.setPrevBodyYaw(entity.getPrevBodyYaw());
        this.setPrevPrevBodyYaw(entity.getPrevPrevBodyYaw());

        this.setYaw(entity.getYaw());
        this.setHeadYaw(entity.getHeadYaw());
        this.setPitch(entity.getPitch());
        this.setBodyYaw(entity.getBodyYaw());

        Vec3d prevVelocity = entity.getPrevVelocity();

        this.setPrevVelocity((float) prevVelocity.x, (float) prevVelocity.y, (float) prevVelocity.z);
        this.setVelocity((float) entity.getVelocity().x, (float) entity.getVelocity().y, (float) entity.getVelocity().z);
    }

    public LimbAnimator getLimbAnimator();

    public float getLimbPos(float tickDelta);

    public float getLimbSpeed(float tickDelta);

    /* Swimming */

    public float getLeaningPitch(float tickDelta);

    public boolean isTouchingWater();

    public boolean isSwimming();

    public void setSwimming(boolean swimming);

    public boolean isRiding();

    public void setRiding(boolean riding);

    public boolean hasLivingVehicle();

    public void setLivingVehicle(boolean livingVehicle);

    public float getVehicleBodyYaw();

    public void setVehicleBodyYaw(float vehicleBodyYaw);

    public float getPrevVehicleBodyYaw();

    public void setPrevVehicleBodyYaw(float prevVehicleBodyYaw);

    /**
     * Body yaw used to draw the form. Matches {@code LivingEntityRenderer} when
     * the entity is a passenger of a living vehicle: the body follows the mount,
     * the head can look ±85°, and past 50° the body catches up.
     */
    public default float getRenderBodyYaw(float tickDelta)
    {
        float bodyYaw = MathHelper.lerpAngleDegrees(tickDelta, this.getPrevBodyYaw(), this.getBodyYaw());
        float headYaw = MathHelper.lerpAngleDegrees(tickDelta, this.getPrevHeadYaw(), this.getHeadYaw());

        if (this.hasLivingVehicle())
        {
            bodyYaw = MathHelper.lerpAngleDegrees(tickDelta, this.getPrevVehicleBodyYaw(), this.getVehicleBodyYaw());

            float netHead = headYaw - bodyYaw;
            float clamped = MathHelper.wrapDegrees(netHead);

            if (clamped < -85F)
            {
                clamped = -85F;
            }

            if (clamped >= 85F)
            {
                clamped = 85F;
            }

            bodyYaw = headYaw - clamped;

            if (clamped * clamped > 2500F)
            {
                bodyYaw += clamped * 0.2F;
            }
        }

        return bodyYaw;
    }

    public default float getRenderNetHeadYaw(float tickDelta)
    {
        float headYaw = MathHelper.lerpAngleDegrees(tickDelta, this.getPrevHeadYaw(), this.getHeadYaw());

        return headYaw - this.getRenderBodyYaw(tickDelta);
    }

    public boolean isFlying();

    public void setFlying(boolean flying);

    public EntityPose getEntityPose();

    public int getRoll();

    public void setRoll(int roll);

    public boolean isFallFlying();

    public void setFallFlying(boolean fallFlying);

    public Vec3d getRotationVec(float transition);

    public Vec3d lerpVelocity(float transition);

    public boolean isUsingRiptide();
}
