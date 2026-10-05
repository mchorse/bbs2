package mchorse.bbs_mod.forms.entities;

import net.minecraft.entity.EntityLivingBase;

public class LimbAnimator
{
    private final EntityLivingBase entity;
    private float prevSpeed;
    private float speed;
    private float pos;

    public LimbAnimator()
    {
        this(null);
    }

    public LimbAnimator(EntityLivingBase entity)
    {
        this.entity = entity;
    }

    public float getPrevSpeed()
    {
        return this.entity == null ? this.prevSpeed : this.entity.prevLimbSwingAmount;
    }

    public float getSpeed()
    {
        return this.entity == null ? this.speed : this.entity.limbSwingAmount;
    }

    public float getPos()
    {
        return this.entity == null ? this.pos : this.entity.limbSwing;
    }

    public float getSpeed(float tickDelta)
    {
        return this.getPrevSpeed() + (this.getSpeed() - this.getPrevSpeed()) * tickDelta;
    }

    public float getPos(float tickDelta)
    {
        return this.getPos() - this.getSpeed() * (1F - tickDelta);
    }

    public void setSpeed(float speed)
    {
        this.speed = speed;

        if (this.entity != null)
        {
            this.entity.limbSwingAmount = speed;
        }
    }

    public void updateLimbs(float speed, float multiplier)
    {
        this.prevSpeed = this.getSpeed();
        this.speed = this.prevSpeed + (speed - this.prevSpeed) * multiplier;
        this.pos = this.getPos() + this.speed;

        if (this.entity != null)
        {
            this.entity.prevLimbSwingAmount = this.prevSpeed;
            this.entity.limbSwingAmount = this.speed;
            this.entity.limbSwing = this.pos;
        }
    }

    public void apply(EntityLivingBase entity)
    {
        entity.prevLimbSwingAmount = this.getPrevSpeed();
        entity.limbSwingAmount = this.getSpeed();
        entity.limbSwing = this.getPos();
    }
}
