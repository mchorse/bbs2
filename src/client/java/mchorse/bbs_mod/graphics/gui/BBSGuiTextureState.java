package mchorse.bbs_mod.graphics.gui;

import mchorse.bbs_mod.graphics.texture.Texture;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;

import java.util.function.Supplier;

public record BBSGuiTextureState(Supplier<Texture> texture, int x0, int y0, int x1, int y1, ScreenRectangle scissorArea) implements PictureInPictureRenderState
{
    @Override
    public float scale()
    {
        return 1F;
    }

    @Override
    public ScreenRectangle bounds()
    {
        return PictureInPictureRenderState.getBounds(this.x0, this.y0, this.x1, this.y1, this.scissorArea);
    }
}
