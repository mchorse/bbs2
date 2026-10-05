package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.client.BBSRendering;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(World.class)
public class ClientWorldPropertiesMixin
{
    @Inject(method = "getWorldTime", at = @At("HEAD"), cancellable = true)
    public void onGetTimeOfDay(CallbackInfoReturnable<Long> info)
    {
        Long timeOfDay = BBSRendering.getTimeOfDay();

        if ((Object) this instanceof WorldClient && timeOfDay != null)
        {
            info.setReturnValue(timeOfDay);
        }
    }
}