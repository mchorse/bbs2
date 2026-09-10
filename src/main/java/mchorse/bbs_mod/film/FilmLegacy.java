package mchorse.bbs_mod.film;

import mchorse.bbs_mod.camera.clips.misc.FilterClip;
import mchorse.bbs_mod.camera.clips.overwrite.MovementClip;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.interps.IInterp;
import mchorse.bbs_mod.utils.interps.Interpolation;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.joml.Matrices;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import mchorse.bbs_mod.utils.presets.converters.PoseKeyframesConverter;
import net.minecraft.item.ItemStack;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Reads BBS FS films into the current format: replay channels become
 * property tracks, and idle/path/dolly/keyframe camera clips become movement clips.
 */
public class FilmLegacy
{
    private static final String KEYFRAMES = "keyframes";
    private static final String PROPERTIES = "properties";
    private static final String PROPS = "props";
    private static final String ANIMATION = "animation";
    private static final String HOTBAR_PREFIX = "item_slot_";
    private static final int HOTBAR_SIZE = 9;
    private static final String MOVEMENT_TYPE = Link.bbs("movement").toString();

    public static void migrateClips(BaseType data)
    {
        if (!data.isMap())
        {
            return;
        }

        ListType camera = data.asMap().getList("camera");

        for (int i = 0; i < camera.size(); i++)
        {
            BaseType type = camera.get(i);

            if (!type.isMap())
            {
                continue;
            }

            MapType converted = convertCameraClip(type.asMap());

            if (converted != null)
            {
                camera.elements.set(i, converted);
            }
        }
    }

    public static void migrate(Film film, BaseType data)
    {
        if (!data.isMap())
        {
            return;
        }

        MapType map = data.asMap();

        if (map.getInt("bbs_format", 0) > 0)
        {
            return;
        }

        ListType replaysData = map.getList("replays");
        List<Replay> replays = film.replays.getList();

        for (int i = 0; i < replays.size() && i < replaysData.size(); i++)
        {
            migrateReplay(replays.get(i), replaysData.get(i));
        }
    }

    public static void migratePostProcessing(Film film, BaseType data)
    {
        if (!BaseType.isMap(data) || !data.asMap().has("post_processing"))
        {
            return;
        }

        MapType processing = data.asMap().getMap("post_processing");

        if (processing.getList("filters").isEmpty())
        {
            return;
        }

        FilterClip clip = new FilterClip();

        clip.filters.fromData(processing.get("filters"));
        clip.enabled.set(processing.getBool("enabled", true));
        clip.duration.set(Math.max(film.camera.calculateDuration(), 1));
        clip.layer.set(film.camera.findFreeLayer(clip));
        film.camera.addClip(clip);
    }

    private static void migrateReplay(Replay replay, BaseType replayData)
    {
        if (replayData == null || !replayData.isMap())
        {
            return;
        }

        MapType map = replayData.asMap();

        if (map.has(KEYFRAMES) && !map.has(PROPS))
        {
            migrateKeyframes(replay, map.getMap(KEYFRAMES));
        }

        if (map.has(PROPERTIES) && !map.has(ANIMATION))
        {
            migrateProperties(replay, map.getMap(PROPERTIES));
        }
    }

    private static void migrateKeyframes(Replay replay, MapType keyframes)
    {
        for (String key : keyframes.keys())
        {
            if (key.startsWith(HOTBAR_PREFIX))
            {
                continue;
            }

            BaseType channelData = keyframes.get(key);

            if (channelData == null || !channelData.isMap() || channelData.asMap().isEmpty())
            {
                continue;
            }

            if (replay.props.get(key) instanceof BaseKeyframeFactoryValue<?> property)
            {
                property.createTrack().fromData(channelData);

                if (!property.isAnimated())
                {
                    property.removeTrack();
                }
            }
        }

        if (!replay.props.mainHand.isAnimated())
        {
            migrateHotbar(replay, keyframes);
        }
    }

    /**
     * BBS FS stored nine hotbar cells plus the selected slot. This format only
     * has the main hand, so the walk rebuilds what the hand held each tick.
     */
    private static void migrateHotbar(Replay replay, MapType keyframes)
    {
        List<KeyframeChannel<ItemStack>> slots = new ArrayList<>(HOTBAR_SIZE);
        boolean any = false;

        for (int i = 0; i < HOTBAR_SIZE; i++)
        {
            String key = HOTBAR_PREFIX + i;

            if (!keyframes.has(key))
            {
                slots.add(null);
                continue;
            }

            KeyframeChannel<ItemStack> slot = new KeyframeChannel<>(key, KeyframeFactories.ITEM_STACK);

            slot.fromData(keyframes.get(key));

            if (slot.isEmpty())
            {
                slots.add(null);
            }
            else
            {
                slots.add(slot);
                any = true;
            }
        }

        if (!any)
        {
            return;
        }

        KeyframeChannel<ItemStack> hand = replay.props.mainHand.createTrack();
        ItemStack previous = null;
        int last = lastTick(slots, replay.props.selectedSlot.getTrack());

        for (int tick = 0; tick <= last; tick++)
        {
            int slot = MathUtils.clamp(replay.props.selectedSlot.evaluateAt(tick), 0, HOTBAR_SIZE - 1);
            KeyframeChannel<ItemStack> channel = slots.get(slot);
            ItemStack stack = channel == null ? ItemStack.EMPTY : channel.interpolate(tick, ItemStack.EMPTY);

            if (previous == null || !ItemStack.areEqual(previous, stack))
            {
                hand.insert(tick, stack.copy());
                previous = stack;
            }
        }

        if (!replay.props.mainHand.isAnimated())
        {
            replay.props.mainHand.removeTrack();
        }
    }

    private static int lastTick(List<KeyframeChannel<ItemStack>> slots, KeyframeChannel<Integer> selectedSlot)
    {
        int last = 0;

        for (KeyframeChannel<ItemStack> slot : slots)
        {
            last = Math.max(last, lastTick(slot));
        }

        last = Math.max(last, lastTick(selectedSlot));

        return last;
    }

    private static int lastTick(KeyframeChannel<?> channel)
    {
        int last = 0;

        if (channel == null)
        {
            return last;
        }

        for (Keyframe<?> keyframe : channel.getKeyframes())
        {
            last = Math.max(last, (int) Math.ceil(keyframe.getTick()));
        }

        return last;
    }

    private static void migrateProperties(Replay replay, MapType properties)
    {
        PoseKeyframesConverter converter = new PoseKeyframesConverter();
        MapType data = properties;

        if (converter.isOld(properties))
        {
            MapType converted = converter.convert(properties);
            MapType withoutPose = new MapType();

            for (String key : converted.keys())
            {
                BaseType value = converted.get(key);

                if (!isPoseChannel(value))
                {
                    withoutPose.put(key, value);
                }
            }

            data = withoutPose;
        }

        replay.animation.fromData(data);
    }

    private static boolean isPoseChannel(BaseType value)
    {
        return value != null
            && value.isMap()
            && KeyframeFactories.FACTORIES.get(value.asMap().getString("type")) == KeyframeFactories.POSE;
    }

    private static MapType convertCameraClip(MapType map)
    {
        String kind = clipKind(map.getString("type"));
        MovementClip clip = new MovementClip();

        copyClipBasics(clip, map);

        if (kind.equals("idle"))
        {
            convertIdle(clip, map);
        }
        else if (kind.equals("dolly"))
        {
            convertDolly(clip, map);
        }
        else if (kind.equals("path"))
        {
            convertPath(clip, map);
        }
        else if (kind.equals("keyframe"))
        {
            convertKeyframe(clip, map);
        }
        else
        {
            return null;
        }

        MapType data = clip.toData().asMap();

        data.putString("type", MOVEMENT_TYPE);

        return data;
    }

    private static String clipKind(String type)
    {
        int colon = type.lastIndexOf(':');

        return colon < 0 ? type : type.substring(colon + 1);
    }

    private static void copyClipBasics(MovementClip clip, MapType map)
    {
        copyChild(clip.enabled, map, "enabled");
        copyChild(clip.title, map, "title");
        copyChild(clip.layer, map, "layer");
        copyChild(clip.tick, map, "tick");
        copyChild(clip.duration, map, "duration");
        copyChild(clip.envelope, map, "envelope");
    }

    private static void copyChild(BaseValue value, MapType map, String key)
    {
        if (map.has(key))
        {
            value.fromData(map.get(key));
        }
    }

    private static void convertIdle(MovementClip clip, MapType map)
    {
        clip.set(readPosition(map));
    }

    private static void convertDolly(MovementClip clip, MapType map)
    {
        Position start = readPosition(map);

        clip.set(start);

        Interpolation interp = readInterp(map, "interp", Interpolations.LINEAR);
        float distance = map.getFloat("distance");

        if (interp.getInterp() == Interpolations.LINEAR)
        {
            clip.dolly.set(distance);

            return;
        }

        float yaw = map.getFloat("yaw");
        float pitch = map.getFloat("pitch");
        Vector3f look = Matrices.rotation(MathUtils.toRad(pitch), MathUtils.toRad(180F - yaw)).normalize().mul(distance);
        int duration = clip.duration.get();

        insertDouble(clip.x, 0, start.point.x, interp);
        insertDouble(clip.y, 0, start.point.y, interp);
        insertDouble(clip.z, 0, start.point.z, interp);
        insertDouble(clip.yaw, 0, start.angle.yaw, interp);
        insertDouble(clip.pitch, 0, start.angle.pitch, interp);
        insertDouble(clip.roll, 0, start.angle.roll, interp);
        insertDouble(clip.fov, 0, start.angle.fov, interp);

        insertDouble(clip.x, duration, start.point.x + look.x, null);
        insertDouble(clip.y, duration, start.point.y + look.y, null);
        insertDouble(clip.z, duration, start.point.z + look.z, null);
        insertDouble(clip.yaw, duration, start.angle.yaw, null);
        insertDouble(clip.pitch, duration, start.angle.pitch, null);
        insertDouble(clip.roll, duration, start.angle.roll, null);
        insertDouble(clip.fov, duration, start.angle.fov, null);
    }

    private static void convertPath(MovementClip clip, MapType map)
    {
        List<Position> points = readPositions(map.getList("points"));

        if (points.isEmpty())
        {
            return;
        }

        Interpolation pointInterp = readInterp(map, "interpPoint", Interpolations.HERMITE);
        Interpolation angleInterp = readInterp(map, "interpAngle", Interpolations.HERMITE);
        int duration = clip.duration.get();
        int count = points.size();

        for (int i = 0; i < count; i++)
        {
            float tick = count == 1 ? 0 : Math.round(i / (count - 1F) * duration);
            Position point = points.get(i);

            insertDouble(clip.x, tick, point.point.x, pointInterp);
            insertDouble(clip.y, tick, point.point.y, pointInterp);
            insertDouble(clip.z, tick, point.point.z, pointInterp);
            insertDouble(clip.yaw, tick, point.angle.yaw, angleInterp);
            insertDouble(clip.pitch, tick, point.angle.pitch, angleInterp);
            insertDouble(clip.roll, tick, point.angle.roll, angleInterp);
            insertDouble(clip.fov, tick, point.angle.fov, angleInterp);
        }
    }

    private static void convertKeyframe(MovementClip clip, MapType map)
    {
        copyDoubleChannel(clip.x, map, "x");
        copyDoubleChannel(clip.y, map, "y");
        copyDoubleChannel(clip.z, map, "z");
        copyDoubleChannel(clip.yaw, map, "yaw");
        copyDoubleChannel(clip.pitch, map, "pitch");
        copyDoubleChannel(clip.roll, map, "roll");
        copyDoubleChannel(clip.fov, map, "fov");
        copyDistanceChannel(clip.distance, map);
    }

    private static Position readPosition(MapType map)
    {
        Position position = new Position();

        if (map.has("position") && map.get("position").isMap())
        {
            position.fromData(map.getMap("position"));
        }

        return position;
    }

    private static List<Position> readPositions(ListType list)
    {
        List<Position> positions = new ArrayList<>();

        for (BaseType type : list)
        {
            if (!type.isMap())
            {
                continue;
            }

            Position position = new Position();

            position.fromData(type.asMap());
            positions.add(position);
        }

        return positions;
    }

    private static Interpolation readInterp(MapType map, String key, IInterp fallback)
    {
        Interpolation interpolation = new Interpolation(key, Interpolations.MAP, fallback);

        if (map.has(key))
        {
            interpolation.fromData(map.get(key));
        }

        return interpolation;
    }

    private static void insertDouble(ValueDouble property, float tick, double value, Interpolation interp)
    {
        KeyframeChannel<Double> track = property.createTrack();
        int index = track.insert(tick, value);

        if (interp != null)
        {
            track.get(index).getInterpolation().copy(interp);
        }
    }

    private static void copyDoubleChannel(ValueDouble property, MapType map, String key)
    {
        BaseType data = map.get(key);

        if (data == null || !data.isMap() || data.asMap().isEmpty())
        {
            return;
        }

        property.createTrack().fromData(data);

        if (!property.isAnimated())
        {
            property.removeTrack();
        }
    }

    private static void copyDistanceChannel(ValueFloat property, MapType map)
    {
        BaseType data = map.get("distance");

        if (data == null || !data.isMap() || data.asMap().isEmpty())
        {
            return;
        }

        KeyframeChannel<Double> source = new KeyframeChannel<>("distance", KeyframeFactories.DOUBLE);

        source.fromData(data);

        if (source.isEmpty())
        {
            return;
        }

        KeyframeChannel<Float> track = property.createTrack();

        for (Keyframe<Double> keyframe : source.getKeyframes())
        {
            Keyframe<Float> copy = new Keyframe<>(keyframe.getId(), KeyframeFactories.FLOAT, keyframe.getTick(), keyframe.getValue().floatValue());

            copy.copyOverExtra(keyframe);
            track.add(copy);
        }

        track.sort();
    }
}
