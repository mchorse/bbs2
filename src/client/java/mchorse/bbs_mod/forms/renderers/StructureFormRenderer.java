package mchorse.bbs_mod.forms.renderers;

import com.mojang.blaze3d.systems.RenderSystem;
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
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.util.math.MatrixStack;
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

        context.batcher.getContext().draw();

        CustomVertexConsumerProvider consumers = FormUtilsClient.getProvider();
        MatrixStack matrices = context.batcher.getContext().getMatrices();
        Matrix4f uiMatrix = ModelFormRenderer.getUIMatrix(context, x1, y1, x2, y2);
        float fit = this.form.uiScale.get() / (GUI_FIT * largestDimension(renderer));
        int light = LightmapTextureManager.MAX_LIGHT_COORDINATE;
        int overlay = OverlayTexture.DEFAULT_UV;
        float tickDelta = MinecraftClient.getInstance().getRenderTickCounter().getTickDelta(false);

        matrices.push();
        MatrixStackUtils.multiply(matrices, uiMatrix);
        matrices.scale(fit, fit, fit);
        this.applyCenter(matrices);

        matrices.peek().getNormalMatrix().getScale(Vectors.EMPTY_3F);
        matrices.peek().getNormalMatrix().scale(1F / Vectors.EMPTY_3F.x, -1F / Vectors.EMPTY_3F.y, 1F / Vectors.EMPTY_3F.z);

        RenderStates.depthLequal();
        renderer.render(matrices, this.form, light);

        consumers.setUI(true);
        renderer.renderTEs(matrices, consumers, this.form, tickDelta, light, overlay);
        consumers.draw();
        consumers.setUI(false);
        RenderStates.depthAlways();

        matrices.pop();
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

        context.stack.push();

        if (context.world != null)
        {
            context.world.push();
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
            consumers.draw();
        }

        context.stack.pop();

        if (context.world != null)
        {
            context.world.pop();
        }

        RenderSystem.enableDepthTest();
    }

    private void applyCenter(MatrixStack matrices)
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
