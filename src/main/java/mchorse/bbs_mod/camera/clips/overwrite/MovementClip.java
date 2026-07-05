package mchorse.bbs_mod.camera.clips.overwrite;

import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.clips.modifiers.ComponentClip;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.ClipContext;
import mchorse.bbs_mod.utils.joml.Matrices;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import org.joml.Vector3f;

/**
 * Movement clip
 *
 * The primary camera clip: it sets the camera's position and angle. Each of the
 * seven components (x/y/z, yaw/pitch/roll/fov) is its own track-capable value, so
 * they can be keyframed independently. Each component also carries an "active" bit
 * (see {@link ComponentClip}); the default is all-on, so every component overrides
 * the camera. Turning a bit off makes that component add on top of the camera
 * accumulated from lower clips, which lets a Movement clip double as an offset
 * modifier; as the base clip (nothing beneath it) a disabled component instead passes
 * the underlying camera through unchanged. On top of that it offers two animatable
 * scalar offsets: {@link #distance} pushes the
 * camera away from its point along the look axis (orbit-pivot style), and
 * {@link #dolly} travels a length along the angle's direction across the clip's
 * entire duration.
 */
public class MovementClip extends ComponentClip
{
    public final ValueDouble x = new ValueDouble("x", 0D);
    public final ValueDouble y = new ValueDouble("y", 0D);
    public final ValueDouble z = new ValueDouble("z", 0D);
    public final ValueDouble yaw = new ValueDouble("yaw", 0D);
    public final ValueDouble pitch = new ValueDouble("pitch", 0D);
    public final ValueDouble roll = new ValueDouble("roll", 0D);
    public final ValueDouble fov = new ValueDouble("fov", 70D);
    public final ValueFloat distance = new ValueFloat("distance", 0F);
    public final ValueFloat dolly = new ValueFloat("dolly", 0F);

    public MovementClip()
    {
        super(0b1111111);

        this.add(this.x);
        this.add(this.y);
        this.add(this.z);
        this.add(this.yaw);
        this.add(this.pitch);
        this.add(this.roll);
        this.add(this.fov);
        this.add(this.distance);
        this.add(this.dolly);
    }

    @Override
    public void fromCamera(Camera camera)
    {
        this.set(new Position(camera));
    }

    public void set(Position position)
    {
        this.x.set(position.point.x);
        this.y.set(position.point.y);
        this.z.set(position.point.z);
        this.yaw.set((double) position.angle.yaw);
        this.pitch.set((double) position.angle.pitch);
        this.roll.set((double) position.angle.roll);
        this.fov.set((double) position.angle.fov);
    }

    @Override
    public void shift(double dx, double dy, double dz)
    {
        super.shift(dx, dy, dz);

        this.shiftValue(this.x, dx);
        this.shiftValue(this.y, dy);
        this.shiftValue(this.z, dz);
    }

    /**
     * Shift both the static value and, when animated, every keyframe so the whole
     * channel moves with the film's relative coordinates.
     */
    private void shiftValue(ValueDouble value, double delta)
    {
        value.set(value.get() + delta);

        if (value.isAnimated())
        {
            for (Keyframe<Double> keyframe : value.getTrack().getKeyframes())
            {
                keyframe.setValue(keyframe.getValue() + delta);
            }
        }
    }

    @Override
    public void applyClip(ClipContext context, Position position)
    {
        /* Active components overwrite the camera; a disabled one adds on top of the camera
         * accumulated from lower clips, or passes it through unchanged on the base clip */
        position.point.x = this.applyProperty(context.count, 0, position.point.x, this.x.get());
        position.point.y = this.applyProperty(context.count, 1, position.point.y, this.y.get());
        position.point.z = this.applyProperty(context.count, 2, position.point.z, this.z.get());

        position.angle.yaw = (float) this.applyProperty(context.count, 3, position.angle.yaw, this.yaw.get());
        position.angle.pitch = (float) this.applyProperty(context.count, 4, position.angle.pitch, this.pitch.get());
        position.angle.roll = (float) this.applyProperty(context.count, 5, position.angle.roll, this.roll.get());
        position.angle.fov = (float) this.applyProperty(context.count, 6, position.angle.fov, this.fov.get());

        float distance = this.distance.get();

        /* Push the camera away from its point along the look axis (orbit-style) */
        if (distance != 0F)
        {
            Vector3f offset = Matrices.rotation(
                MathUtils.toRad(position.angle.pitch),
                MathUtils.toRad(-position.angle.yaw - 180)
            );

            position.point.x += offset.x * distance;
            position.point.y += offset.y * distance;
            position.point.z += offset.z * distance;
        }

        float dolly = this.dolly.get();

        /* Travel a length along the angle's direction across the whole duration */
        if (dolly != 0F)
        {
            int duration = this.duration.get();
            float progress = duration == 0 ? 0F : (context.relativeTick + context.transition) / duration;
            Vector3f look = Matrices.rotation(
                MathUtils.toRad(position.angle.pitch),
                MathUtils.toRad(180 - position.angle.yaw)
            ).normalize().mul(dolly * progress);

            position.point.x += look.x;
            position.point.y += look.y;
            position.point.z += look.z;
        }
    }

    /**
     * Active components use the stored value outright. A disabled component adds the stored value on
     * top of the incoming camera, except on the very first camera clip applied ({@code count == 0})
     * &mdash; the base, with nothing beneath it &mdash; where it keeps the incoming camera unchanged
     * (which also avoids runaway drift in free-camera mode, where the base position persists between
     * frames).
     */
    private double applyProperty(int count, int i, double absolute, double relative)
    {
        if (this.isActive(i))
        {
            return relative;
        }

        return count == 0 ? absolute : absolute + relative;
    }

    @Override
    protected Clip create()
    {
        return new MovementClip();
    }
}
