package mchorse.bbs_mod.graphics.gui;

import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.graphics.BBSRenderTargets;
import mchorse.bbs_mod.graphics.Framebuffer;
import mchorse.bbs_mod.mixin.client.GuiRendererAccessor;
import mchorse.bbs_mod.mixin.client.RenderTargetAccessor;
import net.fabricmc.fabric.impl.client.rendering.GuiRendererExtensions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.pip.GuiBannerResultRenderer;
import net.minecraft.client.gui.render.pip.GuiBookModelRenderer;
import net.minecraft.client.gui.render.pip.GuiEntityRenderer;
import net.minecraft.client.gui.render.pip.GuiProfilerChartRenderer;
import net.minecraft.client.gui.render.pip.GuiSkinRenderer;
import net.minecraft.client.renderer.state.WindowRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;

import java.util.ArrayList;
import java.util.List;

public final class BBSGuiSurface
{
    private static final List<GuiRenderer> RENDERERS = new ArrayList<>();

    private static int depth;

    public static void render(GuiRenderState state, Framebuffer framebuffer, int guiScale)
    {
        Minecraft mc = Minecraft.getInstance();

        if (depth == RENDERERS.size())
        {
            GuiRenderer renderer = new GuiRenderer(new GuiRenderState(), mc.gameRenderer.featureRenderDispatcher(), List.of(new GuiEntityRenderer(mc.getEntityRenderDispatcher()), new GuiSkinRenderer(), new GuiBookModelRenderer(), new GuiBannerResultRenderer(mc.getAtlasManager()), new GuiProfilerChartRenderer()));

            ((GuiRendererExtensions) renderer).fabric_onReady();
            RENDERERS.add(renderer);
        }

        GuiRenderer renderer = RENDERERS.get(depth);
        RenderTarget main = mc.gameRenderer.mainRenderTarget();
        RenderTarget target = new RenderTarget("BBS GUI", framebuffer.getMainTexture().getFormat().gpu, framebuffer.getDepthTexture().getFormat().gpu) {};
        RenderTargetAccessor attachments = (RenderTargetAccessor) target;

        target.width = framebuffer.getMainTexture().width;
        target.height = framebuffer.getMainTexture().height;
        attachments.bbs$setColorTexture(framebuffer.getMainTexture().getTexture());
        attachments.bbs$setColorTextureView(framebuffer.getMainTexture().getTextureView());
        attachments.bbs$setDepthTexture(framebuffer.getDepthTexture().getTexture());
        attachments.bbs$setDepthTextureView(framebuffer.getDepthTexture().getTextureView());

        WindowRenderState window = mc.gameRenderer.gameRenderState().windowRenderState;
        int width = window.width;
        int height = window.height;
        int scale = window.guiScale;
        GpuBufferSlice projection = RenderSystem.getProjectionMatrixBuffer();
        ProjectionType projectionType = RenderSystem.getProjectionType();
        GpuBufferSlice lights = RenderSystem.getShaderLights();
        GpuBufferSlice fog = RenderSystem.getShaderFog();

        ((GuiRendererAccessor) renderer).bbs$setRenderState(state);
        window.width = target.width;
        window.height = target.height;
        window.guiScale = guiScale;
        BBSRenderTargets.swap(main, target);
        RenderSystem.getModelViewStack().pushMatrix().identity();
        depth++;

        try
        {
            framebuffer.clear();
            BBSRendering.renderOffscreen(renderer::render);
            renderer.endFrame();
        }
        finally
        {
            depth--;
            RenderSystem.getModelViewStack().popMatrix();
            BBSRenderTargets.swap(main, target);
            BBSRenderTargets.detach(target);
            window.width = width;
            window.height = height;
            window.guiScale = scale;
            ((GuiRendererAccessor) renderer).bbs$setRenderState(new GuiRenderState());
            RenderSystem.setProjectionMatrix(projection, projectionType);
            RenderSystem.setShaderLights(lights);
            RenderSystem.setShaderFog(fog);
        }
    }

    public static void close()
    {
        for (GuiRenderer renderer : RENDERERS)
        {
            renderer.close();
        }

        RENDERERS.clear();
    }
}
