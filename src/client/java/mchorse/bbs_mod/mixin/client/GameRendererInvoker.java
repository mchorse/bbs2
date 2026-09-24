package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.render.GameRenderer;
import net.minecraft.resource.ResourceFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(GameRenderer.class)
public interface GameRendererInvoker
{
    @Invoker("loadPrograms")
    public void bbs$loadPrograms(ResourceFactory factory);
}
