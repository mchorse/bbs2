package mchorse.bbs_mod.ui.framework.elements.bindings;

import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;
import mchorse.bbs_mod.ui.framework.elements.utils.KeyframeAccent;
public interface IBinding <T>
{
    /**
     * The property this binding currently points at, or null when there is
     * nothing to edit (the field renders inert). Long-lived panels resolve
     * through suppliers, so the target may change identity between frames;
     * {@link Sync} treats a target swap as a reason to refresh.
     */
    public BaseValueBasic<?> resolve();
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
