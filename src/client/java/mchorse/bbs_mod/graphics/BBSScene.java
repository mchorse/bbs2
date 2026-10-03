package mchorse.bbs_mod.graphics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.GpuFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.fog.FogData;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class BBSScene
{
    public static final BBSScene EMPTY = new BBSScene(List.of(), new Matrix4f(), new Matrix4f());

    private final List<BBSRenderCommand> commands;
    private final Matrix4f inverseProjection;
    private final Matrix4f inverseView;

    public static BBSScene capture(Consumer<PoseStack> extract)
    {
        CameraRenderState camera = Minecraft.getInstance().gameRenderer.gameRenderState().levelRenderState.cameraRenderState;

        return capture(camera.pos.x, camera.pos.y, camera.pos.z, extract);
    }

    public static BBSScene capture(double x, double y, double z, Consumer<PoseStack> extract)
    {
        Minecraft minecraft = Minecraft.getInstance();
        CameraRenderState camera = minecraft.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
        Matrix4f projection = new Matrix4f(camera.projectionMatrix);
        Matrix4f view = new Matrix4f(camera.viewRotationMatrix);
        GpuFormat format = minecraft.gameRenderer.mainRenderTarget().getColorTexture().getFormat();
        PoseStack stack = new PoseStack();

        stack.mulPose(view);
        stack.translate(x - camera.pos.x, y - camera.pos.y, z - camera.pos.z);

        Matrix4f origin = new Matrix4f(stack.last().pose());

        try (BBSRenderContext context = new BBSRenderContext(projection, new Matrix4f(), format, true))
        {
            FogData fog = camera.fogData;

            context.setInverseViewRotation(new Matrix3f(view).invert());
            context.setLights(new Vector3f(0.2F, 1F, -0.7F).normalize().mulDirection(view), new Vector3f(-0.2F, 1F, 0.7F).normalize().mulDirection(view));
            context.setFog(Math.min(fog.environmentalStart, fog.renderDistanceStart), Math.min(fog.environmentalEnd, fog.renderDistanceEnd), fog.color, 0);
            extract.accept(stack);

            return new BBSScene(context.snapshot(), projection, origin);
        }
    }

    public BBSScene(List<BBSRenderCommand> commands, Matrix4fc projection, Matrix4fc view)
    {
        this.commands = List.copyOf(commands);
        this.inverseProjection = new Matrix4f(projection).invert();
        this.inverseView = new Matrix4f(view).invert();
    }

    public List<BBSRenderCommand> place(Matrix4fc projection, Matrix4fc modelView)
    {
        Matrix4f projectionTransform = new Matrix4f(projection).mul(this.inverseProjection);
        Matrix4f modelViewTransform = new Matrix4f(modelView).mul(this.inverseView);
        List<BBSRenderCommand> commands = new ArrayList<>(this.commands.size());

        for (BBSRenderCommand command : this.commands)
        {
            commands.add(command.transform(projectionTransform, modelViewTransform));
        }

        return List.copyOf(commands);
    }

    public boolean isEmpty()
    {
        return this.commands.isEmpty();
    }
}
