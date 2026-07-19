package mchorse.bbs_mod.utils.keyframes.factories;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.utils.interps.IInterp;
import mchorse.bbs_mod.utils.keyframes.Keyframe;

import java.util.List;
import java.util.Objects;

public interface IKeyframeFactory <T>
{
    public T fromData(BaseType data);

    public BaseType toData(T value);

    public T createEmpty();

    /**
     * Post-process a channel's keyframes right after they deserialized (sorted,
     * values final). A single value parses in isolation, so factories whose
     * legacy data migrates lossily against neighbors (the euler branch choice of
     * an r2 fold) restore cross-keyframe continuity here.
     */
    public default void postProcessLoaded(List<Keyframe<T>> keyframes)
    {}

    public default boolean compare(Object a, Object b)
    {
        return Objects.equals(a, b);
    }

    public T copy(T value);

    /**
     * Whether values of this type can be folded additively, i.e. serve as a film
     * animation layer's offset. Non-additive types (links, anchors, items, ...)
     * are left to the base layer. Additive-capable factories override this.
     */
    public default boolean additive()
    {
        return false;
    }

    /**
     * Fold an additive {@code delta} (an offset value) onto {@code base}, scaled
     * by {@code weight}. The default leaves the base untouched; additive-capable
     * factories override it. May mutate and return {@code base}.
     */
    public default T add(T base, T delta, float weight)
    {
        return base;
    }

    public default T interpolate(Keyframe<T> preA, Keyframe<T> a, Keyframe<T> b, Keyframe<T> postB, IInterp interpolation, float x)
    {
        return this.interpolate(preA.getValue(), a.getValue(), b.getValue(), postB.getValue(), interpolation, x);
    }

    public T interpolate(T preA, T a, T b, T postB, IInterp interpolation, float x);

    public default double getY(T value)
    {
        return 0D;
    }

    public default Object yToValue(double y)
    {
        return y;
    }
}