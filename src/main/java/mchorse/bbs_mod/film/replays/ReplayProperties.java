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
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import org.joml.Vector2d;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The replay's cluster of entity properties: position, velocity, rotation,
 * input sticks, state flags and equipment. Every property is a plain static
 * value by default; an embedded keyframe track can be attached to any of them
 * to animate it. Recording samples the entity into tracks (creating them as
 * needed), playback evaluates each property at a tick — track when animated,
 * static value otherwise.
 */
public class ReplayProperties extends ValueGroup
{
    public static final String GROUP_POSITION = "position";
    public static final String GROUP_ROTATION = "rotation";
    public static final String GROUP_LEFT_STICK = "lstick";
    public static final String GROUP_RIGHT_STICK = "rstick";
    public static final String GROUP_TRIGGERS = "triggers";
    public static final String GROUP_EXTRA1 = "extra1";
    public static final String GROUP_EXTRA2 = "extra2";
    public static final String GROUP_TRANSFORM = "transform";

    public static final List<String> CURATED_PROPERTIES = Arrays.asList("x", "y", "z", "pitch", "yaw", "headYaw", "bodyYaw", "sneaking", "sprinting", "item_main_hand", "item_off_hand", "item_head", "item_chest", "item_legs", "item_feet", "selected_slot", "stick_lx", "stick_ly", "stick_rx", "stick_ry", "trigger_l", "trigger_r", "extra1_x", "extra1_y", "extra2_x", "extra2_y", "grounded", "damage", "vX", "vY", "vZ");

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

    public final ValueDouble sneaking = new ValueDouble("sneaking", 0D);
    public final ValueDouble sprinting = new ValueDouble("sprinting", 0D);
    public final ValueDouble grounded = new ValueDouble("grounded", 0D);
    public final ValueDouble fall = new ValueDouble("fall", 0D);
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
        this.add(this.sneaking);
        this.add(this.sprinting);
        this.add(this.grounded);
        this.add(this.fall);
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
        this.record(tick, entity, groups, Film.getRelativeCoordinates(this));
    }

    /**
     * Record a frame of the entity's state at the given tick into keyframe
     * tracks, creating them as needed. World positions are stored relative to
     * the film's relative coordinates ({@code relative}); pass it explicitly
     * when these properties aren't attached to a film (recorder scratch).
     */
    public void record(int tick, IEntity entity, List<String> groups, Point relative)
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
            this.x.createTrack().insert(tick, entity.getX() - ox);
            this.y.createTrack().insert(tick, entity.getY() - oy);
            this.z.createTrack().insert(tick, entity.getZ() - oz);

            this.vX.createTrack().insert(tick, entity.getVelocity().x);
            this.vY.createTrack().insert(tick, entity.getVelocity().y);
            this.vZ.createTrack().insert(tick, entity.getVelocity().z);

            this.fall.createTrack().insert(tick, (double) entity.getFallDistance());
        }

        this.sneaking.createTrack().insert(tick, entity.isSneaking() ? 1D : 0D);
        this.sprinting.createTrack().insert(tick, entity.isSprinting() ? 1D : 0D);
        this.grounded.createTrack().insert(tick, entity.isOnGround() ? 1D : 0D);
        this.damage.createTrack().insert(tick, (double) entity.getHurtTimer());

        if (rotation)
        {
            this.yaw.createTrack().insert(tick, (double) entity.getYaw());
            this.pitch.createTrack().insert(tick, (double) entity.getPitch());
            this.headYaw.createTrack().insert(tick, (double) entity.getHeadYaw());
            this.bodyYaw.createTrack().insert(tick, (double) entity.getBodyYaw());
        }

        float[] sticks = entity.getExtraVariables();

        if (leftStick)
        {
            this.stickLeftX.createTrack().insert(tick, (double) sticks[0]);
            this.stickLeftY.createTrack().insert(tick, (double) sticks[1]);
        }

        if (rightStick)
        {
            this.stickRightX.createTrack().insert(tick, (double) sticks[2]);
            this.stickRightY.createTrack().insert(tick, (double) sticks[3]);
        }

        if (triggers)
        {
            this.triggerLeft.createTrack().insert(tick, (double) sticks[4]);
            this.triggerRight.createTrack().insert(tick, (double) sticks[5]);
        }

        if (extra1)
        {
            this.extra1X.createTrack().insert(tick, (double) sticks[6]);
            this.extra1Y.createTrack().insert(tick, (double) sticks[7]);
        }

        if (extra2)
        {
            this.extra2X.createTrack().insert(tick, (double) sticks[8]);
            this.extra2Y.createTrack().insert(tick, (double) sticks[9]);
        }

        if (empty)
        {
            this.mainHand.createTrack().insert(tick, entity.getEquipmentStack(EquipmentSlot.MAINHAND).copy());
            this.offHand.createTrack().insert(tick, entity.getEquipmentStack(EquipmentSlot.OFFHAND).copy());
            this.armorHead.createTrack().insert(tick, entity.getEquipmentStack(EquipmentSlot.HEAD).copy());
            this.armorChest.createTrack().insert(tick, entity.getEquipmentStack(EquipmentSlot.CHEST).copy());
            this.armorLegs.createTrack().insert(tick, entity.getEquipmentStack(EquipmentSlot.LEGS).copy());
            this.armorFeet.createTrack().insert(tick, entity.getEquipmentStack(EquipmentSlot.FEET).copy());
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
            entity.setVelocity(this.vX.evaluateAt(tick).floatValue(), this.vY.evaluateAt(tick).floatValue(), this.vZ.evaluateAt(tick).floatValue());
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
        }

        /* Motion and fall distance */
        entity.setSneaking(this.sneaking.evaluateAt(tick) != 0D);
        entity.setSprinting(this.sprinting.evaluateAt(tick) != 0D);
        entity.setOnGround(this.grounded.evaluateAt(tick) != 0D);
        entity.setHurtTimer(this.damage.evaluateAt(tick).intValue());

        float[] sticks = entity.getExtraVariables();

        if (leftStick)
        {
            sticks[0] = this.stickLeftX.evaluateAt(tick).floatValue();
            sticks[1] = this.stickLeftY.evaluateAt(tick).floatValue();
        }

        if (rightStick)
        {
            sticks[2] = this.stickRightX.evaluateAt(tick).floatValue();
            sticks[3] = this.stickRightY.evaluateAt(tick).floatValue();
        }

        if (triggers)
        {
            sticks[4] = this.triggerLeft.evaluateAt(tick).floatValue();
            sticks[5] = this.triggerRight.evaluateAt(tick).floatValue();
        }

        if (extra1)
        {
            sticks[6] = this.extra1X.evaluateAt(tick).floatValue();
            sticks[7] = this.extra1Y.evaluateAt(tick).floatValue();
        }

        if (extra2)
        {
            sticks[8] = this.extra2X.evaluateAt(tick).floatValue();
            sticks[9] = this.extra2Y.evaluateAt(tick).floatValue();
        }

        entity.setEquipmentStack(EquipmentSlot.MAINHAND, this.mainHand.evaluateAt(tick));
        entity.setEquipmentStack(EquipmentSlot.OFFHAND, this.offHand.evaluateAt(tick));
        entity.setEquipmentStack(EquipmentSlot.HEAD, this.armorHead.evaluateAt(tick));
        entity.setEquipmentStack(EquipmentSlot.CHEST, this.armorChest.evaluateAt(tick));
        entity.setEquipmentStack(EquipmentSlot.LEGS, this.armorLegs.evaluateAt(tick));
        entity.setEquipmentStack(EquipmentSlot.FEET, this.armorFeet.evaluateAt(tick));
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

        KeyframeChannel<Double> track = property.getTrack();

        return this.getPrev(track.findSegment(tick), track.interpolate(tick - 1), tick);
    }

    /**
     * Force teleportation for the previous keyframe being constant
     */
    private Vector2d getPrev(KeyframeSegment<Double> frame, double prev, int tick)
    {
        if (frame == null)
        {
            return new Vector2d(prev, prev);
        }

        IInterp interp = frame.a.getInterpolation().getInterp();
        Double interpolated = frame.createInterpolated();

        if (interp == Interpolations.CONST || interp == Interpolations.STEP)
        {
            if (interpolated != null)
            {
                prev = interpolated;
            }

            return new Vector2d(prev, prev);
        }

        if (frame.preA != frame.a && frame.a.getTick() == tick && (frame.preA.getInterpolation().getInterp() == Interpolations.CONST || frame.preA.getInterpolation().getInterp() == Interpolations.STEP))
        {
            if (interpolated != null)
            {
                prev = interpolated;
            }

            return new Vector2d(prev, prev);
        }

        return new Vector2d(interpolated == null ? prev : interpolated, prev);
    }
}
