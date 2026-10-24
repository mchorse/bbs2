package mchorse.bbs_mod.ui.utils;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.ui.framework.UIContext;
import net.minecraft.client.MinecraftClient;

/**
 * GL viewport over a UI area, for drawing 3D geometry in the UI pass with the projection
 * the area's world view was rendered with (the gizmo, the motion path).
 */
public class AreaViewport
{
    public static void apply(UIContext context, Area area)
    {
        MinecraftClient mc = MinecraftClient.getInstance();
        float rx = (float) Math.round(mc.getWindow().getWidth() / (double) context.menu.width);
        float ry = (float) Math.round(mc.getWindow().getHeight() / (double) context.menu.height);
        float size = BBSModClient.getOriginalFramebufferScale();
        int vx = (int) (area.x * rx);
        int vy = (int) (mc.getWindow().getHeight() - (area.y + area.h) * ry);
        int vw = (int) (area.w * rx);
        int vh = (int) (area.h * ry);

        RenderSystem.viewport((int) (vx * size), (int) (vy * size), (int) (vw * size), (int) (vh * size));
    }

    public static void restore()
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        RenderSystem.viewport(0, 0, mc.getWindow().getFramebufferWidth(), mc.getWindow().getFramebufferHeight());
    }
}
