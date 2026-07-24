package mchorse.bbs_mod.ui.film.clips.shader;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.iris.ShaderMenu;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;

/**
 * A single cell of the shader-options grid, mirroring the layout of the Iris shader-options menu.
 * Every non-empty cell renders the same way — a label on the left and a value box on the right —
 * so the picker mirrors Iris' screens without embedding live Iris widgets.
 *
 * <p>Value box by option kind: a numeric slider reads out on an input surface (centered number);
 * every other option/profile keeps a plain box with its localized value text; a boolean shows its
 * On/Off state as text (curving booleans is not possible, so they are context only).</p>
 *
 * <p>Interaction states: curvable &amp; not-added &rarr; active button (primary fill, hand cursor,
 * left-click fires the callback to add a curve channel); already-added &rarr; primary fill with a
 * lightened ring, inert; link &rarr; navigational ("&gt;"). Track removal stays on the keyframe
 * sheet's RMB menu.</p>
 */
public class UIShaderOptionCell extends UIElement
{
    public static final int CELL_HEIGHT = 20;

    private static final int MIN_VALUE_WIDTH = 44;
    private static final int LABEL_PADDING = 6;
    private static final float ADDED_BORDER_LIGHTEN = 0.4F;

    public final ShaderMenu.Cell cell;

    private final Consumer<UIShaderOptionCell> callback;
    private final Double numericValue;

    private String label = "";
    private String value = "";
    private boolean added;
    private boolean hover;

    public UIShaderOptionCell(ShaderMenu.Cell cell, Consumer<UIShaderOptionCell> callback)
    {
        this.cell = cell;
        this.callback = callback;
        this.numericValue = parseNumeric(cell.currentValue);

        this.h(CELL_HEIGHT);
    }

    private static Double parseNumeric(String value)
    {
        if (value == null)
        {
            return null;
        }

        try
        {
            return Double.parseDouble(value.trim());
        }
        catch (NumberFormatException e)
        {
            return null;
        }
    }

    public UIShaderOptionCell label(String label)
    {
        this.label = label == null ? "" : label;

        return this;
    }

    public UIShaderOptionCell value(String value)
    {
        this.value = value == null ? "" : value;

        return this;
    }

    public UIShaderOptionCell added(boolean added)
    {
        this.added = added;

        return this;
    }

    /**
     * Whether a left click adds a curve channel (curvable option not yet animated) or navigates to a
     * sub-screen (link).
     */
    public boolean isActivatable()
    {
        if (!this.isEnabled())
        {
            return false;
        }

        if (this.cell.type == ShaderMenu.CellType.LINK)
        {
            return true;
        }

        if (this.cell.type == ShaderMenu.CellType.OPTION)
        {
            return this.cell.curvable && !this.added;
        }

        return false;
    }

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        if (context.mouseButton == 0 && this.isActivatable() && this.area.isInside(context))
        {
            UIUtils.playClick();

            if (this.callback != null)
            {
                this.callback.accept(this);
            }

            return true;
        }

        return super.subMouseClicked(context);
    }

    @Override
    public void render(UIContext context)
    {
        this.hover = this.area.isInside(context);

        if (this.isActivatable() && this.hover)
        {
            context.requestCursor(GLFW.GLFW_HAND_CURSOR);
        }

        this.renderSkin(context);

        super.render(context);
    }

    private void renderSkin(UIContext context)
    {
        if (this.cell.type == ShaderMenu.CellType.EMPTY)
        {
            return;
        }

        Batcher2D batcher = context.batcher;
        FontRenderer font = batcher.getFont();
        Area a = this.area;
        boolean activatable = this.isActivatable();
        boolean lightBackground = activatable || this.added;

        /* Background — primary tint when the cell is a "button" (clickable/added), neutral otherwise. */
        int fill = lightBackground ? BBSColors.primaryColor(Colors.A100) : Colors.A50;

        if (activatable && this.hover)
        {
            fill = Colors.mulRGB(fill, 0.85F);
        }

        batcher.box(a.x, a.y, a.ex(), a.ey(), fill);

        if (this.added)
        {
            batcher.outline(a.x, a.y, a.ex(), a.ey(), addedBorderColor(), 2);
        }

        int textY = a.my(font.getHeight());
        int valueWidth = 0;

        if (this.cell.type == ShaderMenu.CellType.OPTION || this.cell.type == ShaderMenu.CellType.PROFILE)
        {
            valueWidth = Math.max(MIN_VALUE_WIDTH, font.getWidth(this.value) + 8);
            valueWidth = Math.min(valueWidth, a.w - LABEL_PADDING * 2);

            int vx = a.ex() - valueWidth - 2;
            int vy = a.y + 2;
            int vh = a.h - 4;

            /* Numeric sliders read out on an input surface box; other string/enum options keep a plain box. */
            int boxColor = this.cell.slider && this.numericValue != null ? BBSColors.inputSurface() : Colors.A50;

            batcher.box(vx, vy, vx + valueWidth, vy + vh, boxColor);

            int tx = vx + (valueWidth - font.getWidth(this.value)) / 2;

            batcher.text(this.value, tx, textY, Colors.WHITE, true);
        }
        else if (this.cell.type == ShaderMenu.CellType.LINK)
        {
            String arrow = ">";

            valueWidth = font.getWidth(arrow) + LABEL_PADDING;

            batcher.text(arrow, a.ex() - LABEL_PADDING - font.getWidth(arrow), textY, Colors.WHITE, true);
        }

        int labelWidth = a.w - LABEL_PADDING * 2 - valueWidth;

        if (labelWidth > 0)
        {
            /* A non-curvable option is muted to grey so curvable ones read as the actionable cells. */
            boolean nonCurvableOption = this.cell.type == ShaderMenu.CellType.OPTION && !this.cell.curvable;

            batcher.text(font.limitToWidth(this.label, labelWidth), a.x + LABEL_PADDING, textY, nonCurvableOption ? Colors.GRAY : Colors.WHITE, true);
        }
    }

    /** Added-ring color: the user's BBS primary colour, lightened ~40% toward white. */
    private static int addedBorderColor()
    {
        return Colors.lerp(BBSColors.primaryColor(Colors.A100), Colors.WHITE, ADDED_BORDER_LIGHTEN);
    }
}
