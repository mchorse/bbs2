package mchorse.bbs_mod.forms.renderers;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.BodyPart;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.FramebufferForm;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCacheEntry;
import mchorse.bbs_mod.graphics.BBSRenderCommand;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import mchorse.bbs_mod.graphics.RenderState;
import mchorse.bbs_mod.graphics.shader.BBSShader;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;
import java.util.Map;

public class FramebufferFormRenderer extends FormRenderer<FramebufferForm>
{
    private static void fill(VertexConsumer consumer, VertexFormat format, Matrix4f matrix, Matrix3f normal, float x, float y, float u, float v, int color, int overlay, int light, float nz)
    {
        consumer.addVertex(matrix, x, y, 0F).setColor(color).setUv(u, v).setLight(light);

        if (format == DefaultVertexFormat.ENTITY)
        {
            consumer.setOverlay(overlay).setNormal(normal.m20() * nz, normal.m21() * nz, normal.m22() * nz);
        }
    }

    public FramebufferFormRenderer(FramebufferForm form)
    {
        super(form);
    }

    @Override
    protected void renderInUI(UIContext context, int x1, int y1, int x2, int y2)
    {
        context.batcher.icon(Icons.CAMERA, (x1 + x2) / 2F, (y1 + y2) / 2F, 0.5F, 0.5F);
    }

    @Override
    public void renderBodyParts(FormRenderingContext context)
    {
        int width = MathUtils.clamp(this.form.width.get(), 2, 4096);
        int height = MathUtils.clamp(this.form.height.get(), 2, 4096);
        Matrix4f projection = new Matrix4f().setOrtho(-1F, 1F, -1F, 1F, 500F, -500F, RenderSystem.getDevice().getDeviceInfo().isZZeroToOne());
        List<BBSRenderCommand> children;
        int light = context.light;

        context.stack.pushPose();

        try (BBSRenderContext render = new BBSRenderContext(projection, new Matrix4f(), GpuFormat.RGBA8_UNORM, true))
        {
            context.stack.setIdentity();
            context.light = LightCoordsUtil.FULL_BRIGHT;
            render.setLights(new Vector3f(0F, 0F, 1F), new Vector3f(0F, 0F, 1F));

            if (context.isPicking())
            {
                render.setBlend(null);
            }

            super.renderBodyParts(context);
            children = render.snapshot();
        }
        finally
        {
            context.light = light;
            context.stack.popPose();
        }

        this.renderQuad(context, width, height, children);
    }

    private void renderQuad(FormRenderingContext context, int width, int height, List<BBSRenderCommand> children)
    {
        boolean picking = context.isPicking();
        VertexFormat format = picking ? DefaultVertexFormat.POSITION_TEX_LIGHTMAP_COLOR : DefaultVertexFormat.ENTITY;
        BBSShader shader = picking ? BBSShaders.getUnlit() : BBSShaders.getFramebuffer();
        Matrix4f matrix = context.stack.last().pose();
        Matrix3f normal = context.stack.last().normal();
        float scale = this.form.scale.get();
        float x = scale * (height > width ? width / (float) height : 1F);
        float y = scale * (width > height ? height / (float) width : 1F);
        int color = picking ? Colors.WHITE : context.color;

        try (ByteBufferBuilder memory = new ByteBufferBuilder(1536); RenderState ignored = new RenderState())
        {
            BufferBuilder builder = new BufferBuilder(memory, PrimitiveTopology.TRIANGLES, format);

            for (int side = 0; side < 2; side++)
            {
                float nz = side == 0 ? 1F : -1F;
                float firstX = side == 0 ? -x : x;
                float secondX = -firstX;
                float u = side == 0 ? 0F : 1F;

                fill(builder, format, matrix, normal, firstX, -y, u, 0F, color, context.overlay, context.light, nz);
                fill(builder, format, matrix, normal, secondX, y, 1F - u, 1F, color, context.overlay, context.light, nz);
                fill(builder, format, matrix, normal, firstX, y, u, 1F, color, context.overlay, context.light, nz);
                fill(builder, format, matrix, normal, firstX, -y, u, 0F, color, context.overlay, context.light, nz);
                fill(builder, format, matrix, normal, secondX, -y, 1F - u, 0F, color, context.overlay, context.light, nz);
                fill(builder, format, matrix, normal, secondX, y, 1F - u, 1F, color, context.overlay, context.light, nz);
            }

            BBSRenderContext render = BBSRenderContext.current();

            render.setBlend(picking ? null : BlendFunction.TRANSLUCENT);

            try (MeshData mesh = builder.buildOrThrow())
            {
                render.captureFramebuffer(BBSModClient.getFramebuffers().getFormFramebuffers(), width, height, children, mesh, shader);
            }
        }
    }

    @Override
    public void collectMatrices(IEntity entity, PoseStack stack, MatrixCache matrices, String prefix, float transition)
    {
        stack.pushPose();
        this.applyTransforms(stack, true, transition);
        Matrix4f origin = new Matrix4f(stack.last().pose());
        stack.popPose();

        stack.pushPose();
        this.applyTransforms(stack, false, transition);
        matrices.put(prefix, new Matrix4f(stack.last().pose()), origin);

        float width = MathUtils.clamp(this.form.width.get(), 2, 4096);
        float height = MathUtils.clamp(this.form.height.get(), 2, 4096);
        float scale = this.form.scale.get();

        Matrix4f parent = new Matrix4f(stack.last().pose());
        PoseStack childStack = new PoseStack();
        MatrixCache children = new MatrixCache();
        float scaleX = scale * (height > width ? width / height : 1F);
        float scaleY = scale * (width > height ? height / width : 1F);

        int i = 0;

        for (BodyPart part : this.form.parts.getAllTyped())
        {
            Form form = part.getForm();

            if (form != null)
            {
                childStack.pushPose();
                MatrixStackUtils.applyTransform(childStack, part.transform.get());
                FormUtilsClient.getRenderer(form).collectMatrices(part.useTarget.get() ? entity : part.getEntity(), childStack, children, StringUtils.combinePaths(prefix, String.valueOf(i)), transition);
                childStack.popPose();
            }

            i++;
        }

        stack.popPose();

        for (Map.Entry<String, MatrixCacheEntry> entry : children.entrySet())
        {
            MatrixCacheEntry child = entry.getValue();

            matrices.put(entry.getKey(), this.projectOrigin(parent, child.matrix(), scaleX, scaleY), this.projectOrigin(parent, child.origin(), scaleX, scaleY));
        }
    }

    private Matrix4f projectOrigin(Matrix4f parent, Matrix4f child, float scaleX, float scaleY)
    {
        if (child == null)
        {
            return null;
        }

        /* Flatten positions only: gizmo orientation and rotation sampling need a full basis. */
        Matrix4f projected = new Matrix4f(child).setTranslation(child.m30() * scaleX, child.m31() * scaleY, 0F);

        return new Matrix4f(parent).mul(projected);
    }
}
