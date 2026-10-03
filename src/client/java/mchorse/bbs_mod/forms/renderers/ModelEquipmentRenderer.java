package mchorse.bbs_mod.forms.renderers;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import mchorse.bbs_mod.client.renderer.entity.ActorEntityRenderer;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.model.ArmorSlot;
import mchorse.bbs_mod.cubic.model.ArmorType;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.MCEntity;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.colors.Color;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

import java.util.List;

public class ModelEquipmentRenderer
{
    public static void renderArmor(MatrixCache bones, PoseStack stack, IEntity target, ArmorType type, ArmorSlot armorSlot, int light)
    {
        Matrix4f matrix = bones.get(armorSlot.group).matrix();

        if (matrix == null)
        {
            return;
        }

        stack.pushPose();

        try
        {
            MatrixStackUtils.multiply(stack, matrix);
            MatrixStackUtils.applyTransform(stack, armorSlot.transform);
            stack.rotate(Axis.XP.rotationDegrees(180F));
            ActorEntityRenderer.armorRenderer.renderArmorSlot(stack, target, type.slot, type, light);
        }
        finally
        {
            stack.popPose();
        }
    }

    public static void renderItems(MatrixCache bones, PoseStack stack, IEntity target, ModelInstance model, EquipmentSlot slot, ItemDisplayContext mode, List<ArmorSlot> items, Color color, int overlay, int light)
    {
        ItemStack item = target.getEquipmentStack(slot);

        if (item == null || item.isEmpty() || items.isEmpty())
        {
            return;
        }

        ItemStackRenderState state = new ItemStackRenderState();
        LivingEntity owner = target instanceof MCEntity mc && mc.getMcEntity() instanceof LivingEntity living ? living : null;

        Minecraft.getInstance().getItemModelResolver().updateForTopItem(state, item, mode, target.getWorld(), owner, 0);

        for (ArmorSlot armorSlot : items)
        {
            Matrix4f matrix = bones.get(armorSlot.group).matrix();

            if (matrix == null)
            {
                continue;
            }

            stack.pushPose();

            try
            {
                MatrixStackUtils.multiply(stack, matrix);
                stack.rotate(Axis.XP.rotationDegrees(90F));
                stack.rotate(Axis.YP.rotationDegrees(180F));
                stack.translate(0F, 0.125F, 0F);
                MatrixStackUtils.applyTransform(stack, armorSlot.transform);
                BBSRenderContext.current().captureNative(stack, (pose, collector) -> state.submit(pose, collector, light, overlay, 0), color, -1);
            }
            finally
            {
                stack.popPose();
            }
        }
    }
}
