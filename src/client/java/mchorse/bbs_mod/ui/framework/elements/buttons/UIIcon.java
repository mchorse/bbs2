package mchorse.bbs_mod.ui.framework.elements.buttons;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.function.Consumer;
import java.util.function.Supplier;

public class UIIcon extends UIClickable<UIIcon>
{
    private Icon icon;
    private Supplier<Icon> iconSupplier;

    public int iconColor = Colors.WHITE;
    public int hoverColor = Colors.LIGHTEST_GRAY;
    public int activeColor = Colors.LIGHTEST_GRAY;

    public int disabledColor = 0x80404040;

    private boolean active;
    private Supplier<Direction> highlight;

    /**
     * Render a selection highlight on one edge of the area: a solid color bar on the {@code direction}
     * side, fading into a gradient towards the opposite edge. Tinted with the primary color.
     */
    public static void renderHighlight(Batcher2D batcher, Area area, Direction direction)
    {
        renderHighlight(batcher, area, direction, BBSSettings.primaryColor.get());
    }

    /** Same highlight, but tinted with an explicit RGB {@code color} instead of the primary color. */
    public static void renderHighlight(Batcher2D batcher, Area area, Direction direction, int color)
    {
        renderHighlight(batcher, area, direction, color, 1F);
    }

    /** Same highlight, faded by an overall {@code alpha} (0..1) &mdash; for transient flashes. */
    public static void renderHighlight(Batcher2D batcher, Area area, Direction direction, int color, float alpha)
    {
        int rgb = color & Colors.RGB;
        int bar = Colors.setA(rgb, alpha);
        int near = Colors.setA(rgb, 0.75F * alpha);
        int far = Colors.setA(rgb, 0F);
        int t = 2;

        switch (direction)
        {
            case TOP:
                batcher.box(area.x, area.y, area.ex(), area.y + t, bar);
                batcher.gradientVBox(area.x, area.y + t, area.ex(), area.ey(), near, far);
                break;
            case BOTTOM:
                batcher.box(area.x, area.ey() - t, area.ex(), area.ey(), bar);
                batcher.gradientVBox(area.x, area.y, area.ex(), area.ey() - t, far, near);
                break;
            case LEFT:
                batcher.box(area.x, area.y, area.x + t, area.ey(), bar);
                batcher.gradientHBox(area.x + t, area.y, area.ex(), area.ey(), near, far);
                break;
            case RIGHT:
                batcher.box(area.ex() - t, area.y, area.ex(), area.ey(), bar);
                batcher.gradientHBox(area.x, area.y, area.ex() - t, area.ey(), far, near);
                break;
        }
    }

    public UIIcon(Icon icon, Consumer<UIIcon> callback)
    {
        super(callback);

        this.icon = icon;
        this.wh(20, 20);
    }

    public UIIcon(Supplier<Icon> iconSupplier, Consumer<UIIcon> callback)
    {
        super(callback);

        this.iconSupplier = iconSupplier;
        this.wh(20, 20);
    }

    public Icon getIcon()
    {
        if (this.iconSupplier != null)
        {
            Icon icon = this.iconSupplier.get();

            if (icon != null)
            {
                return icon;
            }
        }

        return this.icon;
    }

    public UIIcon both(Icon icon)
    {
        this.icon = icon;

        return this;
    }

    public UIIcon both(Supplier<Icon> icon)
    {
        this.iconSupplier = icon;

        return this;
    }

    public UIIcon iconColor(int color)
    {
        this.iconColor = color;

        return this;
    }

    public UIIcon hoverColor(int color)
    {
        this.hoverColor = color;

        return this;
    }

    public UIIcon disabledColor(int color)
    {
        this.disabledColor = color;

        return this;
    }

    public UIIcon activeColor(int color)
    {
        this.activeColor = color;

        return this;
    }

    public UIIcon active(boolean active)
    {
        this.active = active;

        return this;
    }

    public boolean isActive()
    {
        return this.active;
    }

    /**
     * Make this icon draw its own selection highlight. Each frame the supplier is polled: when it
     * returns a {@link Direction} a highlight bar is rendered on that edge of the icon (in front of
     * the backdrop, behind the glyph); returning {@code null} skips it. This replaces the scattered
     * {@code renderHighlight(batcher, icon.area, direction)} calls hosts used to make on an icon's
     * behalf &mdash; the icon now owns its highlight.
     */
    public UIIcon highlight(Supplier<Direction> directionSupplier)
    {
        this.highlight = directionSupplier;

        return this;
    }

    @Override
    protected UIIcon get()
    {
        return this;
    }

    @Override
    protected void renderSkin(UIContext context)
    {
        /* Selection highlight, drawn under the accent and glyph &mdash; the same z-order hosts used to
         * get by rendering it before the icon in their own render pass. */
        if (this.highlight != null)
        {
            Direction direction = this.highlight.get();

            if (direction != null)
            {
                renderHighlight(context.batcher, this.area, direction);
            }
        }

        /* Keyframe accent: a translucent accent fill behind the icon (used by animatable pick buttons) + outer border. */
        this.renderAccentOverlay(context);
        this.renderAccentBorder(context);

        Icon icon = this.getIcon();
        int color;
        
        if (this.isEnabled())
        {
            if (this.active)
            {
                color = this.activeColor;
            }
            else
            {
                color = this.hover ? this.hoverColor : this.iconColor;
            }
        }
        else
        {
            color = this.disabledColor;
        }

        context.batcher.icon(icon, color, this.area.mx(), this.area.my(), 0.5F, 0.5F);
    }
}