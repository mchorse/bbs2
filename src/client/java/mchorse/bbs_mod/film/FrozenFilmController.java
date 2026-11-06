package mchorse.bbs_mod.film;

import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.entities.IEntity;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

import java.util.Map;

public class FrozenFilmController extends BaseFilmController
{
    private final int tick;

    public static FrozenFilmController snapshot(Film film, int tick)
    {
        Film copy = new Film();

        copy.setId(film.getId());
        copy.fromData(film.toData());

        return new FrozenFilmController(copy, tick);
    }

    public FrozenFilmController(Film film, int tick)
    {
        super(film);

        this.tick = tick;
        this.paused = true;

        this.createEntities();
    }

    @Override
    public Map<String, Integer> getActors()
    {
        return null;
    }

    @Override
    public int getTick()
    {
        return this.tick;
    }

    /**
     * Actor replays are rendered too, because a frozen film spawns no actor entities.
     */
    @Override
    protected void renderEntity(WorldRenderContext context, Replay replay, IEntity entity)
    {
        FilmControllerContext filmContext = this.getFilmControllerContext(context, replay, entity);

        filmContext.transition = 0F;

        renderEntity(filmContext);
    }
}
