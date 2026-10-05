package mchorse.bbs_mod.film.replays;

import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.mc.ValueItemStack;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.utils.interps.IInterp;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.KeyframeSegment;
import net.minecraft.inventory.EntityEquipmentSlot;
import org.joml.Vector2d;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class ReplayProperties extends ValueGroup
{
    public static final String GROUP_POSITION = "position";
    public static final String GROUP_ROTATION = "rotation";
    public static final String GROUP_LEFT_STICK = "lstick";
    public static final String GROUP_RIGHT_STICK = "rstick";
    public static final String GROUP_TRIGGERS = "triggers";
    public static final String GROUP_EXTRA1 = "extra1";
    public static final String GROUP_EXTRA2 = "extra2";

    public static final List<String> CURATED_PROPERTIES = Arrays.asList("x", "y", "z", "pitch", "yaw", "headYaw", "bodyYaw", "sneaking", "sprinting", "swimming", "riding", "flying", "fall_flying", "item_main_hand", "item_off_hand", "item_head", "item_chest", "item_legs", "item_feet", "selected_slot", "stick_lx", "stick_ly", "stick_rx", "stick_ry", "trigger_l", "trigger_r", "extra1_x", "extra1_y", "extra2_x", "extra2_y", "grounded", "damage", "vX", "vY", "vZ");

    public final ValueDouble x = new ValueDouble("x", 0D);
    public final ValueDouble y = new ValueDouble("y", 0D);
    public final ValueDouble z = new ValueDouble("z", 0D);

    public final ValueDouble vX = new ValueDouble("vX", 0D);
    public final ValueDouble vY = new ValueDouble("vY", 0D);
    public final ValueDouble vZ = new ValueDouble("vZ", 0D);

    public final ValueDouble yaw = new ValueDouble("yaw", 0D);
    public final ValueDouble pitch = new ValueDouble("pitch", 0D);
    public final ValueDouble headYaw = new ValueDouble("headYaw", 0D);
    public final ValueDouble bodyYaw = new ValueDouble("bodyYaw", 0D);
    public final ValueDouble vehicleBodyYaw = new ValueDouble("vehicle_body_yaw", 0D);

    public final ValueDouble sneaking = new ValueDouble("sneaking", 0D);
    public final ValueDouble sprinting = new ValueDouble("sprinting", 0D);
    public final ValueDouble swimming = new ValueDouble("swimming", 0D);
    public final ValueDouble riding = new ValueDouble("riding", 0D);
    public final ValueDouble livingVehicle = new ValueDouble("living_vehicle", 0D);
    public final ValueDouble flying = new ValueDouble("flying", 0D);
    public final ValueDouble fallFlying = new ValueDouble("fall_flying", 0D);
    public final ValueDouble grounded = new ValueDouble("grounded", 0D);
    public final ValueDouble fall = new ValueDouble("fall", 0D);
    public final ValueDouble roll = new ValueDouble("roll", 0D);
    public final ValueDouble damage = new ValueDouble("damage", 0D);

    public final ValueDouble stickLeftX = new ValueDouble("stick_lx", 0D);
    public final ValueDouble stickLeftY = new ValueDouble("stick_ly", 0D);
    public final ValueDouble stickRightX = new ValueDouble("stick_rx", 0D);
    public final ValueDouble stickRightY = new ValueDouble("stick_ry", 0D);
    public final ValueDouble triggerLeft = new ValueDouble("trigger_l", 0D);
    public final ValueDouble triggerRight = new ValueDouble("trigger_r", 0D);

    /* Miscellaneous animatable properties */
    public final ValueDouble extra1X = new ValueDouble("extra1_x", 0D);
    public final ValueDouble extra1Y = new ValueDouble("extra1_y", 0D);
    public final ValueDouble extra2X = new ValueDouble("extra2_x", 0D);
    public final ValueDouble extra2Y = new ValueDouble("extra2_y", 0D);

    public final ValueItemStack mainHand = new ValueItemStack("item_main_hand");
    public final ValueItemStack offHand = new ValueItemStack("item_off_hand");
    public final ValueItemStack armorHead = new ValueItemStack("item_head");
    public final ValueItemStack armorChest = new ValueItemStack("item_chest");
    public final ValueItemStack armorLegs = new ValueItemStack("item_legs");
    public final ValueItemStack armorFeet = new ValueItemStack("item_feet");
    public final ValueInt selectedSlot = new ValueInt("selected_slot", 0);

    public ReplayProperties(String id)
    {
        super(id);

        this.add(this.x);
        this.add(this.y);
        this.add(this.z);
        this.add(this.vX);
        this.add(this.vY);
        this.add(this.vZ);
        this.add(this.yaw);
        this.add(this.pitch);
        this.add(this.headYaw);
        this.add(this.bodyYaw);
        this.add(this.vehicleBodyYaw);
        this.add(this.sneaking);
        this.add(this.sprinting);
        this.add(this.swimming);
        this.add(this.riding);
        this.add(this.livingVehicle);
        this.add(this.flying);
        this.add(this.fallFlying);
        this.add(this.grounded);
        this.add(this.fall);
        this.add(this.roll);
        this.add(this.damage);
        this.add(this.stickLeftX);
        this.add(this.stickLeftY);
        this.add(this.stickRightX);
        this.add(this.stickRightY);
        this.add(this.triggerLeft);
        this.add(this.triggerRight);
        this.add(this.extra1X);
        this.add(this.extra1Y);
        this.add(this.extra2X);
        this.add(this.extra2Y);

        this.add(this.mainHand);
        this.add(this.offHand);
        this.add(this.armorHead);
        this.add(this.armorChest);
        this.add(this.armorLegs);
        this.add(this.armorFeet);
        this.add(this.selectedSlot);
    }

    public List<BaseKeyframeFactoryValue<?>> getProperties()
    {
        List<BaseKeyframeFactoryValue<?>> properties = new ArrayList<>();

        for (BaseValue baseValue : this.getAll())
        {
            if (baseValue instanceof BaseKeyframeFactoryValue<?> property)
            {
                properties.add(property);
            }
        }

        return properties;
    }

    /**
     * Collect the attached keyframe tracks of all animatable properties.
     */
    public List<KeyframeChannel<?>> getTracks()
    {
        List<KeyframeChannel<?>> tracks = new ArrayList<>();

        for (BaseKeyframeFactoryValue<?> property : this.getProperties())
        {
            if (property.hasTrack())
            {
                tracks.add(property.getTrack());
            }
        }

        return tracks;
    }

    public void shift(float tick)
    {
        for (KeyframeChannel<?> track : this.getTracks())
        {
            for (Keyframe<?> keyframe : track.getKeyframes())
            {
                keyframe.setTick(keyframe.getTick() + tick);
            }
        }
    }

    /**
     * Copy over another properties' tracks into this one starting at given tick
     * (i.e. merge freshly recorded tracks over the existing animation).
     */
    public void copyOver(ReplayProperties properties, int tick)
    {
        for (BaseKeyframeFactoryValue<?> property : this.getProperties())
        {
            BaseValue other = properties.get(property.getId());

            if (other instanceof BaseKeyframeFactoryValue<?> otherProperty && otherProperty.hasTrack())
            {
                property.createTrack().copyOver(otherProperty.getTrack(), tick);
            }
        }
    }

    public void record(int tick, IEntity entity, List<String> groups)
    {
        this.record(tick, entity, groups, Film.getRelativeCoordinates(this), false);
    }

    public void record(int tick, IEntity entity, List<String> groups, boolean setStatic)
    {
        this.record(tick, entity, groups, Film.getRelativeCoordinates(this), setStatic);
    }

    public void record(int tick, IEntity entity, List<String> groups, Point relative)
    {
        this.record(tick, entity, groups, relative, false);
    }

    /**
     * Write a numeric value into a property: as a keyframe at {@code tick} (creating the track when
     * needed, overriding an existing keyframe there), or - when {@code setStatic} - as the property's
     * plain static value. The static path lets control-mode edits overwrite a property without
     * animating it; keyframes are for auto-key mode.
     */
    private static void put(ValueDouble value, int tick, double v, boolean setStatic)
    {
        if (setStatic)
        {
            value.set(v);
        }
        else
        {
            value.createTrack().insert(tick, v);
        }
    }

    /**
     * Record a frame of the entity's state at the given tick into keyframe
     * tracks, creating them as needed. World positions are stored relative to
     * the film's relative coordinates ({@code relative}); pass it explicitly
     * when these properties aren't attached to a film (recorder scratch).
     *
     * <p>When {@code setStatic} is set, the numeric properties are written as plain static values
     * instead of keyframes (control mode with auto-key off).</p>
     */
    public void record(int tick, IEntity entity, List<String> groups, Point relative, boolean setStatic)
    {
        double ox = relative.x;
        double oy = relative.y;
        double oz = relative.z;
        boolean empty = groups == null || groups.isEmpty();
        boolean position = empty || groups.contains(GROUP_POSITION);
        boolean rotation = empty || groups.contains(GROUP_ROTATION);
        boolean leftStick = empty || groups.contains(GROUP_LEFT_STICK);
        boolean rightStick = empty || groups.contains(GROUP_RIGHT_STICK);
        boolean triggers = empty || groups.contains(GROUP_TRIGGERS);
        boolean extra1 = empty || groups.contains(GROUP_EXTRA1);
        boolean extra2 = empty || groups.contains(GROUP_EXTRA2);

        /* Position and rotation */
        if (position)
        {
            put(this.x, tick, entity.getX() - ox, setStatic);
            put(this.y, tick, entity.getY() - oy, setStatic);
            put(this.z, tick, entity.getZ() - oz, setStatic);

            put(this.vX, tick, entity.getVelocity().x, setStatic);
            put(this.vY, tick, entity.getVelocity().y, setStatic);
            put(this.vZ, tick, entity.getVelocity().z, setStatic);

            put(this.fall, tick, (double) entity.getFallDistance(), setStatic);
        }

        put(this.sneaking, tick, entity.isSneaking() ? 1D : 0D, setStatic);
        put(this.sprinting, tick, entity.isSprinting() ? 1D : 0D, setStatic);
        put(this.swimming, tick, entity.isSwimming() ? 1D : 0D, setStatic);
        put(this.riding, tick, entity.isRiding() ? 1D : 0D, setStatic);
        put(this.livingVehicle, tick, entity.hasLivingVehicle() ? 1D : 0D, setStatic);
        put(this.flying, tick, entity.isFlying() ? 1D : 0D, setStatic);
        put(this.fallFlying, tick, entity.isFallFlying() ? 1D : 0D, setStatic);
        put(this.grounded, tick, entity.isOnGround() ? 1D : 0D, setStatic);
        put(this.roll, tick, (double) entity.getRoll(), setStatic);
        put(this.damage, tick, (double) entity.getHurtTimer(), setStatic);

        if (rotation)
        {
            put(this.yaw, tick, (double) entity.getYaw(), setStatic);
            put(this.pitch, tick, (double) entity.getPitch(), setStatic);
            put(this.headYaw, tick, (double) entity.getHeadYaw(), setStatic);
            put(this.bodyYaw, tick, (double) entity.getBodyYaw(), setStatic);
            put(this.vehicleBodyYaw, tick, (double) entity.getVehicleBodyYaw(), setStatic);
        }

        float[] sticks = entity.getExtraVariables();

        if (leftStick)
        {
            put(this.stickLeftX, tick, (double) sticks[0], setStatic);
            put(this.stickLeftY, tick, (double) sticks[1], setStatic);
        }

        if (rightStick)
        {
            put(this.stickRightX, tick, (double) sticks[2], setStatic);
            put(this.stickRightY, tick, (double) sticks[3], setStatic);
        }

        if (triggers)
        {
            put(this.triggerLeft, tick, (double) sticks[4], setStatic);
            put(this.triggerRight, tick, (double) sticks[5], setStatic);
        }

        if (extra1)
        {
            put(this.extra1X, tick, (double) sticks[6], setStatic);
            put(this.extra1Y, tick, (double) sticks[7], setStatic);
        }

        if (extra2)
        {
            put(this.extra2X, tick, (double) sticks[8], setStatic);
            put(this.extra2Y, tick, (double) sticks[9], setStatic);
        }

        if (empty)
        {
            this.mainHand.createTrack().insert(tick, entity.getEquipmentStack(EntityEquipmentSlot.MAINHAND).copy());
            this.offHand.createTrack().insert(tick, entity.getEquipmentStack(EntityEquipmentSlot.OFFHAND).copy());
            this.armorHead.createTrack().insert(tick, entity.getEquipmentStack(EntityEquipmentSlot.HEAD).copy());
            this.armorChest.createTrack().insert(tick, entity.getEquipmentStack(EntityEquipmentSlot.CHEST).copy());
            this.armorLegs.createTrack().insert(tick, entity.getEquipmentStack(EntityEquipmentSlot.LEGS).copy());
            this.armorFeet.createTrack().insert(tick, entity.getEquipmentStack(EntityEquipmentSlot.FEET).copy());
            this.selectedSlot.createTrack().insert(tick, entity.getSelectedSlot());
        }
    }

    public void apply(int tick, IEntity entity)
    {
        this.apply(tick, entity, null);
    }

    public void apply(int tick, IEntity entity, List<String> groups)
    {
        this.apply(tick, entity, groups, Film.getRelativeCoordinates(this));
    }

    /**
     * Apply a frame at given tick on the given entity: animated properties
     * evaluate their tracks, static ones just supply their value. Stored
     * positions are relative to the film's relative coordinates
     * ({@code relative}), which get added back here.
     */
    public void apply(int tick, IEntity entity, List<String> groups, Point relative)
    {
        double ox = relative.x;
        double oy = relative.y;
        double oz = relative.z;
        boolean empty = groups == null || groups.isEmpty();
        boolean position = empty || !groups.contains(GROUP_POSITION);
        boolean rotation = empty || !groups.contains(GROUP_ROTATION);
        boolean leftStick = empty || !groups.contains(GROUP_LEFT_STICK);
        boolean rightStick = empty || !groups.contains(GROUP_RIGHT_STICK);
        boolean triggers = empty || !groups.contains(GROUP_TRIGGERS);
        boolean extra1 = empty || !groups.contains(GROUP_EXTRA1);
        boolean extra2 = empty || !groups.contains(GROUP_EXTRA2);

        if (position)
        {
            Vector2d vx = this.evaluatePrev(this.vX, tick);
            Vector2d vy = this.evaluatePrev(this.vY, tick);
            Vector2d vz = this.evaluatePrev(this.vZ, tick);

            entity.setVelocity((float) vx.x, (float) vy.x, (float) vz.x);
            entity.setPrevVelocity((float) vx.y, (float) vy.y, (float) vz.y);
            entity.setFallDistance(this.fall.evaluateAt(tick).floatValue());

            Vector2d xx = this.evaluatePrev(this.x, tick);
            Vector2d yy = this.evaluatePrev(this.y, tick);
            Vector2d zz = this.evaluatePrev(this.z, tick);

            entity.setPosition(xx.x + ox, yy.x + oy, zz.x + oz);
            entity.setPrevX(xx.y + ox);
            entity.setPrevY(yy.y + oy);
            entity.setPrevZ(zz.y + oz);
        }

        if (rotation)
        {
            Vector2d yyaw = this.evaluatePrev(this.yaw, tick);
            Vector2d ppitch = this.evaluatePrev(this.pitch, tick);
            Vector2d hheadYaw = this.evaluatePrev(this.headYaw, tick);
            Vector2d bbodyYaw = this.evaluatePrev(this.bodyYaw, tick);

            entity.setYaw((float) yyaw.x);
            entity.setPitch((float) ppitch.x);
            entity.setHeadYaw((float) hheadYaw.x);
            entity.setBodyYaw((float) bbodyYaw.x);

            entity.setPrevYaw((float) yyaw.y);
            entity.setPrevPitch((float) ppitch.y);
            entity.setPrevHeadYaw((float) hheadYaw.y);
            entity.setPrevBodyYaw((float) bbodyYaw.y);

            Vector2d vbodyYaw = this.evaluatePrev(this.vehicleBodyYaw, tick);

            entity.setVehicleBodyYaw((float) vbodyYaw.x);
            entity.setPrevVehicleBodyYaw((float) vbodyYaw.y);
        }

        /* Motion and fall distance */
        entity.setSneaking(this.sneaking.evaluateAt(tick) != 0D);
        entity.setSprinting(this.sprinting.evaluateAt(tick) != 0D);
        entity.setSwimming(this.swimming.evaluateAt(tick) != 0D);
        entity.setRiding(this.riding.evaluateAt(tick) != 0D);
        entity.setLivingVehicle(this.livingVehicle.evaluateAt(tick) != 0D);
        entity.setFlying(this.flying.evaluateAt(tick) != 0D);
        entity.setFallFlying(this.fallFlying.evaluateAt(tick) != 0D);
        entity.setOnGround(this.grounded.evaluateAt(tick) != 0D);

        int roll = this.roll.evaluateAt(tick).intValue();

        if (entity.isFallFlying() && !this.roll.isAnimated() && roll <= 0)
        {
            roll = 100;
        }

        entity.setRoll(roll);
        entity.setHurtTimer(this.damage.evaluateAt(tick).intValue());
        float[] sticks = entity.getExtraVariables();
        float[] prev = entity.getPrevExtraVariables();

        if (leftStick)
        {
            this.applyExtra(sticks, prev, 0, this.stickLeftX, this.stickLeftY, tick);
        }

        if (rightStick)
        {
            this.applyExtra(sticks, prev, 2, this.stickRightX, this.stickRightY, tick);
        }

        if (triggers)
        {
            this.applyExtra(sticks, prev, 4, this.triggerLeft, this.triggerRight, tick);
        }

        if (extra1)
        {
            this.applyExtra(sticks, prev, 6, this.extra1X, this.extra1Y, tick);
        }

        if (extra2)
        {
            this.applyExtra(sticks, prev, 8, this.extra2X, this.extra2Y, tick);
        }

        entity.setEquipmentStack(EntityEquipmentSlot.MAINHAND, this.mainHand.evaluateAt(tick));
        entity.setEquipmentStack(EntityEquipmentSlot.OFFHAND, this.offHand.evaluateAt(tick));
        entity.setEquipmentStack(EntityEquipmentSlot.HEAD, this.armorHead.evaluateAt(tick));
        entity.setEquipmentStack(EntityEquipmentSlot.CHEST, this.armorChest.evaluateAt(tick));
        entity.setEquipmentStack(EntityEquipmentSlot.LEGS, this.armorLegs.evaluateAt(tick));
        entity.setEquipmentStack(EntityEquipmentSlot.FEET, this.armorFeet.evaluateAt(tick));
    }

    /**
     * Fill one X/Y pair of the entity's extra variables at {@code index}, current frame and
     * previous alike, so the renderer's interpolation between them lands on the real value.
     */
    private void applyExtra(float[] sticks, float[] prev, int index, ValueDouble x, ValueDouble y, int tick)
    {
        Vector2d xx = this.evaluatePrev(x, tick);
        Vector2d yy = this.evaluatePrev(y, tick);

        sticks[index] = (float) xx.x;
        sticks[index + 1] = (float) yy.x;
        prev[index] = (float) xx.y;
        prev[index + 1] = (float) yy.y;
    }

    /**
     * Evaluate a property's current and previous frame values (x = current,
     * y = previous). Static properties yield the same value for both, so they
     * never smear; animated ones reproduce the constant-interpolation forced
     * teleport of the old keyframe channels.
     */
    private Vector2d evaluatePrev(ValueDouble property, int tick)
    {
        if (!property.isAnimated())
        {
            double value = property.get();

            return new Vector2d(value, value);
        }

        return this.getPrev(property.getTrack(), tick);
    }

    /**
     * Force teleportation for the previous keyframe being constant
     */
    private Vector2d getPrev(KeyframeChannel<Double> channel, int tick)
    {
        double value = channel.interpolate(tick);
        double prev = channel.interpolate(tick - 1);
        KeyframeSection section = KeyframeLoop.findSection(channel, tick);
        float sourceTick = tick;

        if (section != null)
        {
            float start = section.getStart();
            float duration = section.getDuration();

            if (duration > 0F)
            {
                float local = tick - start;
                int loopIndex = (int) Math.floor(local / duration);

                loopIndex = Math.max(0, Math.min(section.getRepeats() - 1, loopIndex));
                sourceTick = start + (local - loopIndex * duration);
            }
        }

        KeyframeSegment<Double> frame = channel.findSegment(sourceTick);

        if (frame == null)
        {
            return new Vector2d(value, prev);
        }

        IInterp interp = frame.a.getInterpolation().getInterp();

        if (interp == Interpolations.CONST || interp == Interpolations.STEP)
        {
            return new Vector2d(value, value);
        }

        if (frame.preA != frame.a && frame.a.getTick() == sourceTick && (frame.preA.getInterpolation().getInterp() == Interpolations.CONST || frame.preA.getInterpolation().getInterp() == Interpolations.STEP))
        {
            return new Vector2d(value, value);
        }

        return new Vector2d(value, prev);
    }

    /**
     * Untracked properties still at their default value carry no information,
     * so they are trimmed from the serialized form (see {@link #fromData}'s
     * reset for the reading side of this contract).
     */
    @Override
    protected boolean canPersist(BaseValue value)
    {
        if (value instanceof BaseKeyframeFactoryValue<?> property && !property.isAnimated())
        {
            return !this.isDefault(property);
        }

        return super.canPersist(value);
    }

    private <T> boolean isDefault(BaseKeyframeFactoryValue<T> property)
    {
        return property.getFactory().compare(property.getOriginalValue(), property.getDefaultValue());
    }

    /**
     * Absent keys mean "default value, no track": reset every property first so
     * re-reading data into a live instance (sync, undo) doesn't keep stale
     * values for the leaves the serialized form trimmed out.
     */
    @Override
    public void fromData(BaseType data)
    {
        for (BaseKeyframeFactoryValue<?> property : this.getProperties())
        {
            property.resetToDefault();
        }

        super.fromData(data);
    }
}
