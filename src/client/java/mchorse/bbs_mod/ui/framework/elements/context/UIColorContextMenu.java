package mchorse.bbs_mod.ui.framework.elements.context;

import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.input.color.UIColorPalette;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Color;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Compact color context menu: a grid of preset color swatches plus a reset button,
 * for changing something's color inline without opening a full color-picker overlay
 * panel. The callback receives the picked color, or {@code null} when reset to
 * default. Mirrors {@link UIInterpolationContextMenu} in spirit — a rich control
 * embedded straight in a context menu.
 */
public class UIColorContextMenu extends UIContextMenu
{
    /** Standard preset swatches for this menu: ten hues on the top row, their
     *  darker counterparts right below (given here in display order). */
    public static final List<Color> PRESETS = palette(
        0x1abc9c, 0x2ecc71, 0x3498db, 0x9b59b6, 0xe91e63, 0xf1c40f, 0xe67e22, 0xe74c3c, 0x95a5a6, 0x607d8b,
        0x11806a, 0x1f8b4c, 0x206694, 0x71368a, 0xad1457, 0xc27c0e, 0xa84300, 0x992d22, 0x979c9f, 0x546e7a
    );

    private static final int PADDING = UIConstants.MARGIN;
    private static final int HEADER = UIConstants.CONTROL_HEIGHT + UIConstants.MARGIN;
    private static final int CELL = UIConstants.CONTROL_HEIGHT;
    private static final int COLUMNS = 10;
    private static final int COLOR_WIDTH = 70;

    /** Turn hex colors listed in display order into a preset list ({@link UIColorPalette}
     *  renders lists back to front, so the list is built reversed). */
    private static List<Color> palette(int... hexes)
    {
        List<Color> colors = new ArrayList<>();

        for (int i = hexes.length - 1; i >= 0; i--)
        {
            colors.add(Color.rgb(hexes[i]));
        }

        return colors;
    }

    public UIColorPalette palette;
    public UIIcon reset;
    public UIColor color;

    public UIColorContextMenu(List<Color> colors, int initial, Consumer<Color> callback)
    {
        int width = COLUMNS * CELL;

        this.reset = new UIIcon(Icons.CLOSE, (b) -> this.pick(callback, null));
        this.reset.tooltip(UIKeys.KEYFRAMES_CONTEXT_COLOR_RESET);
        this.reset.relative(this).x(PADDING).y(PADDING).wh(UIConstants.CONTROL_HEIGHT, UIConstants.CONTROL_HEIGHT);

        /* Free-form picker on the right of the header, alongside the presets; it applies
         * live through the same callback and, being a control, leaves the menu open. */
        this.color = new UIColor((c) -> callback.accept(Color.rgb(c)));
        this.color.setColor(initial);
        this.color.relative(this.reset).x(1F, UIConstants.MARGIN).wTo(this.area, 1F, -PADDING).h(UIConstants.CONTROL_HEIGHT);

        this.palette = new UIColorPalette((color) -> this.pick(callback, color)).colors(colors).cellSize(CELL);

        int height = this.palette.getHeight(width);

        this.palette.relative(this).x(PADDING).y(PADDING + HEADER).wh(width, height);

        this.wh(width + PADDING * 2, HEADER + height + PADDING * 2);
        this.add(this.reset, this.color, this.palette);
    }

    private void pick(Consumer<Color> callback, Color color)
    {
        callback.accept(color);
        this.removeFromParent();
    }

    @Override
    public boolean isEmpty()
    {
        return false;
    }

    @Override
    public void setMouse(UIContext context)
    {
        this.xy(context.mouseX(), context.mouseY()).bounds(context.menu.overlay, 5);
    }
}
