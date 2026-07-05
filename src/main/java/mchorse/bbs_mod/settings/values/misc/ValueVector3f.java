package mchorse.bbs_mod.settings.values.misc;

import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import mchorse.bbs_mod.utils.keyframes.factories.Vector3fKeyframeFactory;
import org.joml.Vector3f;

public class ValueVector3f extends BaseKeyframeFactoryValue<Vector3f>
{
    public ValueVector3f(String id, Vector3f value)
    {
        this(id, value, KeyframeFactories.VECTOR3F);
    }

    public ValueVector3f(String id, Vector3f value, Vector3fKeyframeFactory factory)
    {
        super(id, factory, value);
    }
}