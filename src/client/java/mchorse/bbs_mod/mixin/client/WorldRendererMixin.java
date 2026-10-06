package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.graphics.RenderStates;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.optifine.OptifineUtils;
import mchorse.bbs_mod.utils.optifine.ShaderRenderStage;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.entity.Entity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.MinecraftForgeClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyArg;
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

    @Inject(method = "renderBlockLayer", at = @At("HEAD"))
    private void bbs$terrainStage(BlockRenderLayer layer, double transition, int pass, Entity entity, CallbackInfoReturnable<Integer> info)
    {
        switch (layer)
        {
            case SOLID: OptifineUtils.setRenderStage(ShaderRenderStage.TERRAIN_SOLID); break;
            case CUTOUT_MIPPED: OptifineUtils.setRenderStage(ShaderRenderStage.TERRAIN_CUTOUT_MIPPED); break;
            case CUTOUT: OptifineUtils.setRenderStage(ShaderRenderStage.TERRAIN_CUTOUT); break;
            case TRANSLUCENT: OptifineUtils.setRenderStage(ShaderRenderStage.TERRAIN_TRANSLUCENT); break;
        }
    }

    @Inject(method = "renderBlockLayer", at = @At("RETURN"))
    private void bbs$endTerrainStage(CallbackInfoReturnable<Integer> info)
    {
        OptifineUtils.setRenderStage(ShaderRenderStage.NONE);
    }

    @ModifyArg(method = "renderSky(FI)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/texture/TextureManager;bindTexture(Lnet/minecraft/util/ResourceLocation;)V"), index = 0)
    private ResourceLocation bbs$celestialStage(ResourceLocation texture)
    {
        if (texture.getPath().equals("textures/environment/sun.png"))
        {
            OptifineUtils.setRenderStage(ShaderRenderStage.SUN);
        }
        else if (texture.getPath().equals("textures/environment/moon_phases.png"))
        {
            OptifineUtils.setRenderStage(ShaderRenderStage.MOON);
        }

        return texture;
    }

    @Inject(method = "renderSky(FI)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/WorldProvider;calcSunriseSunsetColors(FF)[F"))
    private void bbs$sunsetStage(CallbackInfo info)
    {
        OptifineUtils.setRenderStage(ShaderRenderStage.SUNSET);
    }

    @Inject(method = "renderSky(FI)V", at = @At(value = "INVOKE", target = "Lnet/optifine/CustomSky;renderSky(Lnet/minecraft/world/World;Lnet/minecraft/client/renderer/texture/TextureManager;F)V", remap = false), require = 0)
    private void bbs$customSkyStage(CallbackInfo info)
    {
        OptifineUtils.setRenderStage(ShaderRenderStage.CUSTOM_SKY);
    }

    @Inject(method = "renderSky(FI)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/WorldClient;getStarBrightness(F)F"))
    private void bbs$starStage(CallbackInfo info)
    {
        OptifineUtils.setRenderStage(ShaderRenderStage.STARS);
    }

    @Inject(method = "renderSky(FI)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/WorldClient;getHorizon()D"))
    private void bbs$voidStage(CallbackInfo info)
    {
        OptifineUtils.setRenderStage(ShaderRenderStage.VOID);
    }

    @Inject(method = "renderWorldBorder", at = @At("HEAD"))
    private void bbs$borderStage(CallbackInfo info)
    {
        OptifineUtils.setRenderStage(ShaderRenderStage.WORLD_BORDER);
    }

    @Inject(method = "drawSelectionBox", at = @At("HEAD"))
    private void bbs$outlineStage(CallbackInfo info)
    {
        OptifineUtils.setRenderStage(ShaderRenderStage.OUTLINE);
    }

    @Inject(method = "drawBlockDamageTexture", at = @At("HEAD"))
    private void bbs$damageStage(CallbackInfo info)
    {
        OptifineUtils.setRenderStage(ShaderRenderStage.DESTROY);
    }

    @Inject(method = {"renderWorldBorder", "drawSelectionBox", "drawBlockDamageTexture"}, at = @At("RETURN"))
    private void bbs$endStage(CallbackInfo info)
    {
        OptifineUtils.setRenderStage(ShaderRenderStage.NONE);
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
