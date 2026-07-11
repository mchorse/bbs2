package mchorse.bbs_mod.film;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.camera.clips.CameraClipContext;
import mchorse.bbs_mod.camera.clips.misc.AudioClientClip;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.utils.clips.Clip;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

import java.util.List;
import java.util.Map;

public class WorldFilmController extends BaseFilmController
{
    protected CameraClipContext context;
    protected Position position = new Position();

    public int tick;
    public int duration;

    public WorldFilmController(Film film)
    {
        super(film);

        this.createEntities();

        this.duration = film.camera.calculateDuration();
        this.context = new CameraClipContext();
        this.context.clips = film.camera;
    }

    /**
     * The clip context this controller applies its camera clips into every render
     * frame. Exposed so world-playback consumers (e.g. shader curve effects in
     * {@link mchorse.bbs_mod.client.BBSRendering}) can read curve values even when
     * no camera controller is active.
     */
    public CameraClipContext getContext()
    {
        return this.context;
    }

    @Override
    public Map<String, Integer> getActors()
    {
        return BBSModClient.getFilms().actors.get(this.film.getId());
    }

    @Override
    public int getTick()
    {
        return this.tick;
    }

    @Override
    public boolean hasFinished()
    {
        return this.tick >= this.duration;
    }

    @Override
    public void update()
    {
        if (!this.paused)
        {
            this.tick += 1;
        }

        super.update();
    }

    @Override
    public void render(WorldRenderContext context)
    {
        super.render(context);

        int tick = Math.max(this.tick, 0);
        List<Clip> clips = this.context.clips.getClips(tick);

        if (clips.isEmpty())
        {
            return;
        }

        /* Camera clips run in film space; this.position is kept in world space
         * between frames (it feeds e.g. the recording camera preview) */
        Point relative = this.film.relativeCoordinates.get();

        this.position.point.subtract(relative);
        this.context.clipData.clear();
        this.context.setup(tick, context.tickDelta());

        for (Clip clip : clips)
        {
            this.context.apply(clip, this.position);
        }

        this.position.point.add(relative);
        this.context.currentLayer = 0;

        AudioClientClip.manageSounds(this.context);
    }

    @Override
    public void shutdown()
    {
        this.context.shutdown();
    }
}