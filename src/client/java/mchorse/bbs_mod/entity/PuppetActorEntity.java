package mchorse.bbs_mod.entity;

import mchorse.bbs_mod.BBSMod;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

public class PuppetActorEntity extends ActorEntity
{
    public PuppetActorEntity(Level world)
    {
        super(BBSMod.ACTOR_ENTITY, world);
    }

    @Override
    protected boolean isLocalClientAuthoritative()
    {
        return true;
    }

    @Override
    public boolean isClientAuthoritative()
    {
        return true;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        return false;
    }

    @Override
    public boolean hurtClient(DamageSource source)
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
        this.zza = forward;
        this.xxa = sideways;
        this.yya = 0F;
        this.jumping = jumping;

        this.setShiftKeyDown(sneaking);
        this.setSprinting(sprinting);

        this.setSpeed((float) this.getAttributeValue(Attributes.MOVEMENT_SPEED));
    }
}
