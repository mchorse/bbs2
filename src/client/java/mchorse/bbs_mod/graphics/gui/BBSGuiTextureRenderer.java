package mchorse.bbs_mod.graphics.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.textures.FilterMode;
import mchorse.bbs_mod.graphics.texture.Texture;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;

public final class BBSGuiTextureRenderer extends PictureInPictureRenderer<BBSGuiTextureState>
{
    @Override
    public Class<BBSGuiTextureState> getRenderStateClass()
    {
        return BBSGuiTextureState.class;
    }

    @Override
    public void prepare(BBSGuiTextureState state, GuiRenderState gui, FeatureRenderDispatcher dispatcher, int guiScale)
    {
        Texture prepared = state.texture().get();
        TextureSetup texture = TextureSetup.singleTexture(prepared.getTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));

        gui.addBlitToCurrentLayer(new BlitRenderState(RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA, texture, state.pose(), state.x0(), state.y0(), state.x1(), state.y1(), 0F, 1F, 1F, 0F, -1, state.scissorArea(), null));
    }

    @Override
    protected void renderToTexture(BBSGuiTextureState state, PoseStack pose, SubmitNodeCollector collector)
    {
        throw new IllegalStateException("Cached GUI textures are prepared by their owner");
    }

    @Override
    protected String getTextureLabel()
    {
        return "BBS cached GUI";
    }
}
