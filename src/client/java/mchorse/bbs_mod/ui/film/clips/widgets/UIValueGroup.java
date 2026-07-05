package mchorse.bbs_mod.ui.film.clips.widgets;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;

import java.util.Arrays;

/**
 * A clip's Position/Angle style section: a collapsible group of independently-animatable double
 * components, each with its own keyframe track. Every field carries its own track menu and accent,
 * but pressing the insert-frame key anywhere in the section attaches/inserts a track for ALL of the
 * components at once &mdash; so Position keys X/Y/Z together and Angle keys yaw/pitch/roll/fov
 * together. Factored out of the movement clip so any clip can reuse the grouped behaviour without
 * duplicating the field wiring.
 */
public class UIValueGroup extends UISection
{
    private final ValueDouble[] values;
    public final UITrackpad[] components;

    public UIValueGroup(IKey title, IUIClipsDelegate editor, ValueDouble[] values, IKey[] labels)
    {
        super(title, true);

        this.values = values;
        this.components = new UITrackpad[values.length];

        for (int i = 0; i < values.length; i++)
        {
            ValueDouble value = values[i];
            UITrackpad field = new UITrackpad((v) -> UIFieldBinding.set(editor, value, v));

            field.tooltip(labels[i]);

            /* Track menu + accent per field, but no per-field insert key — the section owns it below. */
            UIFieldBinding.decorate(field, editor, value);
            UIFieldBinding.sync(field, editor, value);

            this.components[i] = field;
            this.fields.add(field);
        }

        UIFieldBinding.insertTracksKey(this, editor, Arrays.asList(values));
    }

    /** Push the components' current values into their fields (sync also keeps them fresh per-frame). */
    public void fillData()
    {
        for (int i = 0; i < this.components.length; i++)
        {
            this.components[i].setValue(this.values[i].get());
        }
    }
}
