package mchorse.bbs_mod.forms.renderers;

import com.mojang.blaze3d.vertex.PoseStack;
import mchorse.bbs_mod.forms.forms.BlockForm;
import mchorse.bbs_mod.forms.renderers.utils.FormColorBlend;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.joml.Vectors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;

public class BlockFormRenderer extends FormRenderer<BlockForm>
{
    private static final BlockDisplayContext DISPLAY_CONTEXT = BlockDisplayContext.create();

    public BlockFormRenderer(BlockForm form)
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
            matrices.translate(-0.5F, 0F, -0.5F);
            matrices.last().normal().getScale(Vectors.EMPTY_3F);
            matrices.last().normal().scale(1F / Vectors.EMPTY_3F.x, -1F / Vectors.EMPTY_3F.y, 1F / Vectors.EMPTY_3F.z);
            this.renderBlock(matrices, color, LightCoordsUtil.pack(15, 0), OverlayTexture.NO_OVERLAY, -1);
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
        context.stack.pushPose();

        try
        {
            context.stack.translate(-0.5F, 0F, -0.5F);
            this.renderBlock(context.stack, color, context.light, context.overlay, context.isPicking() ? context.getPickingIndex() : -1);
        }
        finally
        {
            context.stack.popPose();
        }
    }

    private void renderBlock(PoseStack matrices, Color color, int light, int overlay, int target)
    {
        BlockModelRenderState state = new BlockModelRenderState();

        new BlockModelResolver(Minecraft.getInstance().getModelManager()).update(state, this.form.blockState.get(), DISPLAY_CONTEXT);
        BBSRenderContext.current().includeBounds(matrices, 0F, 0F, 0F, 1F, 1F, 1F);
        BBSRenderContext.current().captureNative(matrices, (pose, collector) -> state.submit(pose, collector, light, overlay, 0), color, target);
    }
}
