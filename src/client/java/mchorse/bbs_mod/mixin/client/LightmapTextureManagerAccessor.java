package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.renderer.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(EntityRenderer.class)
public interface LightmapTextureManagerAccessor
{
    @Accessor("lightmapColors")
    public int[] bbs$getLightmapColors();
}
