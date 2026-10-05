package mchorse.bbs_mod.forms.renderers;

import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.graphics.DepthState;
import mchorse.bbs_mod.graphics.LegacyRenderUtils;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.renderer.entity.ActorEntityRenderer;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.model.ArmorSlot;
import mchorse.bbs_mod.cubic.model.ArmorType;
import mchorse.bbs_mod.cubic.model.bobj.BOBJModel;
import mchorse.bbs_mod.forms.CustomVertexConsumerProvider;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.MCEntity;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.colors.Color;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import mchorse.bbs_mod.graphics.MatrixStack;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Items;
import mchorse.bbs_mod.graphics.RotationAxis;
import org.joml.Matrix4f;

import java.util.List;

public class ModelEquipmentRenderer
{
    public static void renderArmor(MatrixCache bones, MatrixStack stack, IEntity target, ArmorType type, ArmorSlot armorSlot, int light)
    {
        Matrix4f matrix = bones.get(armorSlot.group).matrix();

        if (matrix != null)
        {
            CustomVertexConsumerProvider consumers = FormUtilsClient.getProvider();

            stack.push();

            try (DepthState depth = new DepthState())
            {
                MatrixStackUtils.multiply(stack, matrix);
                MatrixStackUtils.applyTransform(stack, armorSlot.transform);
                stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(180F));
                CustomVertexConsumerProvider.hijackVertexFormat((l) -> RenderSystem.enableBlend());

                ActorEntityRenderer.armorRenderer.renderArmorSlot(stack, consumers, target, type.slot, type, light);
                consumers.draw();
            }
            finally
            {
                CustomVertexConsumerProvider.clearRunnables();
                stack.pop();
            }
        }
    }

    public static void renderItems(MatrixCache bones, MatrixStack stack, IEntity target, ModelInstance model, EntityEquipmentSlot slot, TransformType mode, List<ArmorSlot> items, Color color, int overlay, int light)
    {
        ItemStack itemStack = target.getEquipmentStack(slot);

        if (itemStack == null || itemStack.isEmpty())
        {
            return;
        }

        EntityLivingBase entity = target instanceof MCEntity mc && mc.getMcEntity() instanceof EntityLivingBase living ? living : null;

        for (ArmorSlot armorSlot : items)
        {
            Matrix4f matrix = bones.get(armorSlot.group).matrix();

            if (matrix != null)
            {
                CustomVertexConsumerProvider consumers = FormUtilsClient.getProvider();

                stack.push();

                try (DepthState depth = new DepthState())
                {
                    MatrixStackUtils.multiply(stack, matrix);
                    stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90F));
                    stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180F));
                    stack.translate(0F, 0.125F, 0F);
                    MatrixStackUtils.applyTransform(stack, armorSlot.transform);
                    CustomVertexConsumerProvider.hijackVertexFormat((l) -> RenderSystem.enableBlend());
                    consumers.setSubstitute(BBSRendering.getColorConsumer(color));

                    LegacyRenderUtils.renderItem(itemStack, entity, mode, stack, light);
                    consumers.draw();
                }
                finally
                {
                    consumers.setSubstitute(null);
                    CustomVertexConsumerProvider.clearRunnables();
                    stack.pop();
                }
            }
        }
    }
}
