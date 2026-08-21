package mchorse.bbs_mod.ui.forms.editors;

import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.ui.film.ICursor;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.utils.KeyframeAccent;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;

import java.util.function.Consumer;
import java.util.function.Supplier;
public interface IFormFieldBinding
{
    /** The playhead the bound properties are evaluated and keyed at. */
    ICursor getCursor();
    default boolean isAnimated(BaseKeyframeFactoryValue<?> property)
    {
        return property.isAnimated();
    }
    default KeyframeAccent accent(BaseKeyframeFactoryValue<?> property)
    {
        return accentOf(property == null ? null : property.getTrack(), this.getCursor().getCursor());
    }

    /** Whole-value edit: auto-key at the playhead when animated, static set otherwise. */
    <V> void set(BaseKeyframeFactoryValue<V> property, V value);

    /** In-place edit of a mutable compound value (the keyframe's value at the playhead when animated). */
    <V> void edit(BaseKeyframeFactoryValue<V> property, Consumer<V> mutator);

    /**
     * The object a continuously-mutating widget (transform editors) should write
     * into right now: the keyframe's value at the playhead when animated (the
     * keyframe is created on demand, seeded with the evaluated value), the live
     * static value otherwise.
     */
    <V> V editTarget(BaseKeyframeFactoryValue<V> property);

    /**
     * The object such a widget should display: the keyframe's value when one
     * sits exactly at the playhead (so edits land in it), the evaluated value
     * when animated in between, the live static value otherwise.
     */
    <V> V displayTarget(BaseKeyframeFactoryValue<V> property);

    /**
     * Multi-edit fan-out for in-place gesture edits: run the mutator over every
     * <em>other</em> selected keyframe value on the property's track. {@code edited}
     * is the value object the gesture itself writes into, excluded by identity so
     * it is not edited twice. Callers invoke this mid-gesture, right after mutating
     * the edit target, so the fanned writes ride the same lazily-flushed undo/sync
     * capture the target's channel registered. No-op by default; the film binding
     * fans when multi-edit mode is on.
     */
    default <V> void fanEditTarget(BaseKeyframeFactoryValue<V> property, V edited, Consumer<V> mutator)
    {}

    /** Fill the field's right-click menu with the property's track management actions. */
    void menu(ContextMenuManager menu, BaseKeyframeFactoryValue<?> property);

    /** Attach a keyframe track to the property (the "Add keyframe track" action). */
    void addTrack(BaseKeyframeFactoryValue<?> property);
    static ICursor cursorOf(Supplier<IFormFieldBinding> binding)
    {
        return new ICursor()
        {
            @Override
            public int getCursor()
            {
                IFormFieldBinding resolved = binding.get();

                return resolved == null ? 0 : resolved.getCursor().getCursor();
            }

            @Override
            public void setCursor(int tick)
            {}
        };
    }

    /**
     * The accent a channel driving a property implies at the given tick: none when
     * it is absent or empty, keyframe when one sits exactly at the tick, keyframable
     * otherwise. Shared by the binding implementations so a field's tint and its
     * dope sheet row read the same channel the same way.
     */
    static KeyframeAccent accentOf(KeyframeChannel<?> channel, int tick)
    {
        if (channel == null || channel.isEmpty())
        {
            return KeyframeAccent.NONE;
        }

        for (Keyframe<?> keyframe : channel.getKeyframes())
        {
            if ((int) keyframe.getTick() == tick)
            {
                return KeyframeAccent.KEYFRAME;
            }
        }

        return KeyframeAccent.KEYFRAMABLE;
    }
    static void accent(UIElement field, Supplier<IFormFieldBinding> binding, Supplier<? extends BaseKeyframeFactoryValue<?>> property)
    {
        field.accent(() ->
        {
            IFormFieldBinding resolved = binding.get();
            BaseKeyframeFactoryValue<?> value = property.get();

            return resolved == null || value == null ? KeyframeAccent.NONE : resolved.accent(value);
        });
    }
}
