package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.shader.Framebuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Minecraft.class)
public interface MinecraftAccessor
{
    @Accessor("framebuffer")
    void bbs$setFramebuffer(Framebuffer framebuffer);
}
