package mchorse.bbs_mod.graphics.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.textures.FilterMode;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import mchorse.bbs_mod.graphics.Framebuffer;
import mchorse.bbs_mod.graphics.FramebufferPool;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;

import java.util.ArrayList;
import java.util.List;

public final class BBSGuiRenderer extends PictureInPictureRenderer<BBSGuiRenderState>
{
    private final FramebufferPool pool = new FramebufferPool();
    private final List<Framebuffer> targets = new ArrayList<>();
    private long frame = -1;
    private int used;

    @Override
    public Class<BBSGuiRenderState> getRenderStateClass()
    {
        return BBSGuiRenderState.class;
    }

    @Override
    public void prepare(BBSGuiRenderState state, GuiRenderState gui, FeatureRenderDispatcher dispatcher, int guiScale)
    {
        if (this.frame != BBSRendering.getFrameIndex())
        {
            while (this.targets.size() > this.used)
            {
                this.pool.release(this.targets.removeLast());
            }

            this.frame = BBSRendering.getFrameIndex();
            this.used = 0;
        }

        int width = Math.multiplyExact(state.x1() - state.x0(), guiScale);
        int height = Math.multiplyExact(state.y1() - state.y0(), guiScale);

        if (width <= 0 || height <= 0)
        {
            return;
        }

        Framebuffer target = this.used < this.targets.size() ? this.targets.get(this.used) : null;

        if (target != null && (target.getMainTexture().width != width || target.getMainTexture().height != height))
        {
            this.pool.release(target);
            target = null;
        }

        if (target == null)
        {
            target = this.pool.get(width, height);

            if (this.used == this.targets.size())
            {
                this.targets.add(target);
            }
            else
            {
                this.targets.set(this.used, target);
            }
        }

        this.used++;
        target.clear();
        Framebuffer output = target;

        BBSRendering.renderOffscreen(() -> BBSRenderContext.render(state.meshes(), RenderSystem.getDevice().createCommandEncoder(), output.getMainTexture().getTextureView(), output.getDepthTexture().getTextureView()));

        Texture colorTexture = target.getMainTexture();
        TextureSetup texture = TextureSetup.singleTexture(colorTexture.getTextureView(), RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST));
        int color = Colors.mulRGB(state.color(), Colors.getA(state.color()));

        gui.addBlitToCurrentLayer(new BlitRenderState(RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA, texture, state.pose(), state.x0(), state.y0(), state.x1(), state.y1(), 0F, 1F, 1F, 0F, color, state.scissorArea(), null));
    }

    @Override
    protected void renderToTexture(BBSGuiRenderState state, PoseStack pose, SubmitNodeCollector collector)
    {
        throw new IllegalStateException("BBS previews use a separate target for each submission");
    }

    @Override
    protected String getTextureLabel()
    {
        return "BBS preview";
    }

    @Override
    public void close()
    {
        this.pool.delete();
        this.targets.clear();
        super.close();
    }
}
