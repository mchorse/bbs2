package mchorse.bbs_mod.actions.types.item;

import mchorse.bbs_mod.actions.SuperFakePlayer;
import mchorse.bbs_mod.actions.values.ValueBlockHitResult;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.items.GunItem;
import mchorse.bbs_mod.utils.clips.Clip;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.EnumHand;

public class UseBlockItemActionClip extends ItemActionClip
{
    public final ValueBlockHitResult hit = new ValueBlockHitResult("hit");

    public UseBlockItemActionClip()
    {
        super();

        this.add(this.hit);
    }

    @Override
    public void shift(double dx, double dy, double dz)
    {
        super.shift(dx, dy, dz);

        this.hit.shift(dx, dy, dz);
    }

    @Override
    public void applyAction(EntityLivingBase actor, SuperFakePlayer player, Film film, Replay replay, int tick)
    {
        EnumHand hand = this.hand.get() ? EnumHand.MAIN_HAND : EnumHand.OFF_HAND;
        ItemStack copy = this.itemStack.get().copy();

        GunItem.actor = actor;

        try
        {
            this.applyPositionRotation(player, film, replay, tick);
            player.setHeldItem(hand, copy);

            RayTraceResult result = this.hit.getHitResult(film);
            BlockPos pos = result.getBlockPos();

            copy.onItemUse(player, player.world, pos, hand, result.sideHit, (float) (result.hitVec.x - pos.getX()), (float) (result.hitVec.y - pos.getY()), (float) (result.hitVec.z - pos.getZ()));
        }
        finally
        {
            player.setHeldItem(hand, ItemStack.EMPTY);
            GunItem.actor = null;
        }

    }

    @Override
    protected Clip create()
    {
        return new UseBlockItemActionClip();
    }
}