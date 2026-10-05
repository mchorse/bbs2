package mchorse.bbs_mod.actions.types;

import mchorse.bbs_mod.actions.SuperFakePlayer;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.utils.clips.Clip;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import mchorse.bbs_mod.utils.RayTracing;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;

public class AttackActionClip extends ActionClip
{
    public final ValueFloat damage = new ValueFloat("damage", 0F);

    public AttackActionClip()
    {
        super();

        this.add(this.damage);
    }

    @Override
    public void applyAction(EntityLivingBase actor, SuperFakePlayer player, Film film, Replay replay, int tick)
    {
        float damage = this.damage.get();

        if (damage <= 0F)
        {
            return;
        }

        this.applyPositionRotation(player, film, replay, tick);

        RayTraceResult hit = RayTracing.rayTraceEntity(actor == null ? player : actor, player.world, player.getPositionEyes(1F), player.getLook(1F), 6D);

        if (hit.typeOfHit == RayTraceResult.Type.ENTITY)
        {
            hit.entityHit.attackEntityFrom(DamageSource.causeMobDamage(player), damage);
        }

    }

    @Override
    protected Clip create()
    {
        return new AttackActionClip();
    }
}
