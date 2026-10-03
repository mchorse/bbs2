package mchorse.bbs_mod.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.graphics.BBSRenderCommand;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.Projection;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(PictureInPictureRenderer.class)
public abstract class BBSPictureInPictureMixin
{
    @Shadow @Final private Projection projection;
    @Shadow private GpuTextureView textureView;
    @Shadow private GpuTextureView depthTextureView;

    @WrapOperation(method = "prepare", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/pip/PictureInPictureRenderer;renderToTexture(Lnet/minecraft/client/renderer/state/gui/pip/PictureInPictureRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;)V"))
    private void bbs$capture(PictureInPictureRenderer<?> renderer, PictureInPictureRenderState state, PoseStack pose, SubmitNodeCollector collector, Operation<Void> original)
    {
        List<BBSRenderCommand> commands;

        try (BBSRenderContext context = new BBSRenderContext(this.projection.getMatrix(new Matrix4f()), RenderSystem.getModelViewStack(), this.textureView.texture().getFormat(), true))
        {
            original.call(renderer, state, pose, collector);
            commands = context.snapshot();
        }

        BBSRendering.renderOffscreen(() -> BBSRenderContext.render(commands, RenderSystem.getDevice().createCommandEncoder(), this.textureView, this.depthTextureView));
    }
}
