package mchorse.bbs_mod.ui.framework.elements.input.keyframes.graphs;

import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.utils.Direction;
public class KeyframeEditStrip
{
    /** Width of the strip, measured in from the right edge of the view's graph area. */
    public static final int WIDTH = 20;

    /**
     * Whether the mouse rests on the strip with no keyframe work going on. A
     * keyframe under the cursor keeps its own picking, and a held modifier belongs
     * to the keyframe gestures (Ctrl insert/remove, Alt duplicate or column select,
     * Shift marquee), so the strip stays out of both their ways rather than
     * shadowing them at the right edge.
     */
    public static boolean isHovered(IUIKeyframeGraph graph, UIContext context, int x)
    {
        if (context.mouseX < x)
        {
            return false;
        }

        if (Window.isCtrlPressed() || Window.isAltPressed() || Window.isShiftPressed())
        {
            return false;
        }

        return graph.findKeyframe(context.mouseX, context.mouseY) == null;
    }

    /** Draw the hover state: a right-edge highlight bar with the action's icon centered on it. */
    public static void render(UIContext context, int x, int y, int h, Icon icon)
    {
        Area.SHARED.set(x, y, WIDTH, h);

        UIIcon.renderHighlight(context.batcher, Area.SHARED, Direction.RIGHT);
        context.batcher.icon(icon, Area.SHARED.mx(), Area.SHARED.my(), 0.5F, 0.5F);
    }
}
