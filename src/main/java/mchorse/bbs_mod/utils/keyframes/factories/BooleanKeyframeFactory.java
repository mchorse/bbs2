package mchorse.bbs_mod.utils.keyframes.factories;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ByteType;
import mchorse.bbs_mod.utils.interps.IInterp;
import mchorse.bbs_mod.utils.keyframes.Keyframe;

public class BooleanKeyframeFactory implements IKeyframeFactory<Boolean>, IKeyframeFlippable<Boolean>
{
    @Override
    public Boolean fromData(BaseType data)
    {
        return data.isNumeric() && data.asNumeric().boolValue();
    }

    @Override
    public BaseType toData(Boolean value)
    {
        return new ByteType(value);
    }

    @Override
    public Boolean createEmpty()
    {
        return false;
    }

    @Override
    public Boolean copy(Boolean value)
    {
        return value;
    }

    @Override
    public void flip(Keyframe<Boolean> keyframe)
    {
        keyframe.setValue(!keyframe.getValue());
    }

    @Override
    public Boolean interpolate(Boolean preA, Boolean a, Boolean b, Boolean postB, IInterp interpolation, float x)
    {
        return a;
    }
}