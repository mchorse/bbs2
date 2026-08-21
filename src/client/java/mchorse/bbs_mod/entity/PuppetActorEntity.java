package mchorse.bbs_mod.entity;

import mchorse.bbs_mod.BBSMod;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.world.World;

public class PuppetActorEntity extends ActorEntity
{
    public PuppetActorEntity(World world)
    {
        super(BBSMod.ACTOR_ENTITY, world);
    }

    @Override
    public boolean canMoveVoluntarily()
    {
        return true;
    }

    @Override
    public boolean damage(DamageSource source, float amount)
    {
        return false;
    }

    @Override
    public boolean isPushable()
    {
        return false;
    }

    public void setMovementInput(float forward, float sideways, boolean jumping, boolean sneaking, boolean sprinting)
    {
        this.forwardSpeed = forward;
        this.sidewaysSpeed = sideways;
        this.upwardSpeed = 0F;
        this.jumping = jumping;

        this.setSneaking(sneaking);
        this.setSprinting(sprinting);

        this.setMovementSpeed((float) this.getAttributeValue(EntityAttributes.GENERIC_MOVEMENT_SPEED));
    }
}
