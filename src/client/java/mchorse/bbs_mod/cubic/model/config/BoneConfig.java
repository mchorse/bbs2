package mchorse.bbs_mod.cubic.model.config;

import mchorse.bbs_mod.cubic.ik.ModelIKPhantoms;
import mchorse.bbs_mod.data.IDataSerializable;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;

/**
 * Everything a model's {@code config.json} says about one bone: whether the
 * editors hide it from selection, whether it is a phantom selection proxy (and
 * in which color), which bone a click on it selects instead, and which bone is
 * its mirrored counterpart.
 *
 * <p>These properties used to live in four parallel bone-keyed collections at
 * the top of the config ({@code disabledBones}, {@code phantom_groups},
 * {@code picking_overrides}, {@code flipped_parts}), which is neither what the
 * data is nor how it is authored — one record per bone is. {@link ValueBoneConfigs}
 * still reads the old shape.</p>
 */
public class BoneConfig implements IDataSerializable
{
    /** The phantom overlay color a bone gets when the author never picked one (the IK overlay's controller green). */
    public static final int DEFAULT_PHANTOM_COLOR = ModelIKPhantoms.defaultColor();

    /** Hidden from the editors' bone lists (eyes, armor helpers and other bones no one poses by hand). */
    public boolean hidden;

    /**
     * A selection proxy: its geometry renders — as solid unlit {@link #phantomColor} —
     * and is clickable only while the IK debug view is on, and is hidden from every
     * normal render. Pair with {@link #picking} to route the click to the real control.
     */
    public boolean phantom;
    public int phantomColor = DEFAULT_PHANTOM_COLOR;

    /** The bone a click on this one selects instead; empty means it selects itself. */
    public String picking = "";

    /** This bone's counterpart across the model's symmetry, for pose mirroring; empty means none. */
    public String opposite = "";

    /** Whether the bone carries no configuration at all — such entries are dropped instead of stored. */
    public boolean isDefault()
    {
        return !this.hidden
            && !this.phantom
            && this.phantomColor == DEFAULT_PHANTOM_COLOR
            && this.picking.isEmpty()
            && this.opposite.isEmpty();
    }

    @Override
    public BaseType toData()
    {
        MapType map = new MapType();

        /* default-valued properties are omitted, so a bone that only, say, hides
         * writes as a one-key object instead of the full record */
        if (this.hidden)
        {
            map.putBool("hidden", true);
        }

        if (this.phantom)
        {
            map.putBool("phantom", true);
        }

        if (this.phantomColor != DEFAULT_PHANTOM_COLOR)
        {
            map.putString("phantom_color", String.format("%06x", this.phantomColor & 0xFFFFFF));
        }

        if (!this.picking.isEmpty())
        {
            map.putString("picking", this.picking);
        }

        if (!this.opposite.isEmpty())
        {
            map.putString("opposite", this.opposite);
        }

        return map;
    }

    @Override
    public void fromData(BaseType data)
    {
        if (!data.isMap())
        {
            return;
        }

        MapType map = data.asMap();
        Integer color = ModelIKPhantoms.parseHex(map.getString("phantom_color"));

        this.hidden = map.getBool("hidden");
        this.phantom = map.getBool("phantom");
        this.phantomColor = color == null ? DEFAULT_PHANTOM_COLOR : color;
        this.picking = map.getString("picking");
        this.opposite = map.getString("opposite");
    }
}
