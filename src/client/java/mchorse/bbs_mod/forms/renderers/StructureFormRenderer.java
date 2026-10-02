package mchorse.bbs_mod.forms.renderers;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.forms.CustomVertexConsumerProvider;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.StructureForm;
import mchorse.bbs_mod.forms.structure.StructureRenderer;
import mchorse.bbs_mod.graphics.RenderStates;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.joml.Vectors;
import net.minecraft.client.Minecraft;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4f;

public class StructureFormRenderer extends FormRenderer<StructureForm>
{
    public static final float GUI_FIT = 0.65F;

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

        context.batcher.getContext().flush();

        CustomVertexConsumerProvider consumers = FormUtilsClient.getProvider();
        PoseStack matrices = context.batcher.getContext().pose();
        Matrix4f uiMatrix = ModelFormRenderer.getUIMatrix(context, x1, y1, x2, y2);
        float fit = this.form.uiScale.get() / (GUI_FIT * largestDimension(renderer));
        int light = LightCoordsUtil.FULL_BRIGHT;
        int overlay = OverlayTexture.NO_OVERLAY;
        float tickDelta = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);

        matrices.pushPose();
        MatrixStackUtils.multiply(matrices, uiMatrix);
        matrices.scale(fit, fit, fit);
        this.applyCenter(matrices);

        matrices.last().normal().getScale(Vectors.EMPTY_3F);
        matrices.last().normal().scale(1F / Vectors.EMPTY_3F.x, -1F / Vectors.EMPTY_3F.y, 1F / Vectors.EMPTY_3F.z);

        RenderStates.depthLequal();
        renderer.render(matrices, this.form, light);

        consumers.setUI(true);
        renderer.renderTEs(matrices, consumers, this.form, tickDelta, light, overlay);
        consumers.endBatch();
        consumers.setUI(false);
        RenderStates.depthAlways();

        matrices.popPose();
    }

    @Override
    protected void render3D(FormRenderingContext context)
    {
        StructureRenderer renderer = BBSModClient.getStructures().get(this.form.structure.get());

        if (renderer == null)
        {
            return;
        }

        CustomVertexConsumerProvider consumers = FormUtilsClient.getProvider();
        float tickDelta = context.getTransition();
        boolean picking = context.isPicking();

        context.stack.pushPose();

        if (context.world != null)
        {
            context.world.pushPose();
        }

        this.applyCenter(context.stack);

        if (context.world != null)
        {
            this.applyCenter(context.world);
        }

        if (picking)
        {
            renderer.render(context.stack, this.form, context.light, () ->
            {
                this.setupTarget(context, BBSShaders.getPickerBlockProgram());
                RenderSystem.setShader(BBSShaders::getPickerBlockProgram);
            });
        }
        else
        {
            renderer.render(context.stack, this.form, context.light);
            renderer.renderTEs(context.stack, consumers, this.form, tickDelta, context.light, context.overlay);
            consumers.endBatch();
        }

        context.stack.popPose();

        if (context.world != null)
        {
            context.world.popPose();
        }

        RenderSystem.enableDepthTest();
    }

    private void applyCenter(PoseStack matrices)
    {
        matrices.translate(
            -this.form.centerX.get(),
            -this.form.centerY.get(),
            -this.form.centerZ.get()
        );
    }

    public static int largestDimension(StructureRenderer renderer)
    {
        return Math.max(1, Math.max(renderer.size.getX(), Math.max(renderer.size.getY(), renderer.size.getZ())));
    }
}
