package mchorse.bbs_mod.entity;

import mchorse.bbs_mod.BBSMod;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.world.World;

/**
 * A client only, non networked {@link ActorEntity} used purely as a physics
 * body while controlling an actor in the film editor.
 *
 * <p>It is never spawned into the world nor tracked by the server: the film
 * controller ticks it manually every client tick, feeds it movement intent and
 * mirrors its resulting transform back onto the actor's stub entity. Because it
 * lives on the client, {@link net.minecraft.entity.Entity#canMoveVoluntarily()}
 * (which is {@code false} client side) is overridden so vanilla
 * {@code travel()} actually runs, giving faithful walking, jumping, gravity and
 * collision without moving the real player or requiring the mod on the server.</p>
 */
public class PuppetActorEntity extends ActorEntity
{
    public PuppetActorEntity(World world)
    {
        super(BBSMod.ACTOR_ENTITY, world);
    }

    /**
     * Make client side manual movement authoritative so that {@code travel()}
     * and the jump handling in {@code LivingEntity.tickMovement()} run for this
     * entity instead of being skipped (they are gated behind
     * {@code isLogicalSideForUpdatingMovement()}).
     */
    @Override
    public boolean canMoveVoluntarily()
    {
        return true;
    }

    /* The puppet is a controlled prop: the world must never damage, kill or shove it */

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

    /**
     * Feed one tick worth of movement intent. Must be called right before
     * {@link #tick()}. The values mirror the fields vanilla reads in
     * {@code LivingEntity.tickMovement()}: {@code forward} and {@code sideways}
     * are the raw -1..1 movement axes (sideways is positive to the left, to
     * match vanilla's {@code KeyboardInput}).
     */
    public void setMovementInput(float forward, float sideways, boolean jumping, boolean sneaking, boolean sprinting)
    {
        this.forwardSpeed = forward;
        this.sidewaysSpeed = sideways;
        this.upwardSpeed = 0F;
        this.jumping = jumping;

        this.setSneaking(sneaking);
        this.setSprinting(sprinting);

        /* Ground movement in LivingEntity.travel() reads the movementSpeed field,
         * which a plain LivingEntity never fills in (PlayerEntity does this every
         * tick from the attribute). Without it the field stays 0 and the actor
         * only moves while airborne (where a constant off-ground speed is used).
         * Reading the attribute after setSprinting also picks up the sprint boost. */
        this.setMovementSpeed((float) this.getAttributeValue(EntityAttributes.GENERIC_MOVEMENT_SPEED));
    }
}
