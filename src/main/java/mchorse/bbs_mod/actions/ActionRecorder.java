package mchorse.bbs_mod.actions;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.actions.types.ActionClip;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.utils.clips.Clips;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public class ActionRecorder
{
    private Film film;
    private ServerPlayer entity;
    private ServerLevel world;
    private Clips clips = new Clips("...", BBSMod.getFactoryActionClips());
    private int tick;
    private int countdown;

    public ActionRecorder(Film film, ServerPlayer entity, int tick, int countdown)
    {
        this.film = film;
        this.entity = entity;
        /* Kept, so a portal during the take does not leave the hold in the old world */
        this.world = entity.level();
        this.tick = tick;
        this.countdown = countdown;
    }

    public Film getFilm()
    {
        return this.film;
    }

    public ServerLevel getWorld()
    {
        return this.world;
    }

    public Clips getClips()
    {
        return this.clips;
    }

    public Clips composeClips()
    {
        Clips clips = this.clips;

        clips.sortLayers();

        return clips;
    }

    public void add(ActionClip clip)
    {
        if (this.countdown > 0)
        {
            return;
        }

        clip.tick.set(this.tick);
        clip.duration.set(1);

        /* Captured coordinates are world space; store them relative to the film */
        Point relative = this.film.relativeCoordinates.get();

        clip.shift(-relative.x, -relative.y, -relative.z);

        this.clips.addClip(clip);
    }

    public void tick(ServerPlayer player)
    {
        if (this.countdown > 0)
        {
            this.countdown -= 1;

            return;
        }

        this.tick += 1;
    }
}