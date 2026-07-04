package mchorse.bbs_mod.settings.values.core;

import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import mchorse.bbs_mod.utils.pose.PoseTransform;

/**
 * A single bone's pose transform property. Lives as a child of
 * {@link ValuePoseTree} keyed by the bone's name, and being a keyframe factory
 * leaf it can host its own embedded animation track.
 */
public class ValuePoseTransform extends BaseKeyframeFactoryValue<PoseTransform>
{
    public ValuePoseTransform(String id)
    {
        super(id, KeyframeFactories.POSE_TRANSFORM, new PoseTransform());
    }
}
