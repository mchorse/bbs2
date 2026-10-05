package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.renderer.entity.Render;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Render.class)
public interface EntityRendererDispatcherInvoker
{
    @Accessor("shadowSize")
    void bbs$setShadowSize(float radius);

    @Invoker("renderShadow")
    void bbs$renderShadow(Entity entity, double x, double y, double z, float opacity, float transition);
}
