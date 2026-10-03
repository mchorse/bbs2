package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.client.BBSWorldEnvironment;
import net.minecraft.client.renderer.SkyRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(SkyRenderer.class)
public class SkyRendererMixin
{
    @ModifyConstant(method = "renderSunMoonAndStars", constant = @Constant(floatValue = -90F))
    private float bbs$rotateSun(float rotation)
    {
        return rotation + BBSWorldEnvironment.current().sunRotation();
    }
}
