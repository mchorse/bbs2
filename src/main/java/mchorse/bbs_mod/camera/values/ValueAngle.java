package mchorse.bbs_mod.camera.values;

import mchorse.bbs_mod.camera.data.Angle;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

public class ValueAngle extends BaseKeyframeFactoryValue<Angle>
{
    public ValueAngle(String id, Angle angle)
    {
        super(id, KeyframeFactories.ANGLE, angle);
    }

    @Override
    public void set(Angle value, int flag)
    {
        this.preNotify();
        this.value.set(value);
        this.postNotify();
    }

    @Override
    protected void readValueData(BaseType data)
    {
        /* Mutate in place so external references to the angle stay valid */
        if (data.isMap())
        {
            this.value.fromData(data.asMap());
        }
    }
}
