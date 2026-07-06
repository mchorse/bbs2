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
 * so this binding routes every field edit into the active state's channel at the
 * form editor's cursor instead of the property's own track.
 *
 * Since state channels are the animation (there is no static fallback in state
 * mode), the property always counts as animated here: every edit keys at the
 * playhead. The dope sheet's sheets are pre-created per property by
 * {@link UIAnimationStateEditor#setState}, so edits just land in an existing
 * channel and need no track rebuild.
 */
public class StateFormFieldBinding implements IFormFieldBinding
{
    private final UIFormEditor editor;

    public StateFormFieldBinding(UIFormEditor editor)
    {
        this.editor = editor;
    }

    /** The active state's channel for the given property, or null when there's no state / it isn't animatable. */
    private <V> KeyframeChannel<V> channelFor(BaseKeyframeFactoryValue<V> property)
    {
        AnimationState state = this.editor.statesKeyframes.getState();

        if (state == null || this.editor.form == null || property == null)
        {
            return null;
        }

        return state.properties.getOrCreate(this.editor.form, FormUtils.getPropertyPath(property));
    }

    @Override
    public ICursor getCursor()
    {
        return this.editor;
    }

    /**
     * In state mode every animatable property is driven by its state channel, so
     * it always counts as animated — this makes the panels retarget their edits
     * onto the state keyframe (created on demand) rather than the static value.
     */
    @Override
    public boolean isAnimated(BaseKeyframeFactoryValue<?> property)
    {
        return this.channelFor(property) != null;
    }

    @Override
    public <V> void set(BaseKeyframeFactoryValue<V> property, V value)
    {
        KeyframeChannel<V> channel = this.channelFor(property);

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
        KeyframeChannel<V> channel = this.channelFor(property);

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
        KeyframeChannel<V> channel = this.channelFor(property);

        if (channel == null)
        {
            return property.get();
        }

        float tick = this.editor.getCursor();

        /* Seed a fresh channel from the value currently shown at the playhead so
         * the first keyframe keeps the state's current pose instead of dropping to
         * defaults. Creating the keyframe is its own undoable edit. */
        BaseValue.edit(channel, (c) ->
        {
            if (c.isEmpty())
            {
                c.insert(tick, c.getFactory().copy(property.get()));
            }

            AutoKey.ensureKeyframe(c, tick);
        });

        return AutoKey.ensureKeyframe(channel, tick).getValue();
    }

    @Override
    public <V> V displayTarget(BaseKeyframeFactoryValue<V> property)
    {
        KeyframeChannel<V> channel = this.channelFor(property);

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
        KeyframeChannel<?> channel = this.channelFor(property);

        if (channel == null)
        {
            return;
        }

        menu.action(Icons.KEY, UIKeys.FILM_PROPERTY_TRACK_ADD, () -> this.addTrack(property));

        if (!channel.isEmpty())
        {
            menu.action(Icons.REMOVE, UIKeys.FILM_PROPERTY_TRACK_REMOVE, Colors.NEGATIVE, () ->
                BaseValue.edit(channel, KeyframeChannel::removeAll));
        }
    }

    @Override
    public void addTrack(BaseKeyframeFactoryValue<?> property)
    {
        KeyframeChannel<?> channel = this.channelFor(property);

        if (channel == null)
        {
            return;
        }

        float tick = this.editor.getCursor();

        BaseValue.edit(channel, (c) -> AutoKey.ensureKeyframe(c, tick));
    }
}
