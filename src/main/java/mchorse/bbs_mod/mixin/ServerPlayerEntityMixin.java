package mchorse.bbs_mod.mixin;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.actions.types.item.ItemDropActionClip;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityPlayer.class)
public class ServerPlayerEntityMixin
{
    @Inject(method = "dropItem(Lnet/minecraft/item/ItemStack;ZZ)Lnet/minecraft/entity/item/EntityItem;", at = @At("RETURN"))
    public void onDropItem(CallbackInfoReturnable<EntityItem> info)
    {
        EntityItem entity = info.getReturnValue();

        if (entity != null && (Object) this instanceof EntityPlayerMP)
        {
            EntityPlayerMP player = (EntityPlayerMP) (Object) this;
            BBSMod.getActions().addAction(player, () ->
            {
                ItemDropActionClip actionClip = new ItemDropActionClip();

                actionClip.velocityX.set((float) entity.motionX);
                actionClip.velocityY.set((float) entity.motionY);
                actionClip.velocityZ.set((float) entity.motionZ);
                actionClip.posX.set(entity.posX);
                actionClip.posY.set(entity.posY);
                actionClip.posZ.set(entity.posZ);
                actionClip.itemStack.set(entity.getItem().copy());

                return actionClip;
            });
        }
    }
}