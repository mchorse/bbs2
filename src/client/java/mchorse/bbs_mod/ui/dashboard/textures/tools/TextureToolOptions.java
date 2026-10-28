package mchorse.bbs_mod.ui.dashboard.textures.tools;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.utils.Direction;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Options bar slots that the active texture tool fills: a row of trackpads and a row
 * of toggle/menu icons.
 */
public class TextureToolOptions
{
    public static final int HEIGHT = 20;

    public final UIElement trackpads;
    public final UIElement toggles;

    public static UIElement createTrackpad(Icon icon, IKey tooltip, UITrackpad trackpad)
    {
        UIElement option = new UIElement();

        option.wh(HEIGHT + 60, HEIGHT);
        option.tooltip(tooltip, Direction.BOTTOM);

        trackpad.relative(option).x(HEIGHT).y(0.5F).anchorY(0.5F).wh(60, UIConstants.CONTROL_HEIGHT).maxW(60).maxH(UIConstants.CONTROL_HEIGHT);

        UIIcon label = new UIIcon(icon, null);

        label.relative(option).wh(HEIGHT, HEIGHT).maxH(HEIGHT);
        label.hoverColor(label.activeColor);

        option.add(label, trackpad);

        return option;
    }

    public static UIIcon createToggle(Icon icon, IKey tooltip, Supplier<Boolean> active, Consumer<UIIcon> callback)
    {
        UIIcon toggle = new UIIcon(icon, callback);

        toggle.wh(HEIGHT, HEIGHT).maxH(HEIGHT);
        toggle.tooltip(tooltip, Direction.BOTTOM);
        toggle.highlight(() -> active.get() ? Direction.BOTTOM : null);

        return toggle;
    }

    public static UIIcon createMenu(Supplier<Icon> icon, IKey tooltip, Consumer<UIIcon> callback)
    {
        UIIcon menu = new UIIcon(icon, callback);

        menu.wh(HEIGHT, HEIGHT).maxH(HEIGHT);
        menu.tooltip(tooltip, Direction.BOTTOM);

        return menu;
    }

    public TextureToolOptions()
    {
        this.trackpads = UI.row(UIConstants.SCROLL_PADDING);
        this.trackpads.row().resize().height(HEIGHT);
        this.toggles = UI.row(0);
        this.toggles.row().resize().height(HEIGHT);
    }

    public void clear()
    {
        this.trackpads.removeAll();
        this.toggles.removeAll();
    }

    public void trackpad(UIElement... elements)
    {
        this.trackpads.add(elements);
    }

    public void toggle(UIElement... elements)
    {
        this.toggles.add(elements);
    }

    public boolean hasToggles()
    {
        return !this.toggles.getChildren().isEmpty();
    }
}
