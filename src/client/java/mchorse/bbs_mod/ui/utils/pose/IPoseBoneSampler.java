package mchorse.bbs_mod.ui.utils.pose;

import mchorse.bbs_mod.utils.pose.Transform;
import org.joml.Matrix4f;

import java.util.function.Supplier;

public interface IPoseBoneSampler
{
    /** Live sampler of the bone's absolute matrix while {@code live} holds its in-progress edit, or null. */
    Supplier<Matrix4f> sampler(String bone, Transform live);
}
