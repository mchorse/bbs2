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
     * Used to process loaded keyframes to restore euler XYZ continuity after
     * reading transforms that still have second rotation
     */
    public default void processKeyframes(List<Keyframe<T>> keyframes)
    {}

    public default boolean compare(Object a, Object b)
    {
        return Objects.equals(a, b);
    }

    public T copy(T value);

    public default boolean isAdditive()
    {
        return false;
    }

    public default T add(T base, T delta, float weight)
    {
        return base;
    }

    public default T blend(T base, T value, float weight)
    {
        return base;
    }

    /** The delta that {@link #add} at full weight turns {@code base} into {@code value} with. */
    public default T difference(T value, T base)
    {
        return this.copy(value);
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