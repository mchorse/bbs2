package mchorse.bbs_mod.ui.framework.elements.bindings;

import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;
import mchorse.bbs_mod.ui.framework.elements.utils.KeyframeAccent;

/**
 * The binding seam between an input widget and an editable property: where the
 * widget's displayed value comes from and where an edit lands. Implementations
 * are policy objects — a static binding reads the authored value and writes via
 * plain set(), while editor-context bindings may evaluate at a playhead and
 * commit through an auto-key choke point. Widgets stay policy-blind: they
 * render from {@link #read()} when idle and push edits into {@link #commit}.
 *
 * The display side is driven by {@link Sync}, gated on (resolved target
 * identity, {@link BaseValue#getRevision()}, {@link #displayTick()}) so an idle
 * frame costs three compares — no evaluation, no boxing, no text formatting.
 */
public interface IBinding <T>
{
    /**
     * The property this binding currently points at, or null when there is
     * nothing to edit (the field renders inert). Long-lived panels resolve
     * through suppliers, so the target may change identity between frames;
     * {@link Sync} treats a target swap as a reason to refresh.
     */
    public BaseValueBasic<?> resolve();

    /**
     * The value the widget should display right now. Implementations MUST
     * return defensive copies for mutable types — interpolation buffers are
     * shared, and a widget must never receive an object the evaluator owns.
     */
    public T read();

    /** Land an edit. Must be a no-op while {@link #resolve()} is null. */
    public void commit(T value);

    /**
     * Extra freshness key component for bindings whose displayed value depends
     * on a moving cursor (a film playhead); static bindings leave it constant.
     */
    public default float displayTick()
    {
        return 0;
    }

    /** Keyframe accent for the bound field; static contexts stay unaccented. */
    public default KeyframeAccent accent()
    {
        return KeyframeAccent.NONE;
    }
}
