package mchorse.bbs_mod.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import mchorse.bbs_mod.client.BBSFirstPersonRendering;
import mchorse.bbs_mod.client.BBSWorldRendering;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.Projection;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import org.joml.Matrix4f;
import org.joml.Vector4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Supplier;

@Mixin(GameRenderer.class)
public class FirstPersonGameRendererMixin
{
    @ModifyArg(method = "render3dHud", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ProjectionMatrixBuffer;getBuffer(Lnet/minecraft/client/renderer/Projection;)Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;"), index = 0)
    private Projection bbs$projection(Projection projection)
    {
        BBSFirstPersonRendering.projection(projection.getMatrix(new Matrix4f()));

        return projection;
    }

    @WrapMethod(method = "renderItemInHand")
    private void bbs$hands(CameraRenderState camera, PlayerRenderState player, GpuTextureView depth, Operation<Void> original)
    {
        BBSFirstPersonRendering.begin();

        try
        {
            original.call(camera, player, depth);
        }
        finally
        {
            BBSFirstPersonRendering.end();
        }
    }

    @WrapOperation(method = "renderItemInHand", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;createRenderPass(Ljava/util/function/Supplier;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Ljava/util/Optional;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Ljava/util/OptionalDouble;)Lcom/mojang/renderpearl/api/commands/RenderPass;"))
    private RenderPass bbs$pass(CommandEncoder encoder, Supplier<String> label, GpuTextureView color, Optional<Vector4fc> clearColor, GpuTextureView depth, OptionalDouble clearDepth, Operation<RenderPass> original)
    {
        return BBSWorldRendering.wrap(original.call(encoder, label, color, clearColor, depth, clearDepth), () -> original.call(encoder, label, color, Optional.empty(), depth, OptionalDouble.empty()));
    }

    @WrapOperation(method = "renderItemInHand", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher;renderAllFeatures(Lcom/mojang/renderpearl/api/commands/RenderPass;Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;)V"))
    private void bbs$forms(RenderPass pass, FeatureRenderDispatcher.PreparedFrame frame, Operation<Void> original, @Local(argsOnly = true) GpuTextureView depth)
    {
        original.call(pass, frame);
        BBSFirstPersonRendering.render(pass, Minecraft.getInstance().gameRenderer.mainRenderTarget().getColorTextureView(), depth);
    }
}
