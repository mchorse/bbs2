package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.server.packs.resources.ResourceProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(GameRenderer.class)
public interface GameRendererInvoker
{
    @Invoker("reloadShaders")
    public void bbs$loadPrograms(ResourceProvider factory);
}
