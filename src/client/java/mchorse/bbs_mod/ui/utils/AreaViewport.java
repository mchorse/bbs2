package mchorse.bbs_mod.ui.utils;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.graphics.window.GameWindow;
import mchorse.bbs_mod.ui.framework.UIContext;

/**
 * GL viewport over a UI area, for drawing 3D geometry in the UI pass with the projection
 * the area's world view was rendered with (the gizmo, the motion path).
 */
public class AreaViewport
{
    public static void apply(UIContext context, Area area)
    {
        GameWindow window = GameWindow.get();
        float rx = (float) Math.round(window.getWidth() / (double) context.menu.width);
        float ry = (float) Math.round(window.getHeight() / (double) context.menu.height);
        float size = BBSModClient.getOriginalFramebufferScale();
        int vx = (int) (area.x * rx);
        int vy = (int) (window.getHeight() - (area.y + area.h) * ry);
        int vw = (int) (area.w * rx);
        int vh = (int) (area.h * ry);

        RenderSystem.viewport((int) (vx * size), (int) (vy * size), (int) (vw * size), (int) (vh * size));
    }

    public static void restore()
    {
        GameWindow window = GameWindow.get();

        RenderSystem.viewport(0, 0, window.getFramebufferWidth(), window.getFramebufferHeight());
    }
}
