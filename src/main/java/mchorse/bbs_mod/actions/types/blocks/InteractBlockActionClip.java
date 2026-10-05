package mchorse.bbs_mod.actions.types.blocks;

import mchorse.bbs_mod.actions.SuperFakePlayer;
import mchorse.bbs_mod.actions.types.ActionClip;
import mchorse.bbs_mod.actions.values.ValueBlockHitResult;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.utils.clips.Clip;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.RayTraceResult;

public class InteractBlockActionClip extends ActionClip
{
    public final ValueBlockHitResult hit = new ValueBlockHitResult("hit");
    public final ValueBoolean hand = new ValueBoolean("hand", true);

    public InteractBlockActionClip()
    {
        super();

        this.add(this.hit);
        this.add(this.hand);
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
        this.applyPositionRotation(player, film, replay, tick);

        RayTraceResult result = this.hit.getHitResult(film);

        BlockPos pos = result.getBlockPos();
        IBlockState state = player.world.getBlockState(pos);

        state.getBlock().onBlockActivated(player.world, pos, state, player, this.hand.get() ? EnumHand.MAIN_HAND : EnumHand.OFF_HAND, result.sideHit, (float) (result.hitVec.x - pos.getX()), (float) (result.hitVec.y - pos.getY()), (float) (result.hitVec.z - pos.getZ()));
    }

    @Override
    protected Clip create()
    {
        return new InteractBlockActionClip();
    }
}
