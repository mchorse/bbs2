package mchorse.bbs_mod.mixin;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.morphing.IMorphProvider;
import mchorse.bbs_mod.morphing.Morph;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityPlayer.class)
public class PlayerEntityMixin
{
    @Inject(method = "writeEntityToNBT", at = @At("TAIL"))
    public void onWriteCustomDataToNbt(NBTTagCompound nbt, CallbackInfo info)
    {
        if (this instanceof IMorphProvider provider)
        {
            nbt.setTag("BBSMorph", provider.getMorph().toNbt());
        }
    }

    @Inject(method = "readEntityFromNBT", at = @At("TAIL"))
    public void onReadCustomDataFromNbt(NBTTagCompound nbt, CallbackInfo info)
    {
        if (this instanceof IMorphProvider provider)
        {
            if (nbt.hasKey("BBSMorph"))
            {
                provider.getMorph().fromNbt(nbt.getCompoundTag("BBSMorph"));
            }
        }
    }

    @Inject(method = "updateSize", at = @At("RETURN"))
    public void onUpdateSize(CallbackInfo info)
    {
        Morph morph = ((IMorphProvider) this).getMorph();

        if (morph.getForm() != null && morph.getForm().hitbox.get())
        {
            Morph.resizeEntity((EntityPlayer) (Object) this, morph.getForm());
        }
    }

    @Inject(method = "getEyeHeight", at = @At("HEAD"), cancellable = true)
    public void getEyeHeight(CallbackInfoReturnable<Float> info)
    {
        if (this instanceof IMorphProvider provider)
        {
            Morph morph = provider.getMorph();

            if (morph != null)
            {
                Form form = morph.getForm();

                if (form != null && form.hitbox.get())
                {
                    EntityPlayer player = (EntityPlayer) (Object) this;
                    float height = form.hitboxHeight.get() * (player.isSneaking() ? form.hitboxSneakMultiplier.get() : 1F);

                    info.setReturnValue(form.hitboxEyeHeight.get() * height);
                }
            }
        }
    }
}