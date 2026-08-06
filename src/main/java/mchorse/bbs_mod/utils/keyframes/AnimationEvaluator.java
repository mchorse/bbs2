package mchorse.bbs_mod.utils.keyframes;

import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.base.BaseValueGroup;

import java.util.ArrayList;
import java.util.List;

public class AnimationEvaluator
{
    public static List<BaseKeyframeFactoryValue<?>> collectTracked(BaseValue root)
    {
        List<BaseKeyframeFactoryValue<?>> list = new ArrayList<>();

        collectTracked(root, list);

        return list;
    }

    private static void collectTracked(BaseValue root, List<BaseKeyframeFactoryValue<?>> out)
    {
        if (root instanceof BaseKeyframeFactoryValue<?> v)
        {
            if (v.hasTrack())
            {
                out.add(v);
            }
        }
        else if (root instanceof BaseValueGroup group && !(root instanceof KeyframeChannel))
        {
            for (BaseValue child : group.getAll())
            {
                collectTracked(child, out);
            }
        }
    }

    public static void evaluate(BaseValue root, float tick)
    {
        if (root instanceof BaseKeyframeFactoryValue<?> leaf)
        {
            evaluateValue(leaf, tick);
        }
        else if (root instanceof BaseValueGroup group)
        {
            if (root instanceof KeyframeChannel)
            {
                return;
            }

            for (BaseValue child : group.getAll())
            {
                evaluate(child, tick);
            }
        }
    }

    private static <T> void evaluateValue(BaseKeyframeFactoryValue<T> v, float tick)
    {
        if (v.isAnimated())
        {
            T value = v.getTrack().interpolate(tick, v.getOriginalValue());

            v.setRuntimeValue(v.getFactory().copy(value));
        }
        else if (v.getRuntimeValue() != null)
        {
            v.setRuntimeValue(null);
        }
    }
}
