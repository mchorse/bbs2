package mchorse.bbs_mod.utils.keyframes;

import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.interps.Interpolation;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;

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

        return factory.copy(factory.interpolate(this.preA, this.a, this.b, this.postB, this.a.getInterpolation(), this.getInterpolationProgress()));
    }

    /**
     * Remap time by {@link Keyframe#getMotionShift()} without changing the value curve.
     * Adjacent splines share the time derivative at their common key, which preserves
     * an already smooth join.
     */
    public float getInterpolationProgress()
    {
        float progress = this.a.remapMotion(this.x);

        if (this.x <= 0F || this.x >= 1F || !isWarpedSpline(this.a) || !hasFullDuration(this.a, this.b))
        {
            return progress;
        }

        double midpoint = 0.5D + this.a.getActiveMotionShift();
        double startSlope = (1D - midpoint) / midpoint;
        double endSlope = midpoint / (1D - midpoint);
        double start = startSlope;
        double end = endSlope;

        if (this.preA != this.a && isWarpedSpline(this.preA) && hasFullDuration(this.preA, this.a))
        {
            double previousMidpoint = 0.5D + this.preA.getActiveMotionShift();

            start = Math.sqrt(startSlope * previousMidpoint / (1D - previousMidpoint));
        }

        if (this.postB != this.b && isWarpedSpline(this.b) && hasFullDuration(this.b, this.postB))
        {
            double nextMidpoint = 0.5D + this.b.getActiveMotionShift();

            end = Math.sqrt(endSlope * (1D - nextMidpoint) / nextMidpoint);
        }

        if (start == startSlope && end == endSlope)
        {
            return progress;
        }

        /* Two monotone rational quadratics keep f(midpoint) = 0.5 and meet with the
         * original warp's derivative at the handle. Positive derivatives keep time
         * moving forward even at extreme shifts. */
        double middleSlope = 1D / (4D * midpoint * (1D - midpoint));

        return this.x <= midpoint
            ? (float) remapHalf(this.x / midpoint, midpoint, start, middleSlope)
            : (float) (0.5D + remapHalf((this.x - midpoint) / (1D - midpoint), 1D - midpoint, middleSlope, end));
    }

    /**
     * Spline segments whose time can be warped. A segment without a shift has the
     * identity warp (midpoint 0.5), so its join with a shifted neighbor is smoothed too.
     */
    private static boolean isWarpedSpline(Keyframe<?> keyframe)
    {
        Interpolation interp = keyframe.getInterpolation();

        return keyframe.supportsMotionShift()
            && (interp.has(Interpolations.CUBIC) || interp.has(Interpolations.HERMITE)
            || interp.has(Interpolations.BSPLINE) || interp.has(Interpolations.AUTO)
            || interp.has(Interpolations.AUTO_CLAMPED));
    }

    private static boolean hasFullDuration(Keyframe<?> start, Keyframe<?> end)
    {
        float gap = end.getTick() - start.getTick();

        /* An explicit hold or a truncated transition has no smooth join */
        return gap > 0F && (start.getDuration() <= 0F || start.getDuration() == gap);
    }

    private static double remapHalf(double t, double width, double start, double end)
    {
        double secant = 0.5D / width;
        double product = t * (1D - t);

        return 0.5D * (secant * t * t + start * product) / (secant + (start + end - 2D * secant) * product);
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
