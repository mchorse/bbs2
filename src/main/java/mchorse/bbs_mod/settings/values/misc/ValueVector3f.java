package mchorse.bbs_mod.settings.values.misc;

import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import org.joml.Vector3f;

/**
 * A 3-component vector value flattened into three independent numeric tracks
 * (x, y, z). Each axis keyframes on its own and edits with the standard
 * single-value graph; the {@link Vector3f} accessors keep call sites reading and
 * writing the value as a single vector.
 */
public class ValueVector3f extends ValueGroup
{
    public final ValueFloat x;
    public final ValueFloat y;
    public final ValueFloat z;

    /* Shared scratch assembled on demand — read it right away, don't store it */
    private final Vector3f vector = new Vector3f();

    public ValueVector3f(String id, Vector3f value)
    {
        super(id);

        this.x = new ValueFloat("x", value.x);
        this.y = new ValueFloat("y", value.y);
        this.z = new ValueFloat("z", value.z);

        this.add(this.x);
        this.add(this.y);
        this.add(this.z);
    }

    public Vector3f get()
    {
        return this.vector.set(this.x.get(), this.y.get(), this.z.get());
    }

    public Vector3f evaluateAt(float tick)
    {
        return this.vector.set(this.x.evaluateAt(tick), this.y.evaluateAt(tick), this.z.evaluateAt(tick));
    }

    public void set(Vector3f value)
    {
        this.x.set(value.x);
        this.y.set(value.y);
        this.z.set(value.z);
    }

    /**
     * Reset every axis to its default. Owners whose serialized form omits
     * default-valued keys call this before re-reading data so an absent vector
     * resets instead of keeping stale component values.
     */
    public void resetToDefault()
    {
        this.x.resetToDefault();
        this.y.resetToDefault();
        this.z.resetToDefault();
    }
}
