package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.graphics.SpecularCapture;
import net.minecraft.client.gl.ShaderProgram;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ShaderProgram.class)
public class ShaderProgramMixin
{
    @Inject(method = "bind", at = @At("TAIL"))
    private void bbs$substituteSpecular(CallbackInfo info)
    {
        if (SpecularCapture.isActive())
        {
            SpecularCapture.substitute((ShaderProgram) (Object) this);
        }
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void bbs$releaseSpecular(CallbackInfo info)
    {
        SpecularCapture.release((ShaderProgram) (Object) this);
    }
}
