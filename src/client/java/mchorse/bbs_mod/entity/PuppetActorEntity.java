package mchorse.bbs_mod.entity;

import mchorse.bbs_mod.BBSMod;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;

public class PuppetActorEntity extends ActorEntity
{
    public PuppetActorEntity(World world)
    {
        super(world);
    }

    @Override
    public boolean isServerWorld()
    {
        return true;
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount)
    {
        return false;
    }

    @Override
    public boolean canBePushed()
    {
        return false;
    }

    public void setMovementInput(float forward, float sideways, boolean jumping, boolean sneaking, boolean sprinting)
    {
        this.moveForward = forward;
        this.moveStrafing = sideways;
        this.moveVertical = 0F;
        this.isJumping = jumping;

        this.setSneaking(sneaking);
        this.setSprinting(sprinting);

        this.setAIMoveSpeed((float) this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue());
    }
}
