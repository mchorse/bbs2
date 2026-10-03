package mchorse.bbs_mod.forms.renderers;

import com.mojang.blaze3d.vertex.PoseStack;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.forms.forms.StructureForm;
import mchorse.bbs_mod.forms.structure.StructureRenderer;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.joml.Vectors;
import net.minecraft.client.Minecraft;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Matrix4f;

public class StructureFormRenderer extends FormRenderer<StructureForm>
{
    public static final float GUI_FIT = 0.65F;

    public static int largestDimension(StructureRenderer renderer)
    {
        return Math.max(1, Math.max(renderer.size.getX(), Math.max(renderer.size.getY(), renderer.size.getZ())));
    }

    public StructureFormRenderer(StructureForm form)
    {
        super(form);
    }

    @Override
    protected void renderInUI(UIContext context, int x1, int y1, int x2, int y2)
    {
        StructureRenderer renderer = BBSModClient.getStructures().get(this.form.structure.get());

        if (renderer == null || renderer.size == null)
        {
            return;
        }

        context.batcher.flush();

        PoseStack matrices = context.batcher.getPoseStack();
        Matrix4f uiMatrix = ModelFormRenderer.getUIMatrix(context, x1, y1, x2, y2);
        float fit = this.form.uiScale.get() / (GUI_FIT * largestDimension(renderer));
        int light = LightCoordsUtil.FULL_BRIGHT;
        float tickDelta = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);

        matrices.pushPose();

        try
        {
            MatrixStackUtils.multiply(matrices, uiMatrix);
            matrices.scale(fit, fit, fit);
            this.applyCenter(matrices);
            matrices.last().normal().getScale(Vectors.EMPTY_3F);
            matrices.last().normal().scale(1F / Vectors.EMPTY_3F.x, -1F / Vectors.EMPTY_3F.y, 1F / Vectors.EMPTY_3F.z);
            renderer.render(matrices, this.form, light);
            renderer.renderTEs(matrices, tickDelta, light);
        }
        finally
        {
            matrices.popPose();
        }
    }

    @Override
    protected void render3D(FormRenderingContext context)
    {
        StructureRenderer renderer = BBSModClient.getStructures().get(this.form.structure.get());

        if (renderer == null)
        {
            return;
        }

        context.stack.pushPose();

        if (context.world != null)
        {
            context.world.pushPose();
        }

        try
        {
            this.applyCenter(context.stack);

            if (context.world != null)
            {
                this.applyCenter(context.world);
            }

            renderer.render(context.stack, this.form, context.light, context.isPicking() ? context.getPickingIndex() : -1);

            if (!context.isPicking())
            {
                renderer.renderTEs(context.stack, context.getTransition(), context.light);
            }
        }
        finally
        {
            context.stack.popPose();

            if (context.world != null)
            {
                context.world.popPose();
            }
        }
    }

    private void applyCenter(PoseStack matrices)
    {
        matrices.translate(-this.form.centerX.get(), -this.form.centerY.get(), -this.form.centerZ.get());
    }

}
