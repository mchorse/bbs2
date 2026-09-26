package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(PlayerEntityRenderer.class)
public interface PlayerEntityRendererInvoker
{
    @Invoker("setModelPose")
    public void bbs$setModelPose(AbstractClientPlayerEntity player);
}
