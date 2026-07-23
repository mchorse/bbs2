package mchorse.bbs_mod.ui.film.clips.widgets;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.utils.FilmBindings;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;

import java.util.Arrays;

/**
 * A clip's Position/Angle style section: a collapsible group of independently-animatable double
 * components, each with its own keyframe track. Every field is bound (playhead display, auto-key
 * edits, accent) and carries its own track menu, but pressing the insert-frame key anywhere in
 * the section attaches/inserts a track for ALL of the components at once &mdash; so Position keys
 * X/Y/Z together and Angle keys yaw/pitch/roll/fov together. Factored out of the movement clip so
 * any clip can reuse the grouped behaviour without duplicating the field wiring.
 */
public class UIValueGroup extends UISection
{
    public final UITrackpad[] components;

    public UIValueGroup(IKey title, IUIClipsDelegate editor, ValueDouble[] values, IKey[] labels)
    {
        super(title, true);

        this.components = new UITrackpad[values.length];

        for (int i = 0; i < values.length; i++)
        {
            ValueDouble value = values[i];
            UITrackpad field = new UITrackpad();

            field.tooltip(labels[i]);
            field.bind(FilmBindings.value(editor, value));

            /* Track menu per field, but no per-field insert key — the section owns it below. */
            field.context((menu) -> UIFieldBinding.actions(menu, editor, value));

            this.components[i] = field;
            this.fields.add(field);
        }

        UIFieldBinding.insertTracksKey(this, editor, Arrays.asList(values));
    }
}
