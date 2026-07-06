package mchorse.bbs_mod.ui.forms.editors;

import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.ui.film.ICursor;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;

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
     * track for the film, the active state's channel for the state editor. This
     * is what the panels gate on to decide whether a gesture retargets its edit
     * onto a keyframe (rather than the static value); the state editor answers
     * true for every animatable property, so its edits always key at the playhead.
     */
    default boolean isAnimated(BaseKeyframeFactoryValue<?> property)
    {
        return property.isAnimated();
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
}
