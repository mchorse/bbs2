package mchorse.bbs_mod.ui.forms.editors.states.keyframes;

import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.states.AnimationState;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.ICursor;
import mchorse.bbs_mod.ui.film.utils.AutoKey;
import mchorse.bbs_mod.ui.forms.editors.IFormFieldBinding;
import mchorse.bbs_mod.ui.forms.editors.UIFormEditor;
import mchorse.bbs_mod.ui.framework.elements.utils.KeyframeAccent;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;

import java.util.function.Consumer;

/**
 * The standalone form editor's animation-state field binding. Unlike the film's
 * embedded per-property tracks, an {@link AnimationState} keeps its keyframes in
 * a separate path-keyed channel cluster ({@link mchorse.bbs_mod.forms.states.StateProperties}),
 * so this binding routes field edits into the active state's channel at the form
 * editor's cursor instead of the property's own track.
 *
 * <p>Mirrors {@link mchorse.bbs_mod.ui.film.replays.FilmFormFieldBinding}: the
 * state keeps a static value underneath, so an edit only keyframes when the
 * property is already animated in the state (a track was inserted) or auto-key is
 * on — otherwise it writes the static value. Inserting a track announces itself so
 * the dope sheet rebuilds and the row appears.</p>
 */
public class StateFormFieldBinding implements IFormFieldBinding
{
    private final UIFormEditor editor;

    public StateFormFieldBinding(UIFormEditor editor)
    {
        this.editor = editor;
    }

    private AnimationState state()
    {
        return this.editor.statesKeyframes.getState();
    }

    /** The channel already driving the property, or null when it isn't animated (never creates). */
    private <V> KeyframeChannel<V> readChannel(BaseKeyframeFactoryValue<V> property)
    {
        AnimationState state = this.state();

        if (state == null || this.editor.form == null || property == null)
        {
            return null;
        }

        return state.properties.getChannel(FormUtils.getPropertyPath(property));
    }

    /**
     * The channel for the property at the cursor, created and seeded on demand. A
     * fresh channel is seeded from the property's current value so its first keyframe
     * keeps the current state, and creating one announces new tracks so the dope
     * sheet rebuilds.
     */
    private <V> KeyframeChannel<V> keyChannel(BaseKeyframeFactoryValue<V> property)
    {
        AnimationState state = this.state();

        if (state == null || this.editor.form == null || property == null)
        {
            return null;
        }

        String path = FormUtils.getPropertyPath(property);
        boolean created = !state.properties.has(path);
        KeyframeChannel<V> channel = state.properties.getOrCreate(this.editor.form, path);

        if (channel == null)
        {
            return null;
        }

        float tick = this.editor.getCursor();

        BaseValue.edit(channel, (c) ->
        {
            if (c.isEmpty())
            {
                c.insert(tick, c.getFactory().copy(property.get()));
            }

            AutoKey.ensureKeyframe(c, tick);
        });

        if (created)
        {
            this.editor.markTracksChanged();
        }

        return channel;
    }

    /** Whether an edit should keyframe: the property is animated in the state, or auto-key mode is on. */
    private boolean shouldKey(BaseKeyframeFactoryValue<?> property)
    {
        return this.isAnimated(property) || this.editor.isAutoKey();
    }

    @Override
    public ICursor getCursor()
    {
        return this.editor;
    }

    @Override
    public boolean isAnimated(BaseKeyframeFactoryValue<?> property)
    {
        AnimationState state = this.state();

        return state != null && this.editor.form != null && property != null
            && state.properties.isAnimated(FormUtils.getPropertyPath(property));
    }

    @Override
    public KeyframeAccent accent(BaseKeyframeFactoryValue<?> property)
    {
        return IFormFieldBinding.accentOf(this.readChannel(property), this.editor.getCursor());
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

        float tick = this.editor.getCursor();

        BaseValue.edit(channel, (c) -> AutoKey.ensureKeyframe(c, tick).setValue(c.getFactory().copy(value)));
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

        float tick = this.editor.getCursor();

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

        return AutoKey.ensureKeyframe(channel, this.editor.getCursor()).getValue();
    }

    @Override
    public <V> V displayTarget(BaseKeyframeFactoryValue<V> property)
    {
        KeyframeChannel<V> channel = this.readChannel(property);

        if (channel == null || channel.isEmpty())
        {
            return property.get();
        }

        int tick = this.editor.getCursor();

        for (Keyframe<V> keyframe : channel.getKeyframes())
        {
            if ((int) keyframe.getTick() == tick)
            {
                return keyframe.getValue();
            }
        }

        /* The factory may interpolate into a shared buffer the caller holds across
         * frames — copy it */
        return channel.getFactory().copy(channel.interpolate(tick, property.get()));
    }

    @Override
    public void menu(ContextMenuManager menu, BaseKeyframeFactoryValue<?> property)
    {
        AnimationState state = this.state();

        if (state == null || this.editor.form == null || property == null)
        {
            return;
        }

        KeyframeChannel<?> channel = this.readChannel(property);
        String path = FormUtils.getPropertyPath(property);

        if (channel == null || channel.isEmpty())
        {
            menu.action(Icons.KEY, UIKeys.FILM_PROPERTY_TRACK_ADD, () -> this.addTrack(property));
        }
        else
        {
            menu.action(Icons.REMOVE, UIKeys.FILM_PROPERTY_TRACK_REMOVE, Colors.NEGATIVE, () ->
            {
                BaseValue.edit(state.properties, (p) -> p.removeChannel(this.editor.form, path));
                this.editor.markTracksChanged();
            });
        }
    }

    @Override
    public void addTrack(BaseKeyframeFactoryValue<?> property)
    {
        this.keyChannel(property);
    }
}
