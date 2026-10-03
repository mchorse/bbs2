package mchorse.bbs_mod.mixin.client.iris;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import mchorse.bbs_mod.client.BBSFirstPersonRendering;
import mchorse.bbs_mod.utils.iris.IrisUtils;
import net.irisshaders.iris.pathways.HandRenderer;
import net.irisshaders.iris.pipeline.WorldRenderingPipeline;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Supplier;

@Mixin(HandRenderer.class)
public class HandRendererMixin
{
    @ModifyArg(method = "setupGlState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ProjectionMatrixBuffer;getBuffer(Lorg/joml/Matrix4f;)Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;"), index = 0)
    private Matrix4f bbs$projection(Matrix4f projection)
    {
        BBSFirstPersonRendering.projection(projection);

        return projection;
    }

    @WrapMethod(method = {"renderSolid", "renderTranslucent"})
    private void bbs$hands(Matrix4fc view, float tickDelta, Camera camera, CameraRenderState state, GameRenderer renderer, WorldRenderingPipeline pipeline, Operation<Void> original)
    {
        BBSFirstPersonRendering.begin();

        try
        {
            original.call(view, tickDelta, camera, state, renderer, pipeline);
        }
        finally
        {
            BBSFirstPersonRendering.end();
        }
    }

    @WrapOperation(method = {"renderSolid", "renderTranslucent"}, at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;createRenderPass(Ljava/util/function/Supplier;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Ljava/util/Optional;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Ljava/util/OptionalDouble;)Lcom/mojang/renderpearl/api/commands/RenderPass;"))
    private RenderPass bbs$pass(CommandEncoder encoder, Supplier<String> label, GpuTextureView color, Optional<Vector4fc> clearColor, GpuTextureView depth, OptionalDouble clearDepth, Operation<RenderPass> original)
    {
        return IrisUtils.wrapWorldPass(original.call(encoder, label, color, clearColor, depth, clearDepth), () -> original.call(encoder, label, color, Optional.empty(), depth, OptionalDouble.empty()));
    }

    @WrapOperation(method = {"renderSolid", "renderTranslucent"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher;renderAllFeatures(Lcom/mojang/renderpearl/api/commands/RenderPass;Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;)V"))
    private void bbs$forms(RenderPass pass, FeatureRenderDispatcher.PreparedFrame frame, Operation<Void> original)
    {
        original.call(pass, frame);
        BBSFirstPersonRendering.render(pass, Minecraft.getInstance().gameRenderer.mainRenderTarget().getColorTextureView(), Minecraft.getInstance().gameRenderer.mainRenderTarget().getDepthTextureView());
    }
}
