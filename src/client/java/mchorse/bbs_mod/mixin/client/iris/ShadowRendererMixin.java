package mchorse.bbs_mod.mixin.client.iris;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import mchorse.bbs_mod.utils.iris.IrisShadowRendering;
import mchorse.bbs_mod.utils.iris.IrisUtils;
import net.irisshaders.iris.mixin.LevelRendererAccessor;
import net.irisshaders.iris.shadows.ShadowRenderer;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Vector4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Supplier;

@Mixin(ShadowRenderer.class)
public class ShadowRendererMixin
{
    @WrapMethod(method = "renderShadows")
    private void bbs$shadows(LevelRendererAccessor renderer, Camera camera, CameraRenderState state, Operation<Void> original)
    {
        IrisShadowRendering.clear();

        try
        {
            original.call(renderer, camera, state);
        }
        finally
        {
            IrisShadowRendering.clear();
        }
    }

    @WrapOperation(method = "renderShadows", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;createRenderPass(Ljava/util/function/Supplier;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Ljava/util/Optional;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Ljava/util/OptionalDouble;)Lcom/mojang/renderpearl/api/commands/RenderPass;", ordinal = 1))
    private RenderPass bbs$pass(CommandEncoder encoder, Supplier<String> label, GpuTextureView color, Optional<Vector4fc> clearColor, GpuTextureView depth, OptionalDouble clearDepth, Operation<RenderPass> original)
    {
        return IrisUtils.wrapWorldPass(original.call(encoder, label, color, clearColor, depth, clearDepth), () -> original.call(encoder, label, color, Optional.empty(), depth, OptionalDouble.empty()));
    }

    @WrapOperation(method = "renderShadows", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher;renderAllFeatures(Lcom/mojang/renderpearl/api/commands/RenderPass;Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;)V"))
    private void bbs$forms(RenderPass pass, FeatureRenderDispatcher.PreparedFrame frame, Operation<Void> original)
    {
        original.call(pass, frame);
        IrisShadowRendering.render(pass);
    }
}
