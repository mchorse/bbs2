package mchorse.bbs_mod.client;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.camera.controller.PlayCameraController;
import mchorse.bbs_mod.mixin.client.GameRendererAccessor;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.pip.GuiBannerResultRenderer;
import net.minecraft.client.gui.render.pip.GuiBookModelRenderer;
import net.minecraft.client.gui.render.pip.GuiEntityRenderer;
import net.minecraft.client.gui.render.pip.GuiProfilerChartRenderer;
import net.minecraft.client.gui.render.pip.GuiSkinRenderer;
import net.minecraft.client.renderer.GameRenderer;
import com.mojang.blaze3d.platform.Lighting;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.fabricmc.fabric.impl.client.rendering.GuiRendererExtensions;

import java.util.List;
import java.util.function.Consumer;

public final class BBSHudRendering
{
    private static final GuiRenderState STATE = new GuiRenderState();

    private static GuiRenderer renderer;
    private static boolean extracting;

    public static boolean isExtracting()
    {
        return extracting;
    }

    public static void reset()
    {
        STATE.reset();
    }

    public static void extract(Consumer<GuiGraphicsExtractor> extract)
    {
        Minecraft mc = Minecraft.getInstance();

        if (isPlayingCamera())
        {
            mc.gameRenderer.gameRenderState().guiRenderState.isHudHidden = true;

            return;
        }

        withDimensions(() -> extract.accept(new GuiGraphicsExtractor(mc, STATE, (int) mc.mouseHandler.getScaledXPos(mc.getWindow()), (int) mc.mouseHandler.getScaledYPos(mc.getWindow()))));
    }

    /**
     * BBS overlays go into the screen's GUI state instead of {@link #STATE}, because
     * the screen's GUI is drawn after the export capture, so they do not get recorded.
     */
    public static void extractOverlays(GuiGraphicsExtractor graphics, DeltaTracker delta)
    {
        if (isPlayingCamera() || Minecraft.getInstance().gui.hud.isHidden())
        {
            return;
        }

        BBSModClient.renderHud(graphics, delta);
    }

    private static boolean isPlayingCamera()
    {
        return BBSModClient.getCameraController().getCurrent() instanceof PlayCameraController;
    }

    public static void withDimensions(Runnable action)
    {
        boolean previous = extracting;

        extracting = true;

        try
        {
            action.run();
        }
        finally
        {
            extracting = previous;
        }
    }

    public static void render()
    {
        Minecraft mc = Minecraft.getInstance();
        GameRenderer game = mc.gameRenderer;
        GameRendererAccessor accessor = (GameRendererAccessor) game;

        if (renderer == null)
        {
            renderer = new GuiRenderer(STATE, game.featureRenderDispatcher(), List.of(new GuiEntityRenderer(mc.getEntityRenderDispatcher()), new GuiSkinRenderer(), new GuiBookModelRenderer(), new GuiBannerResultRenderer(mc.getAtlasManager()), new GuiProfilerChartRenderer()));
            ((GuiRendererExtensions) renderer).fabric_onReady();
        }

        RenderSystem.getDevice().createCommandEncoder().clearDepthTexture(game.mainRenderTarget().getDepthTexture(), 0D);
        game.lighting().setupFor(Lighting.Entry.ITEMS_3D);
        accessor.bbs$setUiLightmap(true);

        try
        {
            renderer.render();
            renderer.endFrame();
        }
        finally
        {
            accessor.bbs$setUiLightmap(false);
        }
    }

    public static void close()
    {
        if (renderer != null)
        {
            renderer.close();
            renderer = null;
        }

        STATE.reset();
    }
}
