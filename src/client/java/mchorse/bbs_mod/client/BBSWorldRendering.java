package mchorse.bbs_mod.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import mchorse.bbs_mod.graphics.BBSRenderCommand;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import mchorse.bbs_mod.graphics.BBSResumableRenderPass;
import mchorse.bbs_mod.graphics.BBSScene;
import mchorse.bbs_mod.graphics.BBSTransparency;
import mchorse.bbs_mod.graphics.DepthPicker;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.graphics.Draw;
import mchorse.bbs_mod.utils.colors.Color;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionContext;
import mchorse.bbs_mod.utils.iris.IrisUtils;
import mchorse.bbs_mod.utils.iris.IrisShadowRendering;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.oit.OitRenderPassProvider;
import net.minecraft.client.renderer.oit.OitStage;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public final class BBSWorldRendering
{
    private static final RenderStateDataKey<BBSScene> FILMS = RenderStateDataKey.create(() -> "BBS films");
    private static final List<BBSRenderCommand> COMMANDS = new ArrayList<>();
    private static final Matrix4f PROJECTION = new Matrix4f();
    private static final Matrix4f VIEW = new Matrix4f();

    private static boolean extracting;
    private static BBSScene films = BBSScene.EMPTY;
    private static List<BBSRenderCommand> translucentCommands = List.of();

    public static boolean isExtracting()
    {
        return extracting;
    }

    public static void setExtracting(boolean extracting)
    {
        BBSWorldRendering.extracting = extracting;
    }

    public static void extract(LevelExtractionContext context)
    {
        BBSScene scene = BBSScene.capture((PoseStack stack) ->
        {
            BBSRendering.renderCoolStuff(new BBSWorldRenderContext(stack, context.camera(), context.levelState().worldPartialTicks));
            extractChromaBillboard();
        });

        context.levelState().setData(FILMS, scene);
    }

    private static void extractChromaBillboard()
    {
        float distance = BBSSettings.chromaSkyBillboard.get();

        if (!BBSSettings.chromaSkyEnabled.get() || distance <= 0F)
        {
            return;
        }

        Integer curve = BBSRendering.getChromaSkyColorArgb();
        Color color = Color.rgba(curve == null ? BBSSettings.chromaSkyColor.get() : curve);
        float fov = Minecraft.getInstance().options.fov().get();
        float size = distance * (float) Math.pow(fov / 40F, 2F);
        PoseStack stack = new PoseStack();
        BBSRenderContext context = BBSRenderContext.current();
        BufferBuilder builder = context.begin(PrimitiveTopology.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);

        stack.translate(0F, 0F, -distance);
        Draw.fillQuad(builder, stack, -size, -size, 0, size, -size, 0, size, size, 0, -size, size, 0, color.r, color.g, color.b, 1F);
        context.draw(builder, BBSShaders.getColor());
    }

    public static void projection(Matrix4fc projection)
    {
        PROJECTION.set(projection);
        DepthPicker.INSTANCE.snapshotProjection(PROJECTION);
        BBSRendering.captureProjection(projection);
    }

    public static void begin(CameraRenderState camera)
    {
        COMMANDS.clear();
        VIEW.set(camera.viewRotationMatrix);
        BBSScene scene = Minecraft.getInstance().gameRenderer.gameRenderState().levelRenderState.getData(FILMS);

        films = scene == null ? BBSScene.EMPTY : scene;
    }

    public static void submit(BBSScene scene, PoseStack stack)
    {
        if (scene.isEmpty())
        {
            return;
        }

        if (BBSRenderContext.isActive())
        {
            BBSRenderContext context = BBSRenderContext.current();
            Matrix4f view = new Matrix4f(context.getModelViewStack().last().pose()).mul(stack.last().pose());

            context.addAll(scene.place(context.getProjectionMatrix(), view));
        }
        else if (BBSRendering.isIrisShadowPass())
        {
            IrisShadowRendering.submit(scene, stack);
        }
        else if (BBSFirstPersonRendering.isActive())
        {
            BBSFirstPersonRendering.submit(scene, stack);
        }
        else
        {
            COMMANDS.addAll(scene.place(PROJECTION, new Matrix4f(VIEW).mul(stack.last().pose())));
        }
    }

    public static RenderPass wrap(RenderPass pass, Supplier<RenderPass> reopen)
    {
        return BBSRendering.isIrisPresent() ? IrisUtils.wrapWorldPass(pass, reopen) : new BBSResumableRenderPass(pass, reopen);
    }

    public static void render(RenderPass pass)
    {
        submit(films, new PoseStack());
        films = BBSScene.EMPTY;

        if (COMMANDS.isEmpty())
        {
            return;
        }

        List<BBSRenderCommand> commands = List.copyOf(COMMANDS);

        COMMANDS.clear();

        if (!(pass instanceof BBSResumableRenderPass resumable))
        {
            throw new IllegalStateException("BBS world rendering requires a resumable pass");
        }

        GpuTextureView color = Minecraft.getInstance().gameRenderer.mainRenderTarget().getColorTextureView();
        GpuTextureView depth = Minecraft.getInstance().gameRenderer.mainRenderTarget().getDepthTextureView();

        boolean improved = Minecraft.getInstance().gameRenderer.useImprovedTransparency();

        translucentCommands = improved ? commands : List.of();
        resumable.suspend(() ->
        {
            try (BBSTransparency transparency = improved ? new BBSTransparency(null, null) : null)
            {
                BBSRenderContext.render(commands, RenderSystem.getDevice().createCommandEncoder(), color, depth);
            }
        });
    }

    public static void renderOit(OitStage stage, OitRenderPassProvider.Parameters parameters)
    {
        if (translucentCommands.isEmpty())
        {
            return;
        }

        GpuTextureView color = Minecraft.getInstance().gameRenderer.mainRenderTarget().getColorTextureView();
        GpuTextureView depth = Minecraft.getInstance().gameRenderer.mainRenderTarget().getDepthTextureView();

        try (BBSTransparency transparency = new BBSTransparency(stage, parameters))
        {
            BBSRenderContext.render(translucentCommands, RenderSystem.getDevice().createCommandEncoder(), color, depth);
        }
    }

    public static void end()
    {
        COMMANDS.clear();
        films = BBSScene.EMPTY;
        translucentCommands = List.of();
    }

    private BBSWorldRendering()
    {}
}
