package mchorse.bbs_mod.ui.model_editor;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.obj.shapes.ShapeKeys;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.UIModelRenderer;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.pose.Pose;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;

import java.util.function.Supplier;

/**
 * The model editor's viewport: renders the working-copy model instance with
 * an orbit camera. The model is drawn in its bind pose; cubic models go
 * through the immediate (non-VAO) path since the working copy never builds
 * render buffers, which keeps edited geometry up to date for free.
 */
public class UIModelEditorRenderer extends UIModelRenderer
{
    private ModelInstance model;
    private Supplier<Pose> poseSupplier;

    public void setModel(ModelInstance model)
    {
        this.model = model;
    }

    public ModelInstance getModel()
    {
        return this.model;
    }

    /**
     * Supply a pose to preview on top of the bind pose (e.g. the sneaking
     * pose while it's being edited); return null for the plain bind pose.
     */
    public void setPoseSupplier(Supplier<Pose> poseSupplier)
    {
        this.poseSupplier = poseSupplier;
    }

    @Override
    protected void renderUserModel(UIContext context)
    {
        ModelInstance model = this.model;

        if (model == null || model.getModel() == null)
        {
            return;
        }

        MatrixStack stack = context.batcher.getContext().getMatrices();
        Pose pose = this.poseSupplier == null ? null : this.poseSupplier.get();

        model.getModel().resetPose();

        if (pose != null)
        {
            model.getModel().applyPose(pose);
        }

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        if (!model.culling)
        {
            RenderSystem.disableCull();
        }

        GameRenderer gameRenderer = MinecraftClient.getInstance().gameRenderer;

        gameRenderer.getLightmapTextureManager().enable();
        gameRenderer.getOverlayTexture().setupOverlayColor();

        BBSModClient.getTextures().bindTexture(model.texture);

        Supplier<ShaderProgram> shader = model.isVAORendered()
            ? BBSShaders::getModel
            : GameRenderer::getRenderTypeEntityTranslucentCullProgram;

        stack.push();
        stack.multiply(RotationAxis.POSITIVE_Y.rotation(MathUtils.PI));

        MatrixStack newStack = new MatrixStack();

        MatrixStackUtils.multiply(newStack, stack.peek().getPositionMatrix());
        newStack.peek().getNormalMatrix().set(stack.peek().getNormalMatrix());

        final Link fallback = model.texture;
        final boolean ignoreMaterials = model.materials.size() <= 1;

        model.render(newStack, shader, Color.white(), LightmapTextureManager.pack(15, 15), OverlayTexture.DEFAULT_UV, null, new ShapeKeys(), (material) ->
        {
            return ignoreMaterials ? fallback : model.getMaterialTexture(material, fallback);
        });

        stack.pop();

        gameRenderer.getLightmapTextureManager().disable();
        gameRenderer.getOverlayTexture().teardownOverlayColor();
        RenderSystem.disableBlend();

        if (!model.culling)
        {
            RenderSystem.enableCull();
        }
    }
}