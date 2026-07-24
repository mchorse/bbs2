package mchorse.bbs_mod.actions.types;

import mchorse.bbs_mod.actions.SuperFakePlayer;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayProperties;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.utils.clips.Clip;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;

public abstract class ActionClip extends Clip
{
    public final ValueInt frequency = new ValueInt("frequency", 0, 0, 1000);

    public ActionClip()
    {
        this.add(this.frequency);
    }

    public boolean isClient()
    {
        return false;
    }

    /**
     * The tick the client action last fired at. Film controllers apply client
     * actions every tick, so a clip parked on its trigger tick in the editor
     * would otherwise re-fire it every tick (e.g. re-posting a chat message
     * ~20×/second). We fire only on arrival and reset once the tick leaves the
     * firing window, so a replay (or scrubbing back onto it) fires again.
     */
    private transient int lastClientTick = Integer.MIN_VALUE;

    public final void applyClient(IEntity entity, Film film, Replay replay, int tick)
    {
        if (!this.enabled.get())
        {
            return;
        }

        int relaive = tick - this.tick.get();
        int frequency = this.frequency.get();
        boolean fire = frequency == 0 ? relaive == 0 : relaive % frequency == 0;

        if (!fire)
        {
            this.lastClientTick = Integer.MIN_VALUE;

            return;
        }

        if (tick != this.lastClientTick)
        {
            this.lastClientTick = tick;

            this.applyClientAction(entity, film, replay, tick);
        }
    }

    protected void applyClientAction(IEntity entity, Film film, Replay replay, int tick)
    {}

    public final void apply(LivingEntity actor, SuperFakePlayer player, Film film, Replay replay, int tick)
    {
        if (!this.enabled.get())
        {
            return;
        }

        int relaive = tick - this.tick.get();
        int frequency = this.frequency.get();

        if (frequency == 0)
        {
            if (relaive == 0)
            {
                this.applyAction(actor, player, film, replay, tick);
            }
        }
        else if (relaive % frequency == 0)
        {
            this.applyAction(actor, player, film, replay, tick);
        }
    }

    public void applyAction(LivingEntity actor, SuperFakePlayer player, Film film, Replay replay, int tick)
    {}

    protected void applyPositionRotation(SuperFakePlayer player, Film film, Replay replay, int tick)
    {
        ReplayProperties props = replay.props;
        Point relative = film == null ? Point.ZERO : film.relativeCoordinates.get();

        player.setPosition(props.x.evaluateAt(tick) + relative.x, props.y.evaluateAt(tick) + relative.y, props.z.evaluateAt(tick) + relative.z);
        player.setYaw(props.yaw.evaluateAt(tick).floatValue());
        player.setHeadYaw(props.headYaw.evaluateAt(tick).floatValue());
        player.setBodyYaw(props.bodyYaw.evaluateAt(tick).floatValue());
        player.setPitch(props.pitch.evaluateAt(tick).floatValue());
        player.setStackInHand(Hand.MAIN_HAND, props.mainHand.evaluateAt(tick).copy());
        player.setStackInHand(Hand.OFF_HAND, props.offHand.evaluateAt(tick).copy());
    }
}