package mchorse.bbs_mod.ui.utils.pose;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.cubic.model.config.ValueBoneConfigs;

/**
 * Decides whether the editors hide a model's factory-disabled bones from selection. Models flag some
 * bones as hidden (eyes, helper bones), which suits most users, but the global
 * {@link BBSSettings#poseShowDisabledBones} setting lets power users override that and pick any bone.
 *
 * <p>The decision lives here, in the UI layer, on purpose: the model only carries the hidden flag
 * per bone — it stays unaware of the user's global preference (no coupling to model code).
 */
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
