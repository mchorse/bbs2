package mchorse.bbs_mod.forms.entities;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.morphing.Morph;
import mchorse.bbs_mod.utils.AABB;
import net.minecraft.entity.Entity;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public class MCEntity implements IEntity
{
    private Entity mcEntity;
    private LimbAnimator limbAnimator;

    private float prevPrevBodyYaw;
    private Vec3d lastVelocity = Vec3d.ZERO;

    private float[] extraVariables = new float[10];
    private float[] prevExtraVariables = new float[10];

    public MCEntity(Entity mcEntity)
    {
        this.mcEntity = mcEntity;
        this.limbAnimator = mcEntity instanceof EntityLivingBase ? new LimbAnimator((EntityLivingBase) mcEntity) : null;
    }

    public Entity getMcEntity()
    {
        return this.mcEntity;
    }

    @Override
    public void setWorld(World world)
    {}

    @Override
    public World getWorld()
    {
        return this.mcEntity.world;
    }

    @Override
    public Form getForm()
    {
        Morph morph = Morph.getMorph(this.mcEntity);

        return morph == null ? null : morph.getForm();
    }

    @Override
    public void setForm(Form form)
    {
        Morph morph = Morph.getMorph(this.mcEntity);

        if (morph != null)
        {
            morph.setForm(form);
        }
    }

    @Override
    public ItemStack getEquipmentStack(EntityEquipmentSlot slot)
    {
        if (this.mcEntity instanceof EntityLivingBase living)
        {
            return living.getItemStackFromSlot(slot);
        }

        return ItemStack.EMPTY;
    }

    @Override
    public void setEquipmentStack(EntityEquipmentSlot slot, ItemStack stack)
    {
        if (this.mcEntity instanceof EntityLivingBase living)
        {
            living.setItemStackToSlot(slot, stack == null ? ItemStack.EMPTY : stack);
        }
    }

    @Override
    public int getSelectedSlot()
    {
        if (this.mcEntity instanceof EntityPlayer player)
        {
            return player.inventory.currentItem;
        }

        return 0;
    }

    @Override
    public boolean isSneaking()
    {
        return this.mcEntity.isSneaking();
    }

    @Override
    public void setSneaking(boolean sneaking)
    {
        this.mcEntity.setSneaking(sneaking);
    }

    @Override
    public boolean isSprinting()
    {
        return this.mcEntity.isSprinting();
    }

    @Override
    public void setSprinting(boolean sprinting)
    {
        this.mcEntity.setSprinting(sprinting);
    }

    @Override
    public boolean isOnGround()
    {
        return this.mcEntity.onGround;
    }

    @Override
    public void setOnGround(boolean ground)
    {
        this.mcEntity.onGround = ground;
    }

    @Override
    public void swingArm()
    {
        if (this.mcEntity instanceof EntityLivingBase living)
        {
            living.swingArm(EnumHand.MAIN_HAND);
        }
    }

    @Override
    public float getHandSwingProgress(float tickDelta)
    {
        if (this.mcEntity instanceof EntityLivingBase living)
        {
            return living.getSwingProgress(tickDelta);
        }

        return 0F;
    }

    @Override
    public int getAge()
    {
        return this.mcEntity.ticksExisted;
    }

    @Override
    public void setAge(int ticks)
    {
        this.mcEntity.ticksExisted = ticks;
    }

    @Override
    public float getFallDistance()
    {
        return this.mcEntity.fallDistance;
    }

    @Override
    public void setFallDistance(float fallDistance)
    {
        this.mcEntity.fallDistance = fallDistance;
    }

    @Override
    public int getHurtTimer()
    {
        if (this.mcEntity instanceof EntityLivingBase living)
        {
            return living.hurtTime;
        }

        return 0;
    }

    @Override
    public void setHurtTimer(int hurtTimer)
    {
        if (this.mcEntity instanceof EntityLivingBase living)
        {
            living.hurtTime = hurtTimer;
        }
    }

    @Override
    public double getX()
    {
        return this.mcEntity.posX;
    }

    @Override
    public double getPrevX()
    {
        return this.mcEntity.prevPosX;
    }

    @Override
    public void setPrevX(double x)
    {
        this.mcEntity.prevPosX = x;
    }

    @Override
    public double getY()
    {
        return this.mcEntity.posY;
    }

    @Override
    public double getPrevY()
    {
        return this.mcEntity.prevPosY;
    }

    @Override
    public void setPrevY(double y)
    {
        this.mcEntity.prevPosY = y;
    }

    @Override
    public double getZ()
    {
        return this.mcEntity.posZ;
    }

    @Override
    public double getPrevZ()
    {
        return this.mcEntity.prevPosZ;
    }

    @Override
    public void setPrevZ(double z)
    {
        this.mcEntity.prevPosZ = z;
    }

    @Override
    public void setPosition(double x, double y, double z)
    {
        this.mcEntity.setPosition(x, y, z);
    }

    @Override
    public double getEyeHeight()
    {
        return this.mcEntity.getEyeHeight();
    }

    @Override
    public Vec3d getVelocity()
    {
        return new Vec3d(this.mcEntity.motionX, this.mcEntity.motionY, this.mcEntity.motionZ);
    }

    @Override
    public void setVelocity(float x, float y, float z)
    {
        this.mcEntity.motionX = x;
        this.mcEntity.motionY = y;
        this.mcEntity.motionZ = z;
    }

    @Override
    public Vec3d getPrevVelocity()
    {
        return this.lastVelocity;
    }

    @Override
    public void setPrevVelocity(float x, float y, float z)
    {
        this.lastVelocity = new Vec3d(x, y, z);
    }

    @Override
    public float getYaw()
    {
        return this.mcEntity.rotationYaw;
    }

    @Override
    public float getPrevYaw()
    {
        return this.mcEntity.prevRotationYaw;
    }

    @Override
    public void setYaw(float yaw)
    {
        this.mcEntity.rotationYaw = yaw;
    }

    @Override
    public void setPrevYaw(float prevYaw)
    {
        this.mcEntity.prevRotationYaw = prevYaw;
    }

    @Override
    public float getHeadYaw()
    {
        if (this.mcEntity instanceof EntityLivingBase living)
        {
            return living.rotationYawHead;
        }

        return this.mcEntity.rotationYaw;
    }

    @Override
    public float getPrevHeadYaw()
    {
        if (this.mcEntity instanceof EntityLivingBase living)
        {
            return living.prevRotationYawHead;
        }

        return this.mcEntity.prevRotationYaw;
    }

    @Override
    public void setHeadYaw(float headYaw)
    {
        this.mcEntity.setRotationYawHead(headYaw);
    }

    @Override
    public void setPrevHeadYaw(float prevHeadYaw)
    {
        if (this.mcEntity instanceof EntityLivingBase living)
        {
            living.prevRotationYawHead = prevHeadYaw;
        }
    }

    @Override
    public float getPitch()
    {
        return this.mcEntity.rotationPitch;
    }

    @Override
    public float getPrevPitch()
    {
        return this.mcEntity.prevRotationPitch;
    }

    @Override
    public void setPitch(float pitch)
    {
        this.mcEntity.rotationPitch = pitch;
    }

    @Override
    public void setPrevPitch(float prevPitch)
    {
        this.mcEntity.prevRotationPitch = prevPitch;
    }

    @Override
    public float getBodyYaw()
    {
        if (this.mcEntity instanceof EntityLivingBase living)
        {
            return living.renderYawOffset;
        }

        return this.getHeadYaw();
    }

    @Override
    public float getPrevBodyYaw()
    {
        if (this.mcEntity instanceof EntityLivingBase living)
        {
            return living.prevRenderYawOffset;
        }

        return this.getPrevHeadYaw();
    }

    @Override
    public float getPrevPrevBodyYaw()
    {
        return this.prevPrevBodyYaw;
    }

    @Override
    public void setBodyYaw(float bodyYaw)
    {
        this.mcEntity.setRenderYawOffset(bodyYaw);
    }

    @Override
    public void setPrevBodyYaw(float prevBodyYaw)
    {
        if (this.mcEntity instanceof EntityLivingBase living)
        {
            living.prevRenderYawOffset = prevBodyYaw;
        }
    }

    @Override
    public void setPrevPrevBodyYaw(float prevPrevBodyYaw)
    {
        this.prevPrevBodyYaw = prevPrevBodyYaw;
    }

    @Override
    public float[] getExtraVariables()
    {
        return this.extraVariables;
    }

    @Override
    public float[] getPrevExtraVariables()
    {
        return this.prevExtraVariables;
    }

    @Override
    public AABB getPickingHitbox()
    {
        float w = this.mcEntity.width;
        float h = this.mcEntity.height;

        return new AABB(this.getX() - w / 2, this.getY(), this.getZ() - w / 2, w, h, w);
    }

    @Override
    public void update()
    {
        this.lastVelocity = this.getVelocity();
        this.prevPrevBodyYaw = this.getPrevBodyYaw();

        for (int i = 0; i < this.extraVariables.length; i++)
        {
            this.prevExtraVariables[i] = this.extraVariables[i];
        }
    }

    @Override
    public LimbAnimator getLimbAnimator()
    {
        if (this.mcEntity instanceof EntityLivingBase living)
        {
            return this.limbAnimator;
        }

        return null;
    }

    @Override
    public float getLimbPos(float tickDelta)
    {
        if (this.mcEntity instanceof EntityLivingBase living)
        {
            return this.limbAnimator.getPos(tickDelta);
        }

        return 0F;
    }

    @Override
    public float getLimbSpeed(float tickDelta)
    {
        if (this.mcEntity instanceof EntityLivingBase living)
        {
            return this.limbAnimator.getSpeed(tickDelta);
        }

        return 0F;
    }

    @Override
    public float getLeaningPitch(float tickDelta)
    {
        if (this.mcEntity instanceof EntityLivingBase living)
        {
            return this.isSwimming() ? 1F : 0F;
        }

        return 0F;
    }

    @Override
    public boolean isTouchingWater()
    {
        return this.mcEntity.isInWater();
    }

    @Override
    public boolean isSwimming()
    {
        return (this.mcEntity.isInWater() && !this.mcEntity.onGround);
    }

    @Override
    public void setSwimming(boolean swimming)
    {}

    @Override
    public boolean isRiding()
    {
        return this.mcEntity.isRiding();
    }

    @Override
    public void setRiding(boolean riding)
    {}

    @Override
    public boolean hasLivingVehicle()
    {
        return this.mcEntity.getRidingEntity() instanceof EntityLivingBase;
    }

    @Override
    public void setLivingVehicle(boolean livingVehicle)
    {}

    @Override
    public float getVehicleBodyYaw()
    {
        if (this.mcEntity.getRidingEntity() instanceof EntityLivingBase living)
        {
            return living.renderYawOffset;
        }

        return 0F;
    }

    @Override
    public void setVehicleBodyYaw(float vehicleBodyYaw)
    {}

    @Override
    public float getPrevVehicleBodyYaw()
    {
        if (this.mcEntity.getRidingEntity() instanceof EntityLivingBase living)
        {
            return living.prevRenderYawOffset;
        }

        return 0F;
    }

    @Override
    public void setPrevVehicleBodyYaw(float prevVehicleBodyYaw)
    {}

    @Override
    public boolean isFlying()
    {
        if (this.mcEntity instanceof EntityPlayer player)
        {
            return player.capabilities.isFlying || this.isFallFlying();
        }

        return this.isFallFlying();
    }

    @Override
    public void setFlying(boolean flying)
    {}

    @Override
    public EntityPose getEntityPose()
    {
        return this.isFallFlying() ? EntityPose.FALL_FLYING : this.isSwimming() ? EntityPose.SWIMMING : this.isSneaking() ? EntityPose.CROUCHING : EntityPose.STANDING;
    }

    @Override
    public int getRoll()
    {
        if (this.mcEntity instanceof EntityLivingBase living)
        {
            return living.getTicksElytraFlying();
        }

        return 0;
    }

    @Override
    public void setRoll(int roll)
    {}

    @Override
    public boolean isFallFlying()
    {
        if (this.mcEntity instanceof EntityLivingBase living)
        {
            return living.isElytraFlying();
        }

        return false;
    }

    @Override
    public void setFallFlying(boolean fallFlying)
    {}

    @Override
    public Vec3d getRotationVec(float transition)
    {
        return this.mcEntity.getLook(transition);
    }

    @Override
    public Vec3d lerpVelocity(float transition)
    {
        Vec3d velocity = this.getVelocity();

        return this.lastVelocity.add(velocity.subtract(this.lastVelocity).scale(transition));
    }

    @Override
    public boolean isUsingRiptide()
    {
        if (this.mcEntity instanceof EntityLivingBase living)
        {
            return false;
        }

        return false;
    }
}