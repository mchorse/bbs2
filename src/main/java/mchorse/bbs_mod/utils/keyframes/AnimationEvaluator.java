package mchorse.bbs_mod.utils.keyframes;

import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.base.BaseValueGroup;

/**
 * Drives animated properties of a value subtree. Walks the tree, and for every
 * factory leaf with a non-empty embedded track writes the track's interpolated
 * value at the given tick as the leaf's runtime value; leaves that are no
 * longer animated get their stale runtime value cleared, so repeated
 * evaluation is self-healing and needs no external bookkeeping.
 */
public class AnimationEvaluator
{
    public static void evaluate(BaseValue root, float tick)
    {
        if (root instanceof BaseKeyframeFactoryValue<?> leaf)
        {
            evaluateLeaf(leaf, tick);
        }
        else if (root instanceof BaseValueGroup group)
        {
            /* Keyframes inside channels aren't animatable properties themselves */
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

    private static <T> void evaluateLeaf(BaseKeyframeFactoryValue<T> leaf, float tick)
    {
        if (leaf.isAnimated())
        {
            T value = leaf.getTrack().interpolate(tick, leaf.getOriginalValue());

            /* Factories may interpolate into a shared buffer, so store a copy */
            leaf.setRuntimeValue(leaf.getFactory().copy(value));
        }
        else if (leaf.getRuntimeValue() != null)
        {
            leaf.setRuntimeValue(null);
        }
    }
}
