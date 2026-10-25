package mchorse.bbs_mod.ui.film.controller;

import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;

/**
 * Which replay's motion path stays on screen when the selection moves on. Without a pin the
 * path follows whatever is selected, which is exactly wrong while lining one actor up against
 * another's route.
 */
public class MotionPathPin
{
    private Replay replay;
    private String bonePath;

    /** Pin {@code replay}'s path, of {@code bonePath} on its form (null for the replay itself). */
    public void pin(Replay replay, String bonePath)
    {
        this.replay = replay;
        this.bonePath = replay == null ? null : bonePath;
    }

    public void unpin()
    {
        this.replay = null;
        this.bonePath = null;
    }

    /** Whether a replay is pinned; a pin on a replay that is no longer in {@code film} is dropped. */
    public boolean isPinned(Film film)
    {
        if (this.replay != null && (film == null || !film.replays.getList().contains(this.replay)))
        {
            this.unpin();
        }

        return this.replay != null;
    }

    public Replay getReplay()
    {
        return this.replay;
    }

    public String getBonePath()
    {
        return this.bonePath;
    }
}
