package mchorse.bbs_mod.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mchorse.bbs_mod.forms.renderers.mob.MobRenderContext;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ModelFeatureRenderer.class)
public abstract class ModelFeatureRendererMixin
{
    @WrapMethod(method = "prepareModel")
    private void onPrepare(ModelFeatureRenderer.Submit<?> submit, Operation<Void> original)
    {
        MobRenderContext context = MobRenderContext.current();

        try
        {
            original.call(submit);
        }
        finally
        {
            if (context != null)
            {
                context.restorePose();
            }
        }
    }

    @WrapOperation(method = "prepareModel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/Model;setupAnim(Ljava/lang/Object;)V"))
    private void onAnimate(Model<?> model, Object state, Operation<Void> original)
    {
        MobRenderContext context = MobRenderContext.current();

        if (context != null)
        {
            context.restorePose();
        }

        original.call(model, state);

        if (context != null)
        {
            context.applyPose(model, state);
        }
    }
}
