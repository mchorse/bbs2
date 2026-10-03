package mchorse.bbs_mod.graphics.gui;

import mchorse.bbs_mod.graphics.BBSRenderCommand;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;

import java.util.List;

public record BBSGuiRenderState(List<? extends BBSRenderCommand> meshes, int x0, int y0, int x1, int y1, ScreenRectangle scissorArea, int color) implements PictureInPictureRenderState
{
    public BBSGuiRenderState(List<? extends BBSRenderCommand> meshes, int x0, int y0, int x1, int y1, ScreenRectangle scissorArea)
    {
        this(meshes, x0, y0, x1, y1, scissorArea, -1);
    }

    public BBSGuiRenderState
    {
        meshes = List.copyOf(meshes);
    }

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
