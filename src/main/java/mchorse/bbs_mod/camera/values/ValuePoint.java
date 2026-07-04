package mchorse.bbs_mod.camera.values;

import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

public class ValuePoint extends BaseKeyframeFactoryValue<Point>
{
    public ValuePoint(String id, Point point)
    {
        super(id, KeyframeFactories.POINT, point);
    }

    @Override
    public void set(Point value, int flag)
    {
        this.preNotify();
        this.value.set(value);
        this.postNotify();
    }

    @Override
    protected void readValueData(BaseType data)
    {
        /* Mutate in place so external references to the point stay valid */
        if (data.isMap())
        {
            this.value.fromData(data.asMap());
        }
    }
}
