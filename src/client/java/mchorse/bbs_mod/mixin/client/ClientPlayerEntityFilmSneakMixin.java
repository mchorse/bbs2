package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.film.Films;
import mchorse.bbs_mod.film.replays.Replay;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.Map;

/**
 * Keyboard input overwrites the replay's sneak state before the player updates its pose.
 * Read the replay directly to keep the pose and movement packets consistent throughout the tick.
 */
@Mixin(ClientPlayerEntity.class)
public class ClientPlayerEntityFilmSneakMixin
{
    @Unique
    private static Boolean getFilmSneaking(int entityId)
    {
        Films films = BBSModClient.getFilms();

        if (films == null)
        {
            return null;
        }

        for (String filmId : films.actors.keySet())
        {
            BaseFilmController controller = films.getController(filmId);
            Map<String, Integer> actors = controller == null ? null : controller.getActors();

            if (actors == null || !actors.containsValue(entityId))
            {
                continue;
            }

            List<Replay> replays = controller.film.replays.getList();

            for (int i = 0; i < replays.size(); i++)
            {
                Replay replay = replays.get(i);
                Integer actorId = actors.get(replay.getId());

                if (actorId != null && actorId == entityId && i != controller.exception)
                {
                    int tick = replay.getTick(controller.getTick());

                    return replay.props.sneaking.evaluateAt(tick) > 0;
                }
            }
        }

        return null;
    }

    @Inject(method = "isSneaking", at = @At("HEAD"), cancellable = true)
    private void bbsFilmIsSneaking(CallbackInfoReturnable<Boolean> info)
    {
        Boolean sneaking = getFilmSneaking(((ClientPlayerEntity) (Object) this).getId());

        if (sneaking != null)
        {
            info.setReturnValue(sneaking);
        }
    }
}
