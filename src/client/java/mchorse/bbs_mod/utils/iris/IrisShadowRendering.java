package mchorse.bbs_mod.utils.iris;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.commands.RenderPass;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.BBSWorldRenderContext;
import mchorse.bbs_mod.graphics.BBSRenderCommand;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import mchorse.bbs_mod.graphics.BBSResumableRenderPass;
import mchorse.bbs_mod.graphics.BBSScene;
import net.irisshaders.iris.shadows.ShadowRenderer;
import net.minecraft.client.Minecraft;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

public final class IrisShadowRendering
{
    private static final List<BBSRenderCommand> COMMANDS = new ArrayList<>();

    public static void clear()
    {
        COMMANDS.clear();
    }

    public static void submit(BBSScene scene, PoseStack stack)
    {
        COMMANDS.addAll(scene.place(ShadowRenderer.PROJECTION, stack.last().pose()));
    }

    public static void renderFilms(Matrix4f view, Matrix4f projection, double x, double y, double z, float tickDelta)
    {
        Minecraft minecraft = Minecraft.getInstance();
        RenderTarget target = minecraft.gameRenderer.mainRenderTarget();
        PoseStack stack = new PoseStack();

        stack.mulPose(view);

        try (BBSRenderContext context = new BBSRenderContext(projection, new Matrix4f(), target.getColorTexture().getFormat(), true))
        {
            context.setInverseViewRotation(new Matrix3f(view).invert());
            BBSRendering.renderCoolStuff(new BBSWorldRenderContext(stack, minecraft.gameRenderer.mainCamera(), tickDelta));
            COMMANDS.addAll(context.snapshot());
        }

        render();
    }

    public static void render(RenderPass pass)
    {
        if (!COMMANDS.isEmpty())
        {
            ((BBSResumableRenderPass) pass).suspend(IrisShadowRendering::render);
        }
    }

    private static void render()
    {
        List<BBSRenderCommand> commands = List.copyOf(COMMANDS);
        RenderTarget target = Minecraft.getInstance().gameRenderer.mainRenderTarget();

        COMMANDS.clear();
        BBSRenderContext.render(commands, RenderSystem.getDevice().createCommandEncoder(), target.getColorTextureView(), target.getDepthTextureView());
    }

    private IrisShadowRendering()
    {}
}
