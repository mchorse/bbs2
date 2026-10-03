package mchorse.bbs_mod.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import mchorse.bbs_mod.client.BBSWorldRendering;
import mchorse.bbs_mod.graphics.DepthPicker;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.oit.OitRenderPassProvider;
import net.minecraft.client.renderer.oit.OitStage;
import org.joml.Vector4f;
import org.joml.Vector4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Supplier;

@Mixin(LevelRenderer.class)
public class BBSWorldRendererMixin
{
    @WrapMethod(method = "render")
    private void bbs$render(GraphicsResourceAllocator resources, boolean outline, CameraRenderState camera, GpuBufferSlice fog, Vector4f fogColor, boolean sky, boolean consistentDepth, Operation<Void> original)
    {
        BBSWorldRendering.begin(camera);

        try
        {
            original.call(resources, outline, camera, fog, fogColor, sky, consistentDepth);
            DepthPicker.INSTANCE.fulfill();
        }
        finally
        {
            BBSWorldRendering.end();
        }
    }

    @WrapOperation(method = "lambda$addMainPass$0", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;createRenderPass(Ljava/util/function/Supplier;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Ljava/util/Optional;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Ljava/util/OptionalDouble;)Lcom/mojang/renderpearl/api/commands/RenderPass;"))
    private RenderPass bbs$worldPass(CommandEncoder encoder, Supplier<String> label, GpuTextureView color, Optional<Vector4fc> clearColor, GpuTextureView depth, OptionalDouble clearDepth, Operation<RenderPass> original)
    {
        RenderPass pass = original.call(encoder, label, color, clearColor, depth, clearDepth);

        return BBSWorldRendering.wrap(pass, () -> original.call(encoder, label, color, Optional.empty(), depth, OptionalDouble.empty()));
    }

    @Inject(method = "executeSolid", at = @At("TAIL"))
    private void bbs$forms(ChunkSectionsToRender sections, FeatureRenderDispatcher.PreparedFrame features, RenderPass pass, CallbackInfo info)
    {
        BBSWorldRendering.render(pass);
    }

    @WrapOperation(method = "executeOit", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/oit/OitRenderPassProvider;createRenderPass(Lnet/minecraft/client/renderer/oit/OitStage;Ljava/util/function/Supplier;Lnet/minecraft/client/renderer/oit/OitRenderPassProvider$Parameters;)Lcom/mojang/renderpearl/api/commands/RenderPass;"))
    private RenderPass bbs$transparency(OitStage stage, Supplier<String> label, OitRenderPassProvider.Parameters parameters, Operation<RenderPass> original)
    {
        BBSWorldRendering.renderOit(stage, parameters);

        return original.call(stage, label, parameters);
    }
}
