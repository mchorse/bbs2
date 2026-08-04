package mchorse.bbs_mod.camera.values;

import mchorse.bbs_mod.camera.clips.misc.CurveClip;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValueColor;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.utils.colors.Color;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ValueCurves extends ValueGroup
{
    public ValueCurves(String id)
    {
        super(id);
    }

    public ValueDouble addCurve(String id, double defaultValue)
    {
        ValueDouble curve = new ValueDouble(id, defaultValue);

        this.preNotify();
        this.add(curve);
        this.postNotify();

        return curve;
    }

    public ValueColor addColorCurve(String id, Color defaultColor)
    {
        ValueColor curve = new ValueColor(id, defaultColor);

        this.preNotify();
        this.add(curve);
        this.postNotify();

        return curve;
    }

    public void removeCurve(BaseValue curve)
    {
        if (curve != null && this.get(curve.getId()) == curve)
        {
            this.preNotify();
            this.remove(curve);
            this.postNotify();
        }
    }

    public List<BaseKeyframeFactoryValue<?>> getAllCurves()
    {
        List<BaseKeyframeFactoryValue<?>> out = new ArrayList<>();

        for (BaseValue value : this.getAll())
        {
            if (value instanceof BaseKeyframeFactoryValue<?> curve)
            {
                out.add(curve);
            }
        }

        out.sort((a, b) -> a.getId().compareToIgnoreCase(b.getId()));

        return out;
    }

    @Override
    public void fromData(BaseType data)
    {
        Set<String> incoming = new HashSet<>();

        if (data.isMap())
        {
            MapType map = data.asMap();

            for (String key : map.keys())
            {
                incoming.add(key);

                if (this.get(key) == null)
                {
                    if (CurveClip.isColorChannelId(key))
                    {
                        this.add(new ValueColor(key, Color.white()));
                    }
                    else
                    {
                        this.add(new ValueDouble(key, 0D));
                    }
                }
            }
        }

        for (BaseValue existing : new ArrayList<>(this.getAll()))
        {
            if (!incoming.contains(existing.getId()))
            {
                this.remove(existing);
            }
        }

        super.fromData(data);
    }
}
