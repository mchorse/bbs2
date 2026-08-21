package mchorse.bbs_mod.film;

public class UnsupportedFilmFormatException extends RuntimeException
{
    private final boolean legacy;

    public UnsupportedFilmFormatException(String message, boolean legacy)
    {
        super(message);

        this.legacy = legacy;
    }

    public boolean isLegacy()
    {
        return this.legacy;
    }
}
