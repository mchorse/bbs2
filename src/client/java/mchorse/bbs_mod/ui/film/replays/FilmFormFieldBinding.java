package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.ui.film.ICursor;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.utils.AutoKey;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.forms.editors.IFormFieldBinding;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.utils.keyframes.Keyframe;

import java.util.function.Consumer;

/**
 * The film editor's form field binding: form tree properties live on the film's
 * absolute timeline (their tracks are rows of the replays dope sheet), so edits
 * go through the {@link UIFieldBinding} auto-key choke point at the film cursor
 * and the track menu is the replay-level one.
 */
public class FilmFormFieldBinding implements IFormFieldBinding
{
    private final UIFilmPanel filmPanel;

    public FilmFormFieldBinding(UIFilmPanel filmPanel)
    {
        this.filmPanel = filmPanel;
    }

    @Override
    public ICursor getCursor()
    {
        return this.filmPanel;
    }

    @Override
    public <V> void set(BaseKeyframeFactoryValue<V> property, V value)
    {
        UIFieldBinding.set(this.filmPanel, property, value);
    }

    @Override
    public <V> void edit(BaseKeyframeFactoryValue<V> property, Consumer<V> mutator)
    {
        UIFieldBinding.edit(this.filmPanel, property, mutator);
    }

    @Override
    public <V> V editTarget(BaseKeyframeFactoryValue<V> property)
    {
        /* Static edit unless the property is already animated or auto-key mode is on */
        if (!property.isAnimated() && !this.filmPanel.isAutoKey())
        {
            return property.getOriginalValue();
        }

        float tick = UIFieldBinding.cursorTick(this.filmPanel, property);
        boolean created = !property.hasTrack();

        /* Creating the keyframe is its own undoable edit, so the value mutation
         * that follows snapshots against a track that already has it. A fresh
         * auto-key track is seeded from the static value so the first keyframe
         * keeps the property's current state. */
        BaseValue.edit(property, (p) ->
        {
            if (!p.hasTrack())
            {
                p.createTrack().insert(tick, p.getFactory().copy(p.getOriginalValue()));
            }

            AutoKey.ensureKeyframe(p.getTrack(), tick);
        });

        if (created)
        {
            this.filmPanel.getEditorState().markTracksChanged();
        }

        return AutoKey.ensureKeyframe(property.getTrack(), tick).getValue();
    }

    @Override
    public <V> V displayTarget(BaseKeyframeFactoryValue<V> property)
    {
        if (!property.isAnimated())
        {
            return property.get();
        }

        float tick = UIFieldBinding.cursorTick(this.filmPanel, property);

        for (Keyframe<V> keyframe : property.getTrack().getKeyframes())
        {
            if (keyframe.getTick() == tick)
            {
                return keyframe.getValue();
            }
        }

        /* Factories may interpolate into a shared buffer that any other evaluation
         * overwrites, and the caller holds this object across frames — copy it */
        return property.getFactory().copy(property.evaluateAt(tick));
    }

    @Override
    public void menu(ContextMenuManager menu, BaseKeyframeFactoryValue<?> property)
    {
        UIFieldBinding.replayActions(menu, this.filmPanel, property);
    }

    @Override
    public void addTrack(BaseKeyframeFactoryValue<?> property)
    {
        UIFieldBinding.replayAddTrack(this.filmPanel, property);
    }
}
