package mchorse.bbs_mod.mixin.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GameRenderer.class)
public interface GameRendererAccessor
{
    @Accessor("hud3DTarget")
    RenderTarget bbs$getHudTarget();

    @Accessor("useUiLightmap")
    void bbs$setUiLightmap(boolean enabled);
}
