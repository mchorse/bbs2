package mchorse.bbs_mod.mixin.client;

import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import mchorse.bbs_mod.graphics.BBSNativeDraw;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PreparedRenderType.class)
public class RenderLayerMixin
{
    @Inject(method = "draw", at = @At("HEAD"), cancellable = true)
    private void onDraw(StagedVertexBuffer.ExecuteInfo draw, RenderPass pass, RenderPipeline pipeline, CallbackInfo info)
    {
        if (BBSNativeDraw.draw((PreparedRenderType) (Object) this, draw, pass, pipeline))
        {
            info.cancel();
        }
    }
}
