package mchorse.bbs_mod.film;

/**
 * Thrown when film data can't be loaded because it was written in an
 * unsupported format: either by the pre-property-tracks versions of the mod
 * (the channel-based keyframe format, which has no automatic migration), or by
 * a newer version than this one.
 */
public class UnsupportedFilmFormatException extends RuntimeException
{
    private final boolean legacy;

    public UnsupportedFilmFormatException(String message, boolean legacy)
    {
        super(message);

        this.legacy = legacy;
    }

    /** Whether the data is older than supported (as opposed to newer). */
    public boolean isLegacy()
    {
        return this.legacy;
    }
}
