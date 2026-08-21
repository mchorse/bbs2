package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;

public interface ICursor
{
    public int getCursor();

    public void setCursor(int tick);

    /**
     * Auto-key mode: when on, an edit through the field binding keyframes the property
     * at the playhead even if it has no track yet (creating one), instead of touching
     * the static value. Off by default (e.g. the standalone form editor never auto-keys).
     */
    public default boolean isAutoKey()
    {
        return false;
    }

    /**
     * Multi-edit mode: when on, an edit that writes a keyframe at the playhead also
     * adds the edit's difference to every selected keyframe of the same track (see
     * {@link mchorse.bbs_mod.ui.film.utils.MultiEdit}). Off by default.
     */
    public default boolean isMultiEdit()
    {
        return false;
    }

    /**
     * The dope sheet row currently displaying the channel, whose selection multi-edit
     * fans edits onto; null when no row shows it (or the host has no dope sheet).
     */
    public default UIKeyframeSheet findSheet(KeyframeChannel<?> channel)
    {
        return null;
    }

    /**
     * Signal that the set of keyframe tracks changed (a track was just created or
     * removed), so track consumers such as the dope sheet rebuild. No-op by default.
     */
    public default void markTracksChanged()
    {}
}