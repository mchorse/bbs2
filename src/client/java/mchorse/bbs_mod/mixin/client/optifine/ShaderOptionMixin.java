package mchorse.bbs_mod.mixin.client.optifine;

import mchorse.bbs_mod.utils.optifine.ShaderCurves;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.optifine.shaders.config.ShaderOption", remap = false)
public abstract class ShaderOptionMixin
{
    @Shadow
    public abstract String getName();

    @Inject(method = "setValue", at = @At("RETURN"), require = 0)
    private void bbs$optionChanged(String value, CallbackInfoReturnable<Boolean> info)
    {
        ShaderCurves.ShaderVariable variable = ShaderCurves.variableMap.get(this.getName());

        if (info.getReturnValue() && variable != null)
        {
            try
            {
                variable.defaultValue = Float.parseFloat(value);
            }
            catch (NumberFormatException e)
            {}
        }
    }
}
