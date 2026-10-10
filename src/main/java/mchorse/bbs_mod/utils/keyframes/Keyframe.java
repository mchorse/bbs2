package mchorse.bbs_mod.utils.keyframes;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.interps.Interpolation;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;
import mchorse.bbs_mod.utils.keyframes.factories.MolangVectorKeyframeFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class Keyframe <T> extends BaseValue
{
    public static final float MAX_MOTION_SHIFT = 0.49F;

    private float tick;
    private T value;

    public float lx = 5;
    public float ly;
    public float rx = 5;
    public float ry;

    public List<Float> lx_m;
    public List<Float> ly_m;
    public List<Float> rx_m;
    public List<Float> ry_m;

    private KeyframeShape shape = BBSSettings.getDefaultKeyframeShape();
    private Color color;

    /**
     * Forced duration that would be used instead of the difference
     * between two keyframes, if not 0
     */
    private float duration;
    private boolean motionShiftEnabled;
    /**
     * Displacement of the transition's midpoint from 0.5, in normalized time
     */
    private float motionShift;
    private final Interpolation interp = new Interpolation("interp", Interpolations.MAP);

    private final IKeyframeFactory<T> factory;

    public Keyframe(String id, IKeyframeFactory<T> factory, float tick, T value)
    {
        this(id, factory);

        this.tick = tick;
        this.value = value;
    }

    public Keyframe(String id, IKeyframeFactory<T> factory)
    {
        super(id);

        this.factory = factory;
    }

    public IKeyframeFactory<T> getFactory()
    {
        return this.factory;
    }

    public float getTick()
    {
        return this.tick;
    }

    public void setTick(float tick)
    {
        this.setTick(tick, false);
    }

    public void setTick(float tick, boolean dirty)
    {
        if (dirty) this.preNotify();

        this.tick = tick;

        if (dirty) this.postNotify();
    }

    public float getDuration()
    {
        return this.duration;
    }

    public void setDuration(float duration)
    {
        this.setDuration(duration, true);
    }

    public void setDuration(float duration, boolean dirty)
    {
        if (dirty) this.preNotify();

        this.duration = Math.max(0, duration);

        if (dirty) this.postNotify();
    }

    public boolean hasMotionShift()
    {
        return this.motionShiftEnabled;
    }

    public void setMotionShiftEnabled(boolean enabled, boolean dirty)
    {
        if (dirty) this.preNotify();

        this.motionShiftEnabled = enabled;

        if (dirty) this.postNotify();
    }

    public float getMotionShift()
    {
        return this.motionShift;
    }

    public void setMotionShift(float shift, boolean dirty)
    {
        if (dirty) this.preNotify();

        this.motionShift = Float.isFinite(shift) ? MathUtils.clamp(shift, -MAX_MOTION_SHIFT, MAX_MOTION_SHIFT) : 0F;

        if (dirty) this.postNotify();
    }

    public boolean supportsMotionShift()
    {
        return !(this.factory instanceof MolangVectorKeyframeFactory) && !this.interp.has(Interpolations.CONST);
    }

    /**
     * The shift that playback actually uses (0 when it is disabled or not supported)
     */
    public float getActiveMotionShift()
    {
        return this.motionShiftEnabled && this.supportsMotionShift() ? this.motionShift : 0F;
    }

    /**
     * Smooth monotonic time warp: endpoints stay fixed and f(0.5 + shift) = 0.5
     */
    public float remapMotion(float progress)
    {
        float shift = this.getActiveMotionShift();

        if (shift == 0F || progress <= 0F || progress >= 1F)
        {
            return progress;
        }

        double midpoint = 0.5D + shift;

        return (float) (progress * (1D - midpoint) / (midpoint + (1D - 2D * midpoint) * progress));
    }

    public T getValue()
    {
        return this.value;
    }

    public double getY(int index)
    {
        return this.factory.getY(this.value);
    }

    public void setValue(T value)
    {
        this.setValue(value, false);
    }

    public void setValue(T value, boolean dirty)
    {
        if (dirty) this.preNotify();

        this.value = value;

        if (dirty) this.postNotify();
    }

    public float getLx(int axis)
    {
        return this.getHandle(this.lx_m, axis, this.lx);
    }

    public float getLy(int axis)
    {
        return this.getHandle(this.ly_m, axis, this.ly);
    }

    public float getRx(int axis)
    {
        return this.getHandle(this.rx_m, axis, this.rx);
    }

    public float getRy(int axis)
    {
        return this.getHandle(this.ry_m, axis, this.ry);
    }

    public void setLx(int axis, float value)
    {
        if (axis < 0)
        {
            this.lx = value;
            return;
        }

        this.ensureMultiHandles(axis + 1);
        this.lx_m.set(axis, value);
    }

    public void setLy(int axis, float value)
    {
        if (axis < 0)
        {
            this.ly = value;
            return;
        }

        this.ensureMultiHandles(axis + 1);
        this.ly_m.set(axis, value);
    }

    public void setRx(int axis, float value)
    {
        if (axis < 0)
        {
            this.rx = value;
            return;
        }

        this.ensureMultiHandles(axis + 1);
        this.rx_m.set(axis, value);
    }

    public void setRy(int axis, float value)
    {
        if (axis < 0)
        {
            this.ry = value;
            return;
        }

        this.ensureMultiHandles(axis + 1);
        this.ry_m.set(axis, value);
    }

    public void ensureMultiHandles(int size)
    {
        if (size <= 0)
        {
            return;
        }

        if (this.lx_m == null)
        {
            this.lx_m = new ArrayList<>();
            this.ly_m = new ArrayList<>();
            this.rx_m = new ArrayList<>();
            this.ry_m = new ArrayList<>();
        }

        this.ensureHandleSize(this.lx_m, size, this.lx);
        this.ensureHandleSize(this.ly_m, size, this.ly);
        this.ensureHandleSize(this.rx_m, size, this.rx);
        this.ensureHandleSize(this.ry_m, size, this.ry);
    }

    private float getHandle(List<Float> list, int axis, float fallback)
    {
        return axis >= 0 && list != null && axis < list.size() ? list.get(axis) : fallback;
    }

    private void ensureHandleSize(List<Float> list, int size, float fallback)
    {
        while (list.size() < size)
        {
            list.add(fallback);
        }
    }

    public Interpolation getInterpolation()
    {
        return this.interp;
    }

    public KeyframeShape getShape()
    {
        return this.shape;
    }

    public void setShape(KeyframeShape shape)
    {
        this.preNotify();
        this.shape = shape;
        this.postNotify();
    }

    public Color getColor()
    {
        return this.color;
    }

    public void setColor(Color color)
    {
        this.preNotify();
        this.color = color;
        this.postNotify();
    }

    public void copy(Keyframe<T> keyframe)
    {
        this.tick = keyframe.tick;
        this.duration = keyframe.duration;
        this.motionShiftEnabled = keyframe.motionShiftEnabled;
        this.motionShift = keyframe.motionShift;
        this.value = this.factory.copy(keyframe.value);
        this.interp.copy(keyframe.interp);
        this.shape = keyframe.shape;
        this.color = keyframe.color;

        this.lx = keyframe.lx;
        this.ly = keyframe.ly;
        this.rx = keyframe.rx;
        this.ry = keyframe.ry;

        if (keyframe.lx_m != null) this.lx_m = new ArrayList<>(keyframe.lx_m);
        if (keyframe.ly_m != null) this.ly_m = new ArrayList<>(keyframe.ly_m);
        if (keyframe.rx_m != null) this.rx_m = new ArrayList<>(keyframe.rx_m);
        if (keyframe.ry_m != null) this.ry_m = new ArrayList<>(keyframe.ry_m);
    }

    public void swapContent(Keyframe<T> keyframe)
    {
        T value = this.value;
        float duration = this.duration;
        boolean motionShiftEnabled = this.motionShiftEnabled;
        float motionShift = this.motionShift;
        KeyframeShape shape = this.shape;
        Color color = this.color;
        float lx = this.lx;
        float ly = this.ly;
        float rx = this.rx;
        float ry = this.ry;
        List<Float> lxM = this.lx_m;
        List<Float> lyM = this.ly_m;
        List<Float> rxM = this.rx_m;
        List<Float> ryM = this.ry_m;

        this.value = keyframe.value;
        this.duration = keyframe.duration;
        this.motionShiftEnabled = keyframe.motionShiftEnabled;
        this.motionShift = keyframe.motionShift;
        this.shape = keyframe.shape;
        this.color = keyframe.color;
        this.lx = keyframe.lx;
        this.ly = keyframe.ly;
        this.rx = keyframe.rx;
        this.ry = keyframe.ry;
        this.lx_m = keyframe.lx_m;
        this.ly_m = keyframe.ly_m;
        this.rx_m = keyframe.rx_m;
        this.ry_m = keyframe.ry_m;

        keyframe.value = value;
        keyframe.duration = duration;
        keyframe.motionShiftEnabled = motionShiftEnabled;
        keyframe.motionShift = motionShift;
        keyframe.shape = shape;
        keyframe.color = color;
        keyframe.lx = lx;
        keyframe.ly = ly;
        keyframe.rx = rx;
        keyframe.ry = ry;
        keyframe.lx_m = lxM;
        keyframe.ly_m = lyM;
        keyframe.rx_m = rxM;
        keyframe.ry_m = ryM;

        Interpolation temp = new Interpolation("interp", Interpolations.MAP);

        temp.copy(this.interp);
        this.interp.copy(keyframe.interp);
        keyframe.interp.copy(temp);
    }

    @Override
    public boolean equals(Object obj)
    {
        if (super.equals(obj))
        {
            return true;
        }

        if (obj instanceof Keyframe<?> kf)
        {
            return this.tick == kf.tick
                && Objects.equals(this.value, kf.value)
                && this.lx == kf.lx
                && this.ly == kf.ly
                && this.rx == kf.rx
                && this.ry == kf.ry
                && Objects.equals(this.lx_m, kf.lx_m)
                && Objects.equals(this.ly_m, kf.ly_m)
                && Objects.equals(this.rx_m, kf.rx_m)
                && Objects.equals(this.ry_m, kf.ry_m)
                && this.duration == kf.duration
                && this.motionShiftEnabled == kf.motionShiftEnabled
                && this.motionShift == kf.motionShift
                && Objects.equals(this.interp, kf.interp);
        }

        return false;
    }

    @Override
    public BaseType toData()
    {
        MapType data = new MapType();

        data.putFloat("tick", this.tick);
        data.put("value", this.factory.toData(this.value));

        if (this.duration != 0F) data.putFloat("duration", this.duration);
        if (this.motionShiftEnabled) data.putFloat("motion_shift", this.motionShift);
        if (this.interp.getInterp() != Interpolations.LINEAR) data.put("interp", this.interp.toData());
        if (this.lx != 5F) data.putFloat("lx", this.lx);
        if (this.ly != 0F) data.putFloat("ly", this.ly);
        if (this.rx != 5F) data.putFloat("rx", this.rx);
        if (this.ry != 0F) data.putFloat("ry", this.ry);
        if (this.color != null) data.putInt("color", this.color.getRGBColor());
        if (this.shape != KeyframeShape.SQUARE) data.putString("shape", this.shape.toString().toUpperCase());

        if (this.lx_m != null)
        {
            ListType lx = new ListType();
            ListType ly = new ListType();
            ListType rx = new ListType();
            ListType ry = new ListType();

            for (Float f : this.lx_m) lx.addFloat(f);
            for (Float f : this.ly_m) ly.addFloat(f);
            for (Float f : this.rx_m) rx.addFloat(f);
            for (Float f : this.ry_m) ry.addFloat(f);

            data.put("lx_m", lx);
            data.put("ly_m", ly);
            data.put("rx_m", rx);
            data.put("ry_m", ry);
        }

        return data;
    }

    @Override
    public void fromData(BaseType data)
    {
        if (!data.isMap())
        {
            return;
        }

        MapType map = data.asMap();

        this.shape = KeyframeShape.SQUARE;
        this.color = null;
        this.motionShiftEnabled = map.has("motion_shift");
        this.setMotionShift(map.getFloat("motion_shift"), false);

        if (!this.motionShiftEnabled && map.getBool("virtualEnabled"))
        {
            this.convertVirtualKeyframe(map);
        }

        if (map.has("tick")) this.tick = map.getFloat("tick");
        if (map.has("duration")) this.duration = map.getFloat("duration");
        if (map.has("value")) this.value = this.factory.fromData(map.get("value"));
        if (map.has("interp")) this.interp.fromData(map.get("interp"));
        if (map.has("lx")) this.lx = map.getFloat("lx");
        if (map.has("ly")) this.ly = map.getFloat("ly");
        if (map.has("rx")) this.rx = map.getFloat("rx");
        if (map.has("ry")) this.ry = map.getFloat("ry");
        if (map.has("shape")) this.shape = KeyframeShape.fromString(map.getString("shape"));
        if (map.has("color")) this.color = Color.rgb(map.getInt("color"));

        if (map.has("lx_m"))
        {
            this.lx_m = new ArrayList<>();
            this.ly_m = new ArrayList<>();
            this.rx_m = new ArrayList<>();
            this.ry_m = new ArrayList<>();

            ListType lx = map.getList("lx_m");
            ListType ly = map.getList("ly_m");
            ListType rx = map.getList("rx_m");
            ListType ry = map.getList("ry_m");

            for (int i = 0; i < lx.size(); i++) this.lx_m.add(lx.getFloat(i));
            for (int i = 0; i < ly.size(); i++) this.ly_m.add(ly.getFloat(i));
            for (int i = 0; i < rx.size(); i++) this.rx_m.add(rx.getFloat(i));
            for (int i = 0; i < ry.size(); i++) this.ry_m.add(ry.getFloat(i));
        }
    }

    /**
     * Convert a legacy virtual keyframe (a curve point at normalized time "target"
     * that had the progress "source") into the motion shift whose time warp passes
     * through the same point: f(target) = source
     */
    private void convertVirtualKeyframe(MapType map)
    {
        double source = map.has("virtualSource") ? MathUtils.clamp(map.getFloat("virtualSource"), 0.0001F, 0.9999F) : 0.5D;
        double target = map.has("virtualTarget") ? MathUtils.clamp(map.getFloat("virtualTarget"), 0.0001F, 0.9999F) : 0.5D;
        double midpoint = target * (1D - source) / (source + target - 2D * source * target);

        this.motionShiftEnabled = true;
        this.setMotionShift((float) (midpoint - 0.5D), false);
    }

    public void copyOverExtra(Keyframe<?> a)
    {
        this.getInterpolation().copy(a.getInterpolation());
        this.setShape(a.getShape());
        this.setColor(a.getColor() != null ? a.getColor().copy() : null);
        this.setDuration(a.getDuration());
        this.setMotionShiftEnabled(a.hasMotionShift(), true);
        this.setMotionShift(a.getMotionShift(), true);

        this.lx = a.lx;
        this.ly = a.ly;
        this.rx = a.rx;
        this.ry = a.ry;

        if (a.lx_m != null) this.lx_m = new ArrayList<>(a.lx_m);
        if (a.ly_m != null) this.ly_m = new ArrayList<>(a.ly_m);
        if (a.rx_m != null) this.rx_m = new ArrayList<>(a.rx_m);
        if (a.ry_m != null) this.ry_m = new ArrayList<>(a.ry_m);
    }
}
