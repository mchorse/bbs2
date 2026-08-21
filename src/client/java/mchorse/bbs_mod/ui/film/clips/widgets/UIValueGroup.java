package mchorse.bbs_mod.ui.film.clips.widgets;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.utils.FilmBindings;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;

import java.util.Arrays;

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
            field.context((menu) -> UIFieldBinding.actions(menu, editor, value));

            this.components[i] = field;
            this.fields.add(field);
        }

        UIFieldBinding.insertTracksKey(this, editor, Arrays.asList(values));
    }
}
