package mchorse.bbs_mod.mixin.client;

import com.google.common.collect.ImmutableMap;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import mchorse.bbs_mod.client.CoreShaderOpacity;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ShaderManager.class)
public class ShaderManagerMixin
{
    @ModifyExpressionValue(method = "loadShader", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/packs/resources/Resource;readAllAsString()Ljava/lang/String;"))
    private static String bbs$shaderOpacity(String source, Identifier location, Resource resource, ShaderType type, ImmutableMap.Builder<?, ?> output)
    {
        return CoreShaderOpacity.fixOpacity(location, source);
    }
}
