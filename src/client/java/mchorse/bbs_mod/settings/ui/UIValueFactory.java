package mchorse.bbs_mod.settings.ui;

import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.bindings.Bindings;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.utils.UI;

import java.util.List;

public class UIValueFactory
{
    /* Language key factories */

    public static String getTitleKey(BaseValue value)
    {
        return value.getId() + ".config.title";
    }

    public static String getCategoryTitleKey(BaseValue value)
    {
        return getValueLabelKey(value) + ".title";
    }

    public static String getCategoryTooltipKey(BaseValue value)
    {
        return getValueLabelKey(value) + ".tooltip";
    }

    public static String getValueLabelKey(BaseValue value)
    {
        List<String> segments = value.getPathSegments();
        String prefix = segments.remove(0);

        return prefix + ".config." + String.join(".", segments);
    }

    public static String getValueCommentKey(BaseValue value)
    {
        List<String> segments = value.getPathSegments();
        String prefix = segments.remove(0);

        return prefix + ".config." + String.join(".", segments) + "-comment";
    }

    /* UI element factories: widgets come out bound (read-through display,
     * write-through edits, limits adopted from the value) — settings fields
     * follow external changes (keybinds, /bbs config, other panels) live. */

    public static UIToggle booleanUI(ValueBoolean value)
    {
        UIToggle toggle = new UIToggle(L10n.lang(getValueLabelKey(value)), null);

        toggle.bind(Bindings.value(value));
        toggle.tooltip(L10n.lang(getValueCommentKey(value)));

        return toggle;
    }

    public static UITrackpad intUI(ValueInt value)
    {
        UITrackpad trackpad = new UITrackpad();

        trackpad.bind(Bindings.value(value)).delayedInput();
        trackpad.tooltip(L10n.lang(getValueCommentKey(value)));

        return trackpad;
    }

    public static UIColor colorUI(ValueInt value)
    {
        UIColor color = new UIColor(null);

        color.bind(Bindings.color(value));
        color.tooltip(L10n.lang(getValueCommentKey(value)));

        if (value.getSubtype() == ValueInt.Subtype.COLOR_ALPHA)
        {
            color.withAlpha();
        }

        return color;
    }

    public static UITrackpad floatUI(ValueFloat value)
    {
        UITrackpad trackpad = new UITrackpad();

        trackpad.bind(Bindings.value(value)).delayedInput();
        trackpad.tooltip(L10n.lang(getValueCommentKey(value)));

        return trackpad;
    }

    public static UITrackpad doubleUI(ValueDouble value)
    {
        UITrackpad trackpad = new UITrackpad();

        trackpad.bind(Bindings.value(value)).delayedInput();
        trackpad.tooltip(L10n.lang(getValueCommentKey(value)));

        return trackpad;
    }

    public static UITextbox stringUI(ValueString value)
    {
        UITextbox textbox = new UITextbox(10000, null);

        textbox.bind(Bindings.value(value));
        textbox.tooltip(L10n.lang(getValueLabelKey(value)));

        return textbox;
    }

    public static UIElement column(UIElement control, BaseValue value)
    {
        UIElement element = new UIElement();

        control.removeTooltip();
        element.row(0).preferred(0).height(20);
        element.add(UIValueFactory.label(value), control);

        return commetTooltip(element, value);
    }

    public static UILabel label(BaseValue value)
    {
        return UI.label(L10n.lang(UIValueFactory.getValueLabelKey(value)), 0).labelAnchor(0, 0.5F);
    }

    public static UIElement commetTooltip(UIElement element, BaseValue value)
    {
        element.tooltip(L10n.lang(UIValueFactory.getValueCommentKey(value)));

        return element;
    }
}
