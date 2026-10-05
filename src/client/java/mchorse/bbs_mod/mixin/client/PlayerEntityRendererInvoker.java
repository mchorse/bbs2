package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.RenderPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(RenderPlayer.class)
public interface PlayerEntityRendererInvoker
{
    @Invoker("setModelVisibilities")
    public void bbs$setModelPose(AbstractClientPlayer player);
}
