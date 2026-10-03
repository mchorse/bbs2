package mchorse.bbs_mod.forms.renderers;

import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.BodyPart;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.keys.KeyCodes;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.interps.Lerps;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.LightCoordsUtil;
import mchorse.bbs_mod.graphics.shader.BBSShader;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import mchorse.bbs_mod.graphics.gui.BBSGuiRenderState;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import net.minecraft.world.InteractionHand;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import mchorse.bbs_mod.graphics.shader.BBSUniform;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

public abstract class FormRenderer <T extends Form>
{
    protected T form;

    public FormRenderer(T form)
    {
        this.form = form;
    }

    public T getForm()
    {
        return this.form;
    }

    public List<String> getBones()
    {
        return Collections.emptyList();
    }

    public String getBoneDisplayName(String bone)
    {
        return bone;
    }

    public final void renderUI(UIContext context, int x1, int y1, int x2, int y2)
    {
        boolean previous = BaseValueBasic.isFreezingDuringUI();

        BaseValueBasic.setFreezeDuringUI(true);

        try
        {
            this.renderUIPreview(context, x1, y1, x2, y2);

            FontRenderer font = context.batcher.getFont();
            String name = this.form.name.get();

            if (!name.isEmpty())
            {
                name = font.limitToWidth(name, x2 - x1 - 3);

                int w = font.getWidth(name);

                context.batcher.textCard(name, (x2 + x1 - w) / 2, y1 + 6, Colors.WHITE, Colors.ACTIVE | Colors.A50);
            }

            int keybind = this.form.hotkey.get();

            if (keybind > 0)
            {
                name = KeyCodes.getName(keybind);
                name = font.limitToWidth(name, x2 - x1 - 3);

                int w = font.getWidth(name);

                context.batcher.textCard(name, (x2 + x1 - w) / 2, y2 - 6 - font.getHeight(), Colors.WHITE, Colors.A50);
            }
        }
        finally
        {
            BaseValueBasic.setFreezeDuringUI(previous);
        }
    }

    protected abstract void renderInUI(UIContext context, int x1, int y1, int x2, int y2);

    private void renderUIPreview(UIContext context, int x1, int y1, int x2, int y2)
    {
        if (x2 <= x1 || y2 <= y1)
        {
            return;
        }

        context.batcher.flush();

        int x = context.globalX(x1);
        int y = context.globalY(y1);
        int width = x2 - x1;
        int height = y2 - y1;
        Matrix4f projection = new Matrix4f().setOrtho(x, x + width, y + height, y, 1000F, -1000F, RenderSystem.getDevice().getDeviceInfo().isZZeroToOne());

        try (BBSRenderContext render = new BBSRenderContext(projection, new Matrix4f(), GpuFormat.RGBA8_UNORM, true))
        {
            this.renderInUI(context, x1, y1, x2, y2);
            context.batcher.flush();

            if (!render.snapshot().isEmpty())
            {
                context.batcher.getContext().guiRenderState.addPicturesInPictureState(new BBSGuiRenderState(render.snapshot(), x, y, x + width, y + height, context.batcher.getContext().scissorStack.peek()));
            }
        }
    }

    public boolean renderArm(PoseStack matrices, int light, AbstractClientPlayer player, InteractionHand hand)
    {
        return false;
    }

    public final void render(FormRenderingContext context)
    {
        if (!context.ui && context.entity != null && !context.entity.isVisible(context.transition))
        {
            return;
        }

        if (!this.form.shaderShadow.get() && BBSRendering.isIrisShadowPass())
        {
            return;
        }

        this.form.applyStates(context.transition);

        try
        {
            boolean picking = context.isPicking();

            if (!this.form.visible.get() || (picking && !this.form.pickable.get()))
            {
                return;
            }

            int light = context.light;

            context.stack.pushPose();

            if (context.world != null)
            {
                context.world.pushPose();
            }

            try
            {
                this.applyTransforms(context.stack, false, context.getTransition());

                if (context.world != null)
                {
                    this.applyTransforms(context.world, false, context.getTransition());
                }

                float lighting = 1F - MathUtils.clamp(this.form.lighting.get(), 0F, 1F);
                int block = (int) Lerps.lerp(light & 65535, LightCoordsUtil.pack(15, 0), lighting);

                context.light = block | light & 0xFFFF0000;
                this.render3D(context);

                if (picking)
                {
                    this.updateStencilMap(context);
                }

                this.renderBodyParts(context);
            }
            finally
            {
                context.stack.popPose();

                if (context.world != null)
                {
                    context.world.popPose();
                }

                context.light = light;
            }
        }
        finally
        {
            this.form.unapplyStates();
        }
    }

    protected void applyTransforms(PoseStack stack, boolean origin, float transition)
    {
        Transform transform = this.createTransform();

        if (origin)
        {
            stack.translate(transform.translate.x, transform.translate.y, transform.translate.z);
        }
        else
        {
            MatrixStackUtils.applyTransform(stack, transform);
        }
    }

    protected void applyTransforms(Matrix4f matrix, float transition)
    {
        matrix.mul(this.createTransform().createMatrix());
    }

    protected Transform createTransform()
    {
        Transform transform = new Transform();

        transform.copy(this.form.transform.get());

        return transform;
    }

    public Vector3f getShadowDisplacement(IEntity entity, float transition)
    {
        PoseStack stack = new PoseStack();

        stack.pushPose();
        this.applyTransforms(stack, false, transition);

        Vector3f displacement = stack.last().pose().getTranslation(new Vector3f());

        stack.popPose();

        return displacement;
    }

    protected Supplier<BBSShader> getShader(FormRenderingContext context, Supplier<BBSShader> normal, Supplier<BBSShader> picking)
    {
        if (context.isPicking())
        {
            this.setupTarget(context, picking.get());

            return picking;
        }

        return normal;
    }

    protected void setupTarget(FormRenderingContext context, BBSShader program)
    {
        BBSUniform target = program.getUniform("Target");

        if (target != null)
        {
            int pickingIndex = context.getPickingIndex();

            target.set(pickingIndex);
        }
    }

    protected void updateStencilMap(FormRenderingContext context)
    {
        context.stencilMap.addPicking(this.form);
    }

    protected void render3D(FormRenderingContext context)
    {}

    public void renderBodyParts(FormRenderingContext context)
    {
        for (BodyPart part : this.form.parts.getAllTyped())
        {
            this.renderBodyPart(part, context);
        }
    }

    protected void renderBodyPart(BodyPart part, FormRenderingContext context)
    {
        Form form = part.getForm();

        if (form == null)
        {
            return;
        }

        IEntity oldEntity = context.entity;

        context.entity = part.useTarget.get() ? oldEntity : part.getEntity();
        context.stack.pushPose();

        if (context.world != null)
        {
            context.world.pushPose();
        }

        try
        {
            MatrixStackUtils.applyTransform(context.stack, part.transform.get());

            if (context.world != null)
            {
                MatrixStackUtils.applyTransform(context.world, part.transform.get());
            }

            FormUtilsClient.render(form, context);
        }
        finally
        {
            context.entity = oldEntity;
            context.stack.popPose();

            if (context.world != null)
            {
                context.world.popPose();
            }
        }
    }

    public MatrixCache collectMatrices(IEntity entity, float transition)
    {
        MatrixCache map = new MatrixCache();
        PoseStack stack = new PoseStack();

        this.collectMatrices(entity, stack, map, "", transition);

        return map;
    }

    public void collectMatrices(IEntity entity, PoseStack stack, MatrixCache matrices, String prefix, float transition)
    {
        Matrix4f mm = new Matrix4f();
        Matrix4f oo = new Matrix4f();

        stack.pushPose();
        this.applyTransforms(stack, true, transition);
        oo.set(stack.last().pose());
        stack.popPose();

        stack.pushPose();
        this.applyTransforms(stack, false, transition);
        mm.set(stack.last().pose());

        matrices.put(prefix, mm, oo);

        int i = 0;

        for (BodyPart part : this.form.parts.getAllTyped())
        {
            Form form = part.getForm();

            if (form != null)
            {
                stack.pushPose();
                MatrixStackUtils.applyTransform(stack, part.transform.get());

                FormUtilsClient.getRenderer(form).collectMatrices(entity, stack, matrices, StringUtils.combinePaths(prefix, String.valueOf(i)), transition);

                stack.popPose();
            }

            i += 1;
        }

        stack.popPose();
    }
}
