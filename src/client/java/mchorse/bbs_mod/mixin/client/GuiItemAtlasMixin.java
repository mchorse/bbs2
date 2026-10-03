package mchorse.bbs_mod.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.graphics.BBSRenderCommand;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.GuiItemAtlas;
import net.minecraft.client.renderer.Projection;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(GuiItemAtlas.class)
public abstract class GuiItemAtlasMixin
{
    @Shadow @Final private Projection projection;
    @Shadow @Final private GpuTextureView textureView;
    @Shadow @Final private GpuTextureView depthTextureView;
    @Shadow @Final private int textureSize;
    @Shadow @Final private int slotTextureSize;

    @WrapOperation(method = "drawToSlot", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
    private void bbs$capture(ItemStackRenderState item, PoseStack pose, SubmitNodeCollector collector, int light, int overlay, int outline, Operation<Void> original, @Local(argsOnly = true, ordinal = 0) int slotX, @Local(argsOnly = true, ordinal = 1) int slotY)
    {
        List<BBSRenderCommand> commands;

        try (BBSRenderContext context = new BBSRenderContext(this.projection.getMatrix(new Matrix4f()), RenderSystem.getModelViewStack(), this.textureView.texture().getFormat(), true))
        {
            original.call(item, pose, collector, light, overlay, outline);
            commands = context.snapshot();
        }

        ScreenRectangle scissor = new ScreenRectangle(slotX * this.slotTextureSize, this.textureSize - (slotY + 1) * this.slotTextureSize, this.slotTextureSize, this.slotTextureSize);

        BBSRendering.renderOffscreen(() -> BBSRenderContext.render(commands, RenderSystem.getDevice().createCommandEncoder(), this.textureView, this.depthTextureView, scissor));
    }
}
