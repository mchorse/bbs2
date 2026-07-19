package mchorse.bbs_mod.utils.presets.converters;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.states.StateProperties;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import mchorse.bbs_mod.utils.pose.Pose;
import mchorse.bbs_mod.utils.pose.PoseTransform;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Splits a whole-pose keyframe channel into one channel per bone.
 *
 * A model's pose used to be animated as a single track of whole {@link Pose}
 * values, so a keyframe preset saved back then holds one {@code [formPath/]pose}
 * entry of type {@code pose} whose every keyframe carries the entire skeleton.
 * Since the property tracks rewrite each bone animates on its own
 * {@code [formPath/]pose/<bone>} track of {@link PoseTransform} values, which is
 * what this converter fans those presets out into.
 *
 * The whole-pose entry is KEPT alongside the bone tracks rather than replaced:
 * forms that pose as a whole (mob forms, and animation states of any form) still
 * animate through exactly such a channel, so the data alone can't say which of
 * the two a preset was meant for. Offering both lets each land where it fits —
 * pasting matches tracks by their property path, and the one that doesn't apply
 * finds nothing to attach to.
 */
public class PoseKeyframesConverter implements IPresetConverter
{
    @Override
    public boolean isOld(MapType data)
    {
        for (String key : data.keys())
        {
            if (isPoseChannel(data.get(key)))
            {
                return true;
            }
        }

        return false;
    }

    @Override
    public MapType convert(MapType data)
    {
        MapType converted = new MapType();

        for (String key : data.keys())
        {
            BaseType value = data.get(key);

            converted.put(key, value);

            if (isPoseChannel(value))
            {
                convertChannel(key, value.asMap(), converted);
            }
        }

        return converted;
    }

    private static boolean isPoseChannel(BaseType value)
    {
        return value != null
            && value.isMap()
            && KeyframeFactories.FACTORIES.get(value.asMap().getString("type")) == KeyframeFactories.POSE;
    }

    /**
     * Fan the whole-pose channel out over every bone it touches.
     *
     * Each bone track gets a keyframe at every tick of the original channel: a
     * bone missing from a pose meant the default transform (both {@link Pose}
     * and {@link PoseTransform} drop defaults when serializing), and the
     * whole-pose interpolation filled those gaps with it. Keying only the ticks
     * where a bone was actually written would make a bone that first shows up
     * midway hold its value from the start instead of easing out of the default.
     */
    private static void convertChannel(String key, MapType data, MapType converted)
    {
        KeyframeChannel<Pose> channel = new KeyframeChannel<>(key, null);

        channel.fromData(data);

        String formPath = getFormPath(key);
        Set<String> bones = new LinkedHashSet<>();

        for (Keyframe<Pose> keyframe : channel.getKeyframes())
        {
            bones.addAll(keyframe.getValue().transforms.keySet());
        }

        for (String bone : bones)
        {
            String boneKey = StateProperties.toBoneKey(formPath, bone);
            KeyframeChannel<PoseTransform> boneChannel = new KeyframeChannel<>(boneKey, KeyframeFactories.POSE_TRANSFORM);

            for (Keyframe<Pose> keyframe : channel.getKeyframes())
            {
                PoseTransform transform = keyframe.getValue().transforms.get(bone);
                PoseTransform value = new PoseTransform();

                if (transform != null)
                {
                    value.copy(transform);
                }

                Keyframe<PoseTransform> boneKeyframe = new Keyframe<>(boneKey, KeyframeFactories.POSE_TRANSFORM, keyframe.getTick(), value);

                boneKeyframe.copyOverExtra(keyframe);
                boneChannel.add(boneKeyframe);
            }

            boneChannel.sort();
            converted.put(boneKey, boneChannel.toData());
        }
    }

    /**
     * The path of the form the pose belonged to, so the bone tracks land on it
     * rather than on the replay's root form. Whole-pose keys were {@code pose}
     * or {@code <formPath>/pose} (see {@link StateProperties#isWholePoseKey}).
     */
    private static String getFormPath(String key)
    {
        if (!StateProperties.isWholePoseKey(key))
        {
            return key;
        }

        int index = key.lastIndexOf(FormUtils.PATH_SEPARATOR);

        return index < 0 ? "" : key.substring(0, index);
    }
}
