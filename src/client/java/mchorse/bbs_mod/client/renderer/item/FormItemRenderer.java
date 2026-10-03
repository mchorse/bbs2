package mchorse.bbs_mod.client.renderer.item;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.GpuFormat;
import mchorse.bbs_mod.client.BBSWorldRendering;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.FormRenderType;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.graphics.BBSNativeDraw;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import mchorse.bbs_mod.graphics.BBSScene;
import mchorse.bbs_mod.graphics.BBSBounds;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Matrix4f;

import java.util.function.Consumer;

public abstract class FormItemRenderer implements SpecialModelRenderer<FormItemRenderer.State>
{
    public abstract State extract(ItemStack stack, ItemDisplayContext mode);

    public State preparePreview(State state)
    {
        if (state.mode() != ItemDisplayContext.GUI)
        {
            return state;
        }

        PoseStack pose = new PoseStack();
        Matrix4f view = new Matrix4f().scaling(1F, -1F, -1F);
        Matrix4f flatItemLighting = new Matrix4f().rotationY(MathUtils.toRad(-22.5F)).rotateX(MathUtils.toRad(135F));
        BBSBounds bounds = new BBSBounds();
        Vector3f point = new Vector3f();

        pose.mulPose(view);

        try (BBSRenderContext context = new BBSRenderContext(new Matrix4f(), new Matrix4f(), GpuFormat.RGBA8_UNORM, true))
        {
            context.setLights(new Vector3f(0.2F, 1F, -0.7F).normalize().mulDirection(flatItemLighting), new Vector3f(-0.2F, 1F, 0.7F).normalize().mulDirection(flatItemLighting));
            context.collectBounds((Vector3fc vertex) -> bounds.accept(point.set(vertex).mulPosition(view)));
            this.render(state, pose, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);

            return new State(state.form(), state.entity(), state.transform(), state.mode(), state.transition(), new BBSScene(context.snapshot(), new Matrix4f(), view), bounds.corners());
        }
    }

    @Override
    public State extractArgument(ItemStack stack)
    {
        return this.extract(stack, ItemDisplayContext.NONE);
    }

    @Override
    public void getExtents(Consumer<Vector3fc> output)
    {
        for (int x = 0; x <= 1; x++)
        {
            for (int y = 0; y <= 1; y++)
            {
                for (int z = 0; z <= 1; z++)
                {
                    output.accept(new Vector3f(x, y, z));
                }
            }
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, int light, int overlay, boolean foil, int outline)
    {
        if (state == null)
        {
            return;
        }

        if (state.preview() != null && !BBSNativeDraw.isActive())
        {
            BBSWorldRendering.submit(state.preview(), pose);

            return;
        }

        if (BBSRenderContext.isActive())
        {
            BBSRenderContext.current().captureLocal(pose, (PoseStack local) -> this.render(state, local, light, overlay));
        }
        else
        {
            BBSScene scene = BBSScene.capture((PoseStack local) ->
            {
                local.mulPose(pose.last().pose());
                this.render(state, local, light, overlay);
            });

            BBSWorldRendering.submit(scene, new PoseStack());
        }
    }

    private void render(State state, PoseStack pose, int light, int overlay)
    {
        pose.pushPose();

        try
        {
            pose.translate(0.5F, 0F, 0.5F);
            MatrixStackUtils.applyTransform(pose, state.transform());

            FormRenderingContext context = new FormRenderingContext().set(FormRenderType.fromModelMode(state.mode()), state.entity(), pose, light, overlay, state.transition()).camera(Minecraft.getInstance().gameRenderer.mainCamera());
            int target = BBSNativeDraw.getPickingTarget();

            if (target >= 0)
            {
                StencilMap stencil = new StencilMap();

                stencil.objectIndex = target;
                stencil.increment = false;
                context.stencilMap(stencil);
            }

            FormUtilsClient.render(state.form(), context);
        }
        finally
        {
            pose.popPose();
        }
    }

    public record State(Form form, IEntity entity, Transform transform, ItemDisplayContext mode, float transition, BBSScene preview, Vector3fc[] extents)
    {
        public State(Form form, IEntity entity, Transform transform, ItemDisplayContext mode, float transition)
        {
            this(form, entity, transform, mode, transition, null, new Vector3fc[0]);
        }

        public State
        {
            Transform copy = new Transform();

            copy.copy(transform);
            transform = copy;
            extents = extents.clone();
        }
    }
}
