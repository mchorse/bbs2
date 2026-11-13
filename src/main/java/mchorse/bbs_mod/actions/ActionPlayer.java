package mchorse.bbs_mod.actions;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.entity.ActorEntity;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.morphing.Morph;
import mchorse.bbs_mod.network.ServerNetwork;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.DataPath;
import mchorse.bbs_mod.utils.MathUtils;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.MoverType;
import net.minecraft.item.ItemStack;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.WorldServer;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ActionPlayer
{
    private static final int REFRESH_DELAY_MS = 100;

    public Film film;
    public int tick;
    public boolean playing = true;
    public int countdown;
    public int exception;
    public PlayerType type;

    public boolean syncing;
    private boolean requestRefresh;
    private long refreshAt;

    private EntityPlayerMP serverPlayer;
    private WorldServer world;
    private int duration;

    private Map<String, EntityLivingBase> actors = new HashMap<>();

    private List<ItemStack> cachedInventory = new ArrayList<>();
    private Form cachedForm;

    private float cacheHp;
    private int cacheHunger;
    private int cacheXpLevel;
    private float cacheXpProgress;

    public static void applyFilmPlayerSettingsTo(EntityPlayerMP player, float hp, float hunger, int xpLevel, float xpProgress)
    {
        player.setHealth(hp);
        player.getFoodStats().setFoodLevel((int) hunger);
        player.experienceLevel = xpLevel;
        player.experience = xpProgress;
    }

    public ActionPlayer(EntityPlayerMP serverPlayer, WorldServer world, Film film, int tick, int countdown, int exception, PlayerType type)
    {
        this.world = world;
        this.film = film;
        this.tick = tick;
        this.countdown = countdown;
        this.exception = exception;
        this.type = type;

        this.serverPlayer = serverPlayer;
        this.duration = film.camera.calculateDuration();

        this.updateReplayEntities();

        Replay fpReplay = film.getFirstPersonReplay();

        if (this.type == PlayerType.NORMAL && this.serverPlayer != null && fpReplay != null)
        {
            for (int i = 0; i < this.serverPlayer.inventory.getSizeInventory(); i++)
            {
                this.cachedInventory.add(serverPlayer.inventory.getStackInSlot(i).copy());
                this.serverPlayer.inventory.setInventorySlotContents(i, CollectionUtils.getSafe(this.film.inventory.getStacks(), i, ItemStack.EMPTY));
            }

            Morph morph = Morph.getMorph(this.serverPlayer);

            if (morph != null)
            {
                this.cachedForm = FormUtils.copy(morph.getForm());
            }

            ServerNetwork.sendMorphToTracked(this.serverPlayer, fpReplay.form.get());

            this.cacheHp = this.serverPlayer.getHealth();
            this.cacheHunger = this.serverPlayer.getFoodStats().getFoodLevel();
            this.cacheXpLevel = this.serverPlayer.experienceLevel;
            this.cacheXpProgress = this.serverPlayer.experience;

            applyFilmPlayerSettingsTo(this.serverPlayer, this.film.hp.get(), this.film.hunger.get(), this.film.xpLevel.get(), this.film.xpProgress.get());
        }
    }

    public void updateReplayEntities()
    {
        for (EntityLivingBase entity : this.actors.values())
        {
            if (!(entity instanceof EntityPlayer))
            {
                entity.setDead();
            }
        }

        this.actors.clear();

        List<Replay> list = this.film.replays.getList();

        for (int i = 0; i < list.size(); i++)
        {
            Replay replay = list.get(i);
            boolean isActor = replay.actor.get() || replay.fp.get();

            if (i == this.exception || !isActor || !replay.enabled.get())
            {
                continue;
            }

            if (replay.fp.get() && this.serverPlayer != null)
            {
                if (this.type == PlayerType.NORMAL)
                {
                    this.actors.put(replay.getId(), this.serverPlayer);
                }
            }
            else
            {
                ActorEntity actor = new ActorEntity(this.world);

                actor.setForm(FormUtils.copy(replay.form.get()));

                this.apply(actor, replay, this.tick, false);
                this.actors.put(replay.getId(), actor);
                this.world.spawnEntity(actor);
            }
        }

        for (EntityPlayerMP player : this.world.getPlayers(EntityPlayerMP.class, (player) -> true))
        {
            ServerNetwork.sendActors(player, this.film.getId(), this.actors);
        }
    }

    public WorldServer getWorld()
    {
        return this.world;
    }

    public boolean isPlayedBy(EntityPlayerMP player)
    {
        return this.serverPlayer != null && player != null && this.serverPlayer.getUniqueID().equals(player.getUniqueID());
    }

    public void apply(EntityLivingBase actor, Replay replay, float tick, boolean ticking)
    {
        boolean enabled = replay.isEnabled(tick);

        if (actor instanceof ActorEntity)
        {
            actor.setInvisible(!enabled);
        }

        if (!enabled)
        {
            actor.setVelocity(0D, 0D, 0D);

            return;
        }

        tick = replay.getTick(tick);

        Point relative = this.film.relativeCoordinates.get();
        double x = replay.props.x.evaluateAt(tick) + relative.x;
        double y = replay.props.y.evaluateAt(tick) + relative.y;
        double z = replay.props.z.evaluateAt(tick) + relative.z;
        float yawHead = replay.props.headYaw.evaluateAt(tick).floatValue();
        float yawBody = replay.props.bodyYaw.evaluateAt(tick).floatValue();
        float pitch = replay.props.pitch.evaluateAt(tick).floatValue();

        Vec3d pos = actor.getPositionVector();

        if (ticking)
        {
            actor.move(MoverType.SELF, x - pos.x, y - pos.y, z - pos.z);
        }

        actor.setPosition(x, y, z);
        actor.rotationYaw = yawHead;
        actor.setRotationYawHead(yawHead);
        actor.rotationPitch = pitch;
        actor.renderYawOffset = yawBody;
        actor.setSneaking(replay.props.sneaking.evaluateAt(tick) > 0);
        actor.onGround = replay.props.grounded.evaluateAt(tick) > 0;
        actor.setItemStackToSlot(EntityEquipmentSlot.OFFHAND, replay.props.offHand.evaluateAt(tick));
        actor.setItemStackToSlot(EntityEquipmentSlot.HEAD, replay.props.armorHead.evaluateAt(tick));
        actor.setItemStackToSlot(EntityEquipmentSlot.CHEST, replay.props.armorChest.evaluateAt(tick));
        actor.setItemStackToSlot(EntityEquipmentSlot.LEGS, replay.props.armorLegs.evaluateAt(tick));
        actor.setItemStackToSlot(EntityEquipmentSlot.FEET, replay.props.armorFeet.evaluateAt(tick));

        if (actor instanceof EntityPlayerMP player)
        {
            int selectedSlot = player.inventory.currentItem;
            int slot = MathUtils.clamp(replay.props.selectedSlot.evaluateAt(tick), 0, 8);

            if (selectedSlot != slot)
            {
                ServerNetwork.sendSelectedSlot(player, slot);
            }

            actor.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, replay.props.mainHand.evaluateAt(tick));
        }
        else
        {
            actor.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, replay.props.mainHand.evaluateAt(tick));
        }

        double vx = x - (replay.props.x.evaluateAt(tick - 1) + relative.x);
        double vy = y - (replay.props.y.evaluateAt(tick - 1) + relative.y);
        double vz = z - (replay.props.z.evaluateAt(tick - 1) + relative.z);

        if (vy == 0D)
        {
            vy = -0.0784;
        }

        actor.setVelocity(vx, vy, vz);

        actor.fallDistance = replay.props.fall.evaluateAt(tick).floatValue();
    }

    public boolean tick()
    {
        if (this.countdown > 0)
        {
            this.countdown -= 1;

            return false;
        }

        boolean refreshed = false;

        if (this.refreshAt != 0)
        {
            if (System.currentTimeMillis() < this.refreshAt)
            {
                for (Map.Entry<String, EntityLivingBase> entry : this.actors.entrySet())
                {
                    Replay replay = (Replay) this.film.replays.get(entry.getKey());

                    if (replay != null)
                    {
                        this.apply(entry.getValue(), replay, this.tick, true);
                    }
                }

                return false;
            }

            this.refreshAt = 0;
            this.refresh();
            refreshed = true;
        }

        for (Map.Entry<String, EntityLivingBase> entry : this.actors.entrySet())
        {
            Replay replay = (Replay) this.film.replays.get(entry.getKey());

            if (replay != null)
            {
                this.apply(entry.getValue(), replay, this.tick, true);
            }
        }

        if (!this.playing)
        {
            return false;
        }

        if (!refreshed && this.tick >= 0)
        {
            this.applyAction();
        }

        this.tick += 1;

        return !this.syncing && this.tick >= this.duration;
    }

    private void applyAction()
    {
        SuperFakePlayer fakePlayer = SuperFakePlayer.get(this.world);
        List<Replay> list = this.film.replays.getList();

        for (int i = 0; i < list.size(); i++)
        {
            if (i == this.exception)
            {
                continue;
            }

            Replay replay = list.get(i);

            if (!replay.isEnabled(this.tick))
            {
                continue;
            }

            EntityLivingBase actor = this.actors.get(replay.getId());

            replay.applyActions(actor, fakePlayer, this.film, this.tick);
        }
    }

    public void syncData(DataPath key, BaseType data)
    {
        BaseValue baseValue = this.film.findRecursively(key);

        if (baseValue != null)
        {
            this.requestRefresh = false;

            baseValue.fromData(data);

            if (baseValue == this.film || baseValue.getId().equals("actor") || baseValue.getId().equals("enabled") || baseValue.getId().equals("replays"))
            {
                this.updateReplayEntities();
            }
        }
        else if (!this.requestRefresh && this.serverPlayer != null)
        {
            this.requestRefresh = true;

            ServerNetwork.requestFilmResync(this.serverPlayer, this.film.getId());
        }
    }

    public void goTo(int tick)
    {
        this.goTo(this.tick, tick);
    }

    public void goTo(int from, int tick)
    {
        if (this.type != PlayerType.RECORDING && (tick < from || this.refreshAt != 0))
        {
            /* Delay restart so timeline scrub does not rebuild every tick. */
            this.refreshAt = System.currentTimeMillis() + REFRESH_DELAY_MS;
            this.tick = tick;

            for (Map.Entry<String, EntityLivingBase> entry : this.actors.entrySet())
            {
                Replay replay = (Replay) this.film.replays.get(entry.getKey());

                if (replay != null)
                {
                    this.apply(entry.getValue(), replay, this.tick, false);
                }
            }

            return;
        }

        for (Map.Entry<String, EntityLivingBase> entry : this.actors.entrySet())
        {
            Replay replay = (Replay) this.film.replays.get(entry.getKey());

            if (replay != null)
            {
                this.apply(entry.getValue(), replay, this.tick, false);
            }
        }

        if (from != tick)
        {
            this.tick = from;

            while (this.tick != tick)
            {
                this.tick += 1;

                this.applyAction();
            }
        }
    }

    private void refresh()
    {
        BBSMod.getActions().restoreDamage(this.world);
        this.updateReplayEntities();

        int t = this.tick;

        this.tick = 0;

        if (t != 0)
        {
            this.goTo(0, t);
        }
    }

    public void stop()
    {
        for (EntityLivingBase value : this.actors.values())
        {
            if (!(value instanceof EntityPlayer))
            {
                value.setDead();
            }
        }

        /* Every end of playback comes through here. A second release does nothing */
        BBSMod.getActions().stopDamage(this.world, this);

        if (this.type == PlayerType.NORMAL && this.serverPlayer != null && this.film.getFirstPersonReplay() != null)
        {
            for (int i = 0; i < this.serverPlayer.inventory.getSizeInventory(); i++)
            {
                this.serverPlayer.inventory.setInventorySlotContents(i, this.cachedInventory.get(i));
            }

            ServerNetwork.sendMorphToTracked(this.serverPlayer, this.cachedForm);

            this.serverPlayer.setHealth(this.cacheHp);
            this.serverPlayer.getFoodStats().setFoodLevel(this.cacheHunger);
            this.serverPlayer.experience = this.cacheXpProgress;
            this.serverPlayer.experienceLevel = this.cacheXpLevel;
        }
    }

    public void toggle()
    {
        this.playing = !this.playing;
    }
}
