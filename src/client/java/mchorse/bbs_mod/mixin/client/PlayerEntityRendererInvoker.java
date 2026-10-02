package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(PlayerRenderer.class)
public interface PlayerEntityRendererInvoker
{
    @Invoker("setModelProperties")
    public void bbs$setModelPose(AbstractClientPlayer player);
}
