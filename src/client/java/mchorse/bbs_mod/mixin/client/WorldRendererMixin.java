package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.graphics.RenderStates;
import mchorse.bbs_mod.utils.colors.Color;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.entity.Entity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraftforge.client.MinecraftForgeClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RenderGlobal.class)
public class WorldRendererMixin
{
    @ModifyConstant(method = "renderSky(FI)V", constant = @Constant(floatValue = -90F))
    private float bbs$rotateSun(float rotation)
    {
        return rotation + BBSRendering.getSunHorizontalRotation();
    }

    @Inject(method = "renderSky(FI)V", at = @At("HEAD"), cancellable = true)
    private void bbs$chromaSky(float transition, int pass, CallbackInfo info)
    {
        if (BBSSettings.chromaSkyEnabled.get())
        {
            Integer curve = BBSRendering.getChromaSkyColorArgb();
            Color color = Color.rgba(curve != null ? curve : BBSSettings.chromaSkyColor.get());

            RenderSystem.clearColor(color.r, color.g, color.b, 1F);
            RenderStates.clearColor();
            RenderSystem.setShaderFogColor(color.r, color.g, color.b, 1F);
            info.cancel();
        }
    }

    @Inject(method = "renderBlockLayer", at = @At("HEAD"), cancellable = true)
    private void bbs$hideTerrain(BlockRenderLayer layer, double transition, int pass, Entity entity, CallbackInfoReturnable<Integer> info)
    {
        if (BBSSettings.chromaSkyEnabled.get() && !BBSSettings.chromaSkyTerrain.get())
        {
            info.setReturnValue(0);
        }
    }

    @Inject(method = "renderEntities", at = @At("RETURN"))
    private void bbs$renderForms(Entity entity, ICamera camera, float transition, CallbackInfo info)
    {
        if (MinecraftForgeClient.getRenderPass() == 0)
        {
            BBSRendering.renderWorldForms(transition);
        }
    }

    @Inject(method = {"createBindEntityOutlineFbs", "makeEntityOutlineShader"}, at = @At("RETURN"))
    private void bbs$resizeOutline(CallbackInfo info)
    {
        BBSRendering.resizeExtraFramebuffers();
    }
}
