package mchorse.bbs_mod.mixin;

import mchorse.bbs_mod.BBSMod;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import mchorse.bbs_mod.actions.types.blocks.BreakBlockActionClip;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.world.WorldServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(World.class)
public class WorldMixin
{
    @Inject(method = "setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;I)Z", at = @At("HEAD"))
    public void onSetBlockState(BlockPos pos, IBlockState state, int flags, CallbackInfoReturnable<Boolean> info)
    {
        if ((Object) this instanceof WorldServer world)
        {
            BBSMod.getActions().changedBlock(pos, world.getBlockState(pos), world.getTileEntity(pos));
        }
    }
    @Inject(method = "sendBlockBreakProgress", at = @At("HEAD"))
    public void onSetBlockBreakingInfo(int entityId, BlockPos pos, int progress, CallbackInfo info)
    {
        if (!((Object) this instanceof WorldServer serverWorld))
        {
            return;
        }
        Entity entity = serverWorld.getEntityByID(entityId);

        if (entity instanceof EntityPlayerMP player)
        {
            BBSMod.getActions().addAction(player, () ->
            {
                BreakBlockActionClip clip = new BreakBlockActionClip();

                clip.x.set(pos.getX());
                clip.y.set(pos.getY());
                clip.z.set(pos.getZ());
                clip.progress.set(progress);

                return clip;
            });
        }
    }

}