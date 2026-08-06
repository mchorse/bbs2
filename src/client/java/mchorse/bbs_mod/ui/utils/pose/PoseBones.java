package mchorse.bbs_mod.ui.utils.pose;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.cubic.model.config.ValueBoneConfigs;
public class PoseBones
{
    private PoseBones()
    {}

    /** Whether {@code bone} should be hidden from selection: the model hides it and the override is off. */
    public static boolean isHidden(ValueBoneConfigs bones, String bone)
    {
        return bones != null
            && !BBSSettings.poseShowDisabledBones.get()
            && bones.isHidden(bone);
    }
}
