package mchorse.bbs_mod.forms.renderers;

import com.mojang.blaze3d.vertex.PoseStack;
import mchorse.bbs_mod.forms.forms.ItemForm;
import mchorse.bbs_mod.forms.renderers.utils.FormColorBlend;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.joml.Vectors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.Level;

public class ItemFormRenderer extends FormRenderer<ItemForm>
{
    public ItemFormRenderer(ItemForm form)
    {
        super(form);
    }

    @Override
    public void renderInUI(UIContext context, int x1, int y1, int x2, int y2)
    {
        context.batcher.flush();

        PoseStack matrices = context.batcher.getPoseStack();
        Color color = Color.white();

        FormColorBlend.blend(color, this.form.color.get(), this.form.additiveColor.get());
        matrices.pushPose();

        try
        {
            MatrixStackUtils.multiply(matrices, ModelFormRenderer.getUIMatrix(context, x1, y1, x2, y2));
            matrices.scale(this.form.uiScale.get(), this.form.uiScale.get(), this.form.uiScale.get());
            matrices.last().normal().getScale(Vectors.EMPTY_3F);
            matrices.last().normal().scale(1F / Vectors.EMPTY_3F.x, -1F / Vectors.EMPTY_3F.y, 1F / Vectors.EMPTY_3F.z);
            this.renderItem(matrices, color, LightCoordsUtil.pack(15, 0), OverlayTexture.NO_OVERLAY, Minecraft.getInstance().level, -1);
        }
        finally
        {
            matrices.popPose();
        }
    }

    @Override
    protected void render3D(FormRenderingContext context)
    {
        Color color = new Color().set(context.color);

        FormColorBlend.blend(color, this.form.color.get(), this.form.additiveColor.get());
        this.renderItem(context.stack, color, context.light, context.overlay, context.entity.getWorld(), context.isPicking() ? context.getPickingIndex() : -1);
    }

    private void renderItem(PoseStack matrices, Color color, int light, int overlay, Level level, int target)
    {
        ItemStackRenderState state = new ItemStackRenderState();

        Minecraft.getInstance().getItemModelResolver().updateForTopItem(state, this.form.stack.get(), this.form.modelTransform.get(), level, null, 0);
        BBSRenderContext.current().includeBounds(matrices, state::visitExtents);
        BBSRenderContext.current().captureNative(matrices, (pose, collector) -> state.submit(pose, collector, light, overlay, 0), color, target);
    }
}
