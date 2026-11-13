package mchorse.bbs_mod.actions;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.actions.types.ActionClip;
import mchorse.bbs_mod.actions.types.AttackActionClip;
import mchorse.bbs_mod.actions.types.SwipeActionClip;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.utils.clips.Clips;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.WorldServer;

public class ActionRecorder
{
    private Film film;
    private EntityPlayerMP entity;
    private WorldServer world;
    private Clips clips = new Clips("...", BBSMod.getFactoryActionClips());
    private int tick;
    private int countdown;

    public ActionRecorder(Film film, EntityPlayerMP entity, int tick, int countdown)
    {
        this.film = film;
        this.entity = entity;
        /* Kept, so a portal during the take does not leave the hold in the old world */
        this.world = entity.getServerWorld();
        this.tick = tick;
        this.countdown = countdown;
    }

    public Film getFilm()
    {
        return this.film;
    }

    public WorldServer getWorld()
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

    public void tick(EntityPlayerMP player)
    {
        if (this.countdown > 0)
        {
            this.countdown -= 1;

            return;
        }

        if (player.swingProgressInt == -1)
        {
            this.add(new SwipeActionClip());

            if (BBSSettings.recordingSwipeDamage.get())
            {
                AttackActionClip clip = new AttackActionClip();

                clip.damage.set(2F);
                this.add(clip);
            }
        }

        this.tick += 1;
    }
}