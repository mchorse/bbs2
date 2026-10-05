package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.BBSModClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.Minecraft;

@Mixin(Minecraft.class)
public class MinecraftMixin
{
    @Inject(method = "shutdownMinecraftApplet", at = @At("HEAD"))
    private void bbs$shutdown(CallbackInfo info)
    {
        BBSModClient.shutdown();
    }
}
