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

public class PoseKeyframesConverter implements IPresetConverter
{
    private static boolean isPoseChannel(BaseType value)
    {
        return value != null
                && value.isMap()
                && KeyframeFactories.FACTORIES.get(value.asMap().getString("type")) == KeyframeFactories.POSE;
    }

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

    private static String getFormPath(String key)
    {
        if (!StateProperties.isWholePoseKey(key))
        {
            return key;
        }

        int index = key.lastIndexOf(FormUtils.PATH_SEPARATOR);

        return index < 0 ? "" : key.substring(0, index);
    }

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
}
