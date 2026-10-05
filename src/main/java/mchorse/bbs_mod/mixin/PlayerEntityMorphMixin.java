package mchorse.bbs_mod.mixin;

import mchorse.bbs_mod.morphing.IMorphProvider;
import mchorse.bbs_mod.morphing.Morph;
import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityPlayer.class)
public abstract class PlayerEntityMorphMixin implements IMorphProvider
{
    @Unique
    private Morph bbs$morph;

    @Override
    public Morph getMorph()
    {
        if (this.bbs$morph == null)
        {
            this.bbs$morph = new Morph((EntityPlayer) (Object) this);
        }

        return this.bbs$morph;
    }

    @Inject(method = "onUpdate", at = @At("HEAD"))
    private void bbs$updateMorph(CallbackInfo info)
    {
        this.getMorph().update();
    }
}
