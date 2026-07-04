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

/**
 * A dynamic cluster of animatable curve properties for the {@link CurveClip}.
 * Each curve is a track-capable leaf keyed by its curve id — {@link ValueDouble}
 * for the numeric shader/world curves, {@link ValueColor} for the color ones —
 * so they evaluate and surface in the shared dope sheet like every other
 * property track. The user adds and removes curves on the fly, hence the
 * data-driven {@link #fromData(BaseType)} that rebuilds the right leaf type per
 * stored key.
 */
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

    /** Every curve leaf (numeric and color alike), sorted by id for stable display. */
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

    /**
     * Reconcile against the stored curves rather than rebuilding from scratch:
     * existing leaves keep their identity (so the UI's field bindings and the
     * evaluator's runtime values survive a full re-read/resync), missing keys are
     * created with the right leaf type, and dropped keys are removed. Their values
     * and tracks are then loaded in place by {@code super.fromData}.
     */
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
