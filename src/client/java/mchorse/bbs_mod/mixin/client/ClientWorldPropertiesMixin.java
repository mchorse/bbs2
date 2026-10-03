package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.client.BBSRendering;
import net.minecraft.client.ClientClockManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Holder;
import net.minecraft.world.clock.WorldClock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientClockManager.ClientClockInstance.class)
public class ClientWorldPropertiesMixin
{
    @Inject(method = "totalTicks", at = @At("HEAD"), cancellable = true)
    private void bbs$timeOfDay(CallbackInfoReturnable<Long> info)
    {
        Long time = BBSRendering.getTimeOfDay();
        ClientLevel level = Minecraft.getInstance().level;

        if (time != null && level != null)
        {
            Holder<WorldClock> clock = level.dimensionType().defaultClock().orElse(null);

            if (clock != null && level.clockManager().getInstance(clock) == (Object) this)
            {
                info.setReturnValue(time);
            }
        }
    }
}
