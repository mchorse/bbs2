package mchorse.bbs_mod.settings.values.misc;

import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import org.joml.Vector4f;

/**
 * A 4-component vector value flattened into four independent numeric tracks
 * (x, y, z, w). Each axis keyframes on its own and edits with the standard
 * single-value graph; the {@link Vector4f} accessors keep call sites reading and
 * writing the value as a single vector.
 */
public class ValueVector4f extends ValueGroup
{
    public final ValueFloat x;
    public final ValueFloat y;
    public final ValueFloat z;
    public final ValueFloat w;

    /* Shared scratch assembled on demand — read it right away, don't store it */
    private final Vector4f vector = new Vector4f();

    public ValueVector4f(String id, Vector4f value)
    {
        super(id);

        this.x = new ValueFloat("x", value.x);
        this.y = new ValueFloat("y", value.y);
        this.z = new ValueFloat("z", value.z);
        this.w = new ValueFloat("w", value.w);

        this.add(this.x);
        this.add(this.y);
        this.add(this.z);
        this.add(this.w);
    }

    public Vector4f get()
    {
        return this.vector.set(this.x.get(), this.y.get(), this.z.get(), this.w.get());
    }

    public Vector4f evaluateAt(float tick)
    {
        return this.vector.set(this.x.evaluateAt(tick), this.y.evaluateAt(tick), this.z.evaluateAt(tick), this.w.evaluateAt(tick));
    }

    public void set(Vector4f value)
    {
        this.x.set(value.x);
        this.y.set(value.y);
        this.z.set(value.z);
        this.w.set(value.w);
    }
}
