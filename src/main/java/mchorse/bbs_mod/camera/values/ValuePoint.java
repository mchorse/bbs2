package mchorse.bbs_mod.camera.values;

import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;

/**
 * A 3D point value flattened into three independent numeric tracks (x, y, z).
 *
 * Each axis keyframes on its own and shows up as its own dope-sheet track,
 * edited with the standard single-value graph — there is no compound point
 * keyframe channel (nor its bespoke editor) anymore. The {@link Point} accessors
 * keep call sites reading and writing the value as a single vector.
 */
public class ValuePoint extends ValueGroup
{
    public final ValueDouble x;
    public final ValueDouble y;
    public final ValueDouble z;

    /* Shared scratch assembled on demand — read it right away, don't store it */
    private final Point point = new Point(0, 0, 0);

    public ValuePoint(String id, Point value)
    {
        super(id);

        this.x = new ValueDouble("x", value.x);
        this.y = new ValueDouble("y", value.y);
        this.z = new ValueDouble("z", value.z);

        this.add(this.x);
        this.add(this.y);
        this.add(this.z);
    }

    /**
     * The point assembled from the current component values (already sampled by
     * the animation evaluator when the axes are animated).
     */
    public Point get()
    {
        this.point.set(this.x.get(), this.y.get(), this.z.get());

        return this.point;
    }

    /**
     * The point assembled from the components sampled at the given tick.
     */
    public Point evaluateAt(float tick)
    {
        this.point.set(this.x.evaluateAt(tick), this.y.evaluateAt(tick), this.z.evaluateAt(tick));

        return this.point;
    }

    public void set(Point value)
    {
        this.set(value.x, value.y, value.z);
    }

    public void set(double x, double y, double z)
    {
        this.x.set(x);
        this.y.set(y);
        this.z.set(z);
    }
}
