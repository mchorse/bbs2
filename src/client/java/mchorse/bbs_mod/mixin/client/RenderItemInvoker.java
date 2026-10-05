package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.renderer.RenderItem;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(RenderItem.class)
public interface RenderItemInvoker
{
    @Invoker("renderItemModel")
    void bbs$renderItemModel(ItemStack stack, IBakedModel model, TransformType type, boolean leftHanded);
}
