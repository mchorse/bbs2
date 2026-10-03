package mchorse.bbs_mod.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import mchorse.bbs_mod.client.BBSWorldRendering;
import mchorse.bbs_mod.client.renderer.MorphRenderer;
import mchorse.bbs_mod.graphics.BBSScene;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderDispatcher.class)
public class EntityRenderDispatcherMixin
{
    @Inject(method = "extractEntity", at = @At("RETURN"))
    private <E extends Entity> void bbs$extractMorph(E entity, float transition, CallbackInfoReturnable<EntityRenderState> info)
    {
        if (entity instanceof LivingEntity living && info.getReturnValue() instanceof LivingEntityRenderState state)
        {
            EntityRenderer<?, ?> renderer = ((EntityRenderDispatcher) (Object) this).getRenderer(entity);
            float whiteOverlay = renderer instanceof LivingEntityRendererInvoker invoker ? invoker.bbs$getWhiteOverlayProgress(state) : 0F;

            state.setData(MorphRenderer.FORM, MorphRenderer.extract(living, state, transition, whiteOverlay));
        }
    }

    @WrapOperation(method = "submit", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;submit(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V"))
    private <S extends EntityRenderState> void bbs$submitMorph(EntityRenderer<?, S> renderer, S state, PoseStack matrices, SubmitNodeCollector collector, CameraRenderState camera, Operation<Void> original)
    {
        BBSScene form = state.getData(MorphRenderer.FORM);

        if (form == null)
        {
            original.call(renderer, state, matrices, collector, camera);
        }
        else
        {
            BBSWorldRendering.submit(form, matrices);
        }
    }
}
