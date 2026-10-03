package mchorse.bbs_mod.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.renderers.FormRenderer;
import mchorse.bbs_mod.graphics.BBSRenderCommand;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import mchorse.bbs_mod.graphics.BBSResumableRenderPass;
import mchorse.bbs_mod.graphics.BBSScene;
import mchorse.bbs_mod.morphing.Morph;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

import java.util.ArrayList;
import java.util.List;

public final class BBSFirstPersonRendering
{
    private static final RenderStateDataKey<BBSScene> RIGHT_ARM = RenderStateDataKey.create(() -> "BBS right arm");
    private static final RenderStateDataKey<BBSScene> LEFT_ARM = RenderStateDataKey.create(() -> "BBS left arm");
    private static final List<BBSRenderCommand> COMMANDS = new ArrayList<>();
    private static final Matrix4f PROJECTION = new Matrix4f();

    private static boolean active;

    public static void extract()
    {
        Minecraft minecraft = Minecraft.getInstance();
        AbstractClientPlayer player = minecraft.player;
        AvatarRenderState state = minecraft.gameRenderer.gameRenderState().levelRenderState.playerRenderState.avatarRenderState;
        Morph morph = player == null ? null : Morph.getMorph(player);

        if (state == null || morph == null || morph.getForm() == null)
        {
            return;
        }

        FormRenderer<?> renderer = FormUtilsClient.getRenderer(morph.getForm());

        if (renderer != null)
        {
            state.setData(RIGHT_ARM, capture(renderer, player, state.lightCoords, InteractionHand.MAIN_HAND));
            state.setData(LEFT_ARM, capture(renderer, player, state.lightCoords, InteractionHand.OFF_HAND));
        }
    }

    private static BBSScene capture(FormRenderer<?> renderer, AbstractClientPlayer player, int light, InteractionHand hand)
    {
        boolean[] replaced = new boolean[1];
        BBSScene scene = BBSScene.capture((PoseStack stack) -> replaced[0] = renderer.renderArm(stack, light, player, hand));

        return replaced[0] ? scene : null;
    }

    public static boolean submitArm(PlayerRenderState player, HumanoidArm arm, PoseStack stack)
    {
        AvatarRenderState avatar = player.avatarRenderState;
        BBSScene scene = avatar == null ? null : avatar.getData(arm == HumanoidArm.RIGHT ? RIGHT_ARM : LEFT_ARM);

        if (scene == null)
        {
            return false;
        }

        submit(scene, stack);

        return true;
    }

    public static void submit(BBSScene scene, PoseStack stack)
    {
        Matrix4f matrix = new Matrix4f(RenderSystem.getModelViewStack()).mul(stack.last().pose());

        COMMANDS.addAll(scene.place(PROJECTION, matrix));
    }

    public static void projection(Matrix4fc projection)
    {
        PROJECTION.set(projection);
    }

    public static void begin()
    {
        COMMANDS.clear();
        active = true;
    }

    public static boolean isActive()
    {
        return active;
    }

    public static void render(RenderPass pass, GpuTextureView color, GpuTextureView depth)
    {
        if (COMMANDS.isEmpty())
        {
            return;
        }

        List<BBSRenderCommand> commands = List.copyOf(COMMANDS);

        COMMANDS.clear();
        ((BBSResumableRenderPass) pass).suspend(() -> BBSRenderContext.render(commands, RenderSystem.getDevice().createCommandEncoder(), color, depth));
    }

    public static void end()
    {
        COMMANDS.clear();
        active = false;
    }

    private BBSFirstPersonRendering()
    {}
}
