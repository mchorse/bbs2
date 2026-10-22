package mchorse.bbs_mod.actions.types;

import mchorse.bbs_mod.actions.SuperFakePlayer;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayProperties;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.utils.clips.Clip;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.EnumHand;

public abstract class ActionClip extends Clip
{
    public final ValueInt frequency = new ValueInt("frequency", 0, 0, 1000);

    private transient int lastClientTick = Integer.MIN_VALUE;

    public ActionClip()
    {
        this.add(this.frequency);
    }

    public boolean isClient()
    {
        return false;
    }

    public final void applyClient(IEntity entity, Film film, Replay replay, int tick)
    {
        if (!this.enabled.get())
        {
            return;
        }

        int relative = tick - this.tick.get();
        int frequency = this.frequency.get();
        boolean fire = frequency == 0 ? relative == 0 : relative % frequency == 0;

        if (this.needsClientCheck())
        {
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
        else if (fire)
        {
            this.applyClientAction(entity, film, replay, tick);
        }
    }

    protected boolean needsClientCheck()
    {
        return true;
    }

    protected void applyClientAction(IEntity entity, Film film, Replay replay, int tick)
    {}

    public final void apply(EntityLivingBase actor, SuperFakePlayer player, Film film, Replay replay, int tick)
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

    public void applyAction(EntityLivingBase actor, SuperFakePlayer player, Film film, Replay replay, int tick)
    {}

    protected void applyPositionRotation(SuperFakePlayer player, Film film, Replay replay, int tick)
    {
        ReplayProperties props = replay.props;
        Point relative = film == null ? Point.ZERO : film.relativeCoordinates.get();

        player.setPosition(props.x.evaluateAt(tick) + relative.x, props.y.evaluateAt(tick) + relative.y, props.z.evaluateAt(tick) + relative.z);
        player.rotationYaw = props.headYaw.evaluateAt(tick).floatValue();
        player.setRotationYawHead(props.headYaw.evaluateAt(tick).floatValue());
        player.renderYawOffset = props.bodyYaw.evaluateAt(tick).floatValue();
        player.rotationPitch = props.pitch.evaluateAt(tick).floatValue();
        player.setHeldItem(EnumHand.MAIN_HAND, props.mainHand.evaluateAt(tick).copy());
        player.setHeldItem(EnumHand.OFF_HAND, props.offHand.evaluateAt(tick).copy());
    }
}