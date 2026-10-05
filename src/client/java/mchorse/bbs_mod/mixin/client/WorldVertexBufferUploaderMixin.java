package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.graphics.LegacyRenderUtils;
import mchorse.bbs_mod.graphics.shaders.ShaderProgram;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.WorldVertexBufferUploader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldVertexBufferUploader.class)
public class WorldVertexBufferUploaderMixin
{
    @Unique
    private ShaderProgram bbs$picker;

    @Inject(method = "draw", at = @At("HEAD"))
    private void bbs$prepareBuffer(BufferBuilder buffer, CallbackInfo info)
    {
        this.bbs$picker = LegacyRenderUtils.prepareBuffer(buffer);
    }

    @Inject(method = "draw", at = @At("RETURN"))
    private void bbs$restoreProgram(CallbackInfo info)
    {
        if (this.bbs$picker != null)
        {
            this.bbs$picker.unbind();
            this.bbs$picker = null;
        }
    }
}
