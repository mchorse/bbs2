package mchorse.bbs_mod.utils.keyframes.factories;

import mchorse.bbs_mod.utils.keyframes.Keyframe;

public interface IKeyframeFlippable<T>
{
    public void flip(Keyframe<T> keyframe);
}
