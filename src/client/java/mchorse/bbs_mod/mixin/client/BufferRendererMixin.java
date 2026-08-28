package mchorse.bbs_mod.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mchorse.bbs_mod.forms.CustomVertexConsumerProvider;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.BufferRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BufferRenderer.class)
public class BufferRendererMixin
{
    /* Last chance: startDrawing() already replaced the shader. */
    @WrapOperation(method = "drawWithGlobalProgramInternal", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;getShader()Lnet/minecraft/client/gl/ShaderProgram;"))
    private static ShaderProgram wrapGetShader(Operation<ShaderProgram> original)
    {
        CustomVertexConsumerProvider.drawLayer(null);

        return original.call();
    }
}
