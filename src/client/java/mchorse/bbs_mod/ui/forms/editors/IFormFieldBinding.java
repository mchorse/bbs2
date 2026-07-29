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

/**
 * How a form editor host binds the category panels' fields to animatable form
 * properties. Hosts with a timeline (the film editor) implement this to route
 * edits through the auto-key choke point (keyframe at the playhead when the
 * property is animated), resolve continuous-edit targets onto keyframe values,
 * and offer the track management context menu. The standalone form editor has
 * no timeline and returns no binding at all ({@link IFormEditorHost#getFieldBinding()}
 * stays null) — the panels then fall back to plain static writes.
 */
public interface IFormFieldBinding
{
    /** The playhead the bound properties are evaluated and keyed at. */
    ICursor getCursor();

    /**
     * Whether the property is animated in this host's store — its own embedded
     * track for the film, the active state's channel for the state editor.
     *
     * <p>This answers "is it animated", NOT "should this edit key". Do not gate a
     * gesture's retargeting on it: auto-key mode keys a property that isn't animated
     * yet, and {@link #editTarget} already weighs both. Panels that repeated this
     * test around an {@code editTarget} call silently lost the auto-key half.</p>
     */
    default boolean isAnimated(BaseKeyframeFactoryValue<?> property)
    {
        return property.isAnimated();
    }

    /**
     * The Blender-style keyframe accent of the property in this host's animation
     * store, driving the bound field's self-tint: {@link KeyframeAccent#NONE} when
     * it is static here, {@link KeyframeAccent#KEYFRAMABLE} when animated with no
     * keyframe exactly at the playhead, {@link KeyframeAccent#KEYFRAME} when one
     * sits there. Unlike a raw {@link BaseKeyframeFactoryValue#isAnimated()} read
     * this consults the store the animation actually lives in — the film's replay
     * cluster (its active layer), the state's channel — so the tint stays correct
     * even though the property's own embedded track is gone.
     */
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

    /**
     * Playhead proxy over a lazily-resolved binding — decorations attach at
     * construction time, before the host (and with it the binding) is wired in.
     */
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

    /**
     * Wire a bound field's self-tint to its property's keyframe state in the host's
     * store, re-read every frame so it tracks the playhead (and the active layer).
     * Idle without a binding — the standalone editor's fields stay untinted.
     */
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
