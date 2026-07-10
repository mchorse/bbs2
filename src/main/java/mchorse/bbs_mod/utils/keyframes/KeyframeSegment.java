package mchorse.bbs_mod.utils.keyframes;

import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;

/**
 * Keyframe segment.
 *
 * This structure contains all the necessary data to create an interpolated
 * value.
 */
public class KeyframeSegment <T>
{
    public Keyframe<T> a;
    public Keyframe<T> b;

    public Keyframe<T> preA;
    public Keyframe<T> postB;
    public float duration;
    public float offset;
    public float x;

    public KeyframeSegment()
    {}

    /**
     * Point this segment at four consecutive keyframes: {@code a} and {@code b}
     * are the pair being interpolated, {@code preA}/{@code postB} their outer
     * neighbours (read by the cubic easings). A {@code null} neighbour clamps to
     * the segment's own end, matching how interpolation degrades at the channel's
     * boundaries. Callers already know the indices, so the neighbours are passed
     * in directly rather than scanned for here.
     */
    public void set(Keyframe<T> preA, Keyframe<T> a, Keyframe<T> b, Keyframe<T> postB)
    {
        this.a = a;
        this.b = b;
        this.preA = preA == null ? a : preA;
        this.postB = postB == null ? b : postB;
    }

    public void setup(float ticks)
    {
        float forcedDuration = this.a.getDuration();

        this.duration = forcedDuration > 0 ? forcedDuration : this.b.getTick() - this.a.getTick();
        this.offset = ticks - this.a.getTick();
        this.x = MathUtils.clamp(this.duration == 0 ? 0F : this.offset / this.duration, 0F, 1F);
    }

    public T createInterpolated()
    {
        IKeyframeFactory<T> factory = this.a.getFactory();

        if (this.isSame())
        {
            return factory.copy(this.a.getValue());
        }

        return factory.copy(factory.interpolate(this.preA, this.a, this.b, this.postB, this.a.getInterpolation(), this.x));
    }

    public boolean isSame()
    {
        return this.a == this.b;
    }

    public Keyframe<T> getClosest()
    {
        return this.x > 0.5F ? this.b : this.a;
    }
}