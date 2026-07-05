package mchorse.bbs_mod.ui.film;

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
     * Signal that the set of keyframe tracks changed (a track was just created or
     * removed), so track consumers such as the dope sheet rebuild. No-op by default.
     */
    public default void markTracksChanged()
    {}
}