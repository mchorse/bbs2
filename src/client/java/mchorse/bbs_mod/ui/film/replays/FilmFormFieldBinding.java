package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayKeyframes;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.ICursor;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.utils.AutoKey;
import mchorse.bbs_mod.ui.film.utils.MultiEdit;
import mchorse.bbs_mod.ui.forms.editors.IFormFieldBinding;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.utils.KeyframeAccent;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;

import java.util.function.Consumer;

/**
 * The film editor's form field binding. Form animation lives on the selected
 * replay's {@link ReplayKeyframes} cluster (keyed by form-property path), not
 * inside the form, so this routes every panel edit into the cluster's channel
 * at the film cursor instead of the property's own (now non-existent) track.
 *
 * Unlike the animation-state binding, the film keeps a static value underneath:
 * an edit only keyframes when the property is already animated or auto-key mode
 * is on; otherwise it writes the static value. New channels announce themselves
 * so the replays dope sheet rebuilds.
 */
public class FilmFormFieldBinding implements IFormFieldBinding
{
    private final UIFilmPanel filmPanel;

    public FilmFormFieldBinding(UIFilmPanel filmPanel)
    {
        this.filmPanel = filmPanel;
    }

    private Replay replay()
    {
        return this.filmPanel.getEditorState().getReplay();
    }

    /** The cluster this property edits to: the active additive layer (additive props), or the base animation. */
    private ReplayKeyframes animation(BaseKeyframeFactoryValue<?> property)
    {
        return this.filmPanel.getEditorState().getActiveAnimation(property);
    }

    /** The channel already driving the property, or null when it isn't animated (never creates). */
    private <V> KeyframeChannel<V> readChannel(BaseKeyframeFactoryValue<V> property)
    {
        Replay replay = this.replay();

        if (replay == null || property == null)
        {
            return null;
        }

        return this.animation(property).get(FormUtils.getPropertyPath(property));
    }

    /**
     * The channel for the property at the film cursor, created and seeded on
     * demand. A fresh channel is seeded from the property's current value so its
     * first keyframe keeps the current state, and creating one announces new
     * tracks so the dope sheet rebuilds.
     */
    private <V> KeyframeChannel<V> keyChannel(BaseKeyframeFactoryValue<V> property)
    {
        Replay replay = this.replay();

        if (replay == null || property == null)
        {
            return null;
        }

        ReplayKeyframes animation = this.animation(property);
        String path = FormUtils.getPropertyPath(property);
        boolean created = !animation.has(path);
        KeyframeChannel<V> channel = animation.getOrCreate(replay.form.get(), path);

        if (channel == null)
        {
            return null;
        }

        float tick = this.filmPanel.getCursor();
        int sizeBefore = channel.getKeyframes().size();

        BaseValue.edit(channel, (c) ->
        {
            if (c.isEmpty())
            {
                c.insert(tick, c.getFactory().copy(property.get()));

                /* Auto-key keys a fresh pose bone at every column its siblings already
                 * key, so the whole pose stays keyed together */
                AutoKey.backfillPoseColumns(this.filmPanel, animation, property, c);
            }

            AutoKey.ensureKeyframe(c, tick);
        });

        if (created)
        {
            this.filmPanel.getEditorState().markTracksChanged();
        }

        /* Blender behavior: the keyframe an edit writes at the cursor joins the
         * dope sheet selection instead of replacing it */
        Keyframe<V> keyframe = AutoKey.findKeyframe(channel, tick);

        if (keyframe != null)
        {
            boolean inserted = channel.getKeyframes().size() != sizeBefore;

            this.filmPanel.replayEditor.addEditedKeyframeToSelection(channel, keyframe, inserted);
        }

        return channel;
    }

    /** Whether an edit should keyframe: the property is animated, or auto-key mode is on. */
    private boolean shouldKey(BaseKeyframeFactoryValue<?> property)
    {
        return this.isAnimated(property) || this.filmPanel.isAutoKey();
    }

    @Override
    public ICursor getCursor()
    {
        return this.filmPanel;
    }

    @Override
    public boolean isAnimated(BaseKeyframeFactoryValue<?> property)
    {
        Replay replay = this.replay();

        return replay != null && property != null && this.animation(property).isAnimated(FormUtils.getPropertyPath(property));
    }

    /**
     * Read straight from the channel this property edits to — the active layer for
     * additive props, the base cluster otherwise — so the field's tint reflects the
     * cluster the animation lives in (and the layer the user is editing), not the
     * property's own now-empty embedded track.
     */
    @Override
    public KeyframeAccent accent(BaseKeyframeFactoryValue<?> property)
    {
        return IFormFieldBinding.accentOf(this.readChannel(property), this.filmPanel.getCursor());
    }

    @Override
    public <V> void set(BaseKeyframeFactoryValue<V> property, V value)
    {
        if (!this.shouldKey(property))
        {
            property.set(value);

            return;
        }

        KeyframeChannel<V> channel = this.keyChannel(property);

        if (channel == null)
        {
            property.set(value);

            return;
        }

        float tick = this.filmPanel.getCursor();

        BaseValue.edit(channel, (c) -> MultiEdit.setValue(this.filmPanel, c, AutoKey.ensureKeyframe(c, tick), value));
    }

    @Override
    public <V> void edit(BaseKeyframeFactoryValue<V> property, Consumer<V> mutator)
    {
        if (!this.shouldKey(property))
        {
            BaseValue.edit(property, (p) -> mutator.accept(p.getOriginalValue()));

            return;
        }

        KeyframeChannel<V> channel = this.keyChannel(property);

        if (channel == null)
        {
            BaseValue.edit(property, (p) -> mutator.accept(p.getOriginalValue()));

            return;
        }

        float tick = this.filmPanel.getCursor();

        BaseValue.edit(channel, (c) -> mutator.accept(AutoKey.ensureKeyframe(c, tick).getValue()));
    }

    @Override
    public <V> V editTarget(BaseKeyframeFactoryValue<V> property)
    {
        /* Static edit unless the property is already animated or auto-key mode is on */
        if (!this.shouldKey(property))
        {
            return property.getOriginalValue();
        }

        KeyframeChannel<V> channel = this.keyChannel(property);

        if (channel == null)
        {
            return property.getOriginalValue();
        }

        return AutoKey.ensureKeyframe(channel, this.filmPanel.getCursor()).getValue();
    }

    @Override
    public <V> void fanEditTarget(BaseKeyframeFactoryValue<V> property, V edited, Consumer<V> mutator)
    {
        if (!this.filmPanel.isMultiEdit())
        {
            return;
        }

        KeyframeChannel<V> channel = this.readChannel(property);
        UIKeyframeSheet sheet = channel == null ? null : this.filmPanel.findSheet(channel);

        if (sheet == null)
        {
            return;
        }

        for (Keyframe keyframe : sheet.selection.getSelected())
        {
            if (keyframe.getValue() != edited)
            {
                mutator.accept((V) keyframe.getValue());
            }
        }
    }

    @Override
    public <V> V displayTarget(BaseKeyframeFactoryValue<V> property)
    {
        KeyframeChannel<V> channel = this.readChannel(property);

        if (channel == null || channel.isEmpty())
        {
            return property.get();
        }

        int tick = this.filmPanel.getCursor();

        for (Keyframe<V> keyframe : channel.getKeyframes())
        {
            if ((int) keyframe.getTick() == tick)
            {
                return keyframe.getValue();
            }
        }

        /* Factories may interpolate into a shared buffer the caller holds across
         * frames — copy it */
        return channel.getFactory().copy(channel.interpolate(tick, property.get()));
    }

    @Override
    public void menu(ContextMenuManager menu, BaseKeyframeFactoryValue<?> property)
    {
        Replay replay = this.replay();

        if (replay == null || property == null)
        {
            return;
        }

        KeyframeChannel<?> channel = this.readChannel(property);
        String path = FormUtils.getPropertyPath(property);

        if (channel == null || channel.isEmpty())
        {
            menu.action(Icons.CURVES, UIKeys.FILM_PROPERTY_TRACK_ADD, () -> this.addTrack(property));
        }
        else
        {
            menu.action(Icons.EDIT, UIKeys.FILM_PROPERTY_TRACK_EDIT, () -> this.filmPanel.replayEditor.focusTrack(property));
            menu.action(Icons.REMOVE, UIKeys.FILM_PROPERTY_TRACK_REMOVE, Colors.NEGATIVE, () ->
            {
                ReplayKeyframes animation = this.animation(property);

                BaseValue.edit(animation, (a) -> a.removeChannel(replay.form.get(), path));
                this.filmPanel.getEditorState().markTracksChanged();
            });
        }
    }

    @Override
    public void addTrack(BaseKeyframeFactoryValue<?> property)
    {
        this.keyChannel(property);
    }
}
