package mchorse.bbs_mod.mixin;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.actions.types.item.UseBlockItemActionClip;
import mchorse.bbs_mod.actions.types.item.UseItemActionClip;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ActionResult;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
public class ItemStackMixin
{
    @Inject(method = "useItemRightClick", at = @At("HEAD"))
    public void onUse(World world, EntityPlayer user, EnumHand hand, CallbackInfoReturnable<ActionResult<ItemStack>> info)
    {
        if (user instanceof EntityPlayerMP player)
        {
            BBSMod.getActions().addAction(player, () ->
            {
                UseItemActionClip clip = new UseItemActionClip();

                clip.itemStack.set(user.getHeldItem(hand).copy());
                clip.hand.set(hand == EnumHand.MAIN_HAND);

                return clip;
            });
        }
    }

    @Inject(method = "onItemUse", at = @At("HEAD"))
    public void onUseOnBlock(EntityPlayer user, World world, BlockPos pos, EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ, CallbackInfoReturnable<EnumActionResult> info)
    {
        if (user instanceof EntityPlayerMP player)
        {
            BBSMod.getActions().addAction(player, () ->
            {
                UseBlockItemActionClip clip = new UseBlockItemActionClip();

                clip.hit.setHitResult(pos, side, hitX, hitY, hitZ);
                clip.itemStack.set(user.getHeldItem(hand).copy());
                clip.hand.set(hand == EnumHand.MAIN_HAND);

                return clip;
            });
        }
    }
}