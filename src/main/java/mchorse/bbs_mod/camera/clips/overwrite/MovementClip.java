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
        position.point.x = this.applyProperty(context.clipsApplied, 0, position.point.x, this.x.get());
        position.point.y = this.applyProperty(context.clipsApplied, 1, position.point.y, this.y.get());
        position.point.z = this.applyProperty(context.clipsApplied, 2, position.point.z, this.z.get());

        position.angle.yaw = (float) this.applyProperty(context.clipsApplied, 3, position.angle.yaw, this.yaw.get());
        position.angle.pitch = (float) this.applyProperty(context.clipsApplied, 4, position.angle.pitch, this.pitch.get());
        position.angle.roll = (float) this.applyProperty(context.clipsApplied, 5, position.angle.roll, this.roll.get());
        position.angle.fov = (float) this.applyProperty(context.clipsApplied, 6, position.angle.fov, this.fov.get());

        float distance = this.distance.get();

        if (distance != 0F)
        {
            Vector3f offset = Matrices.rotation(
                MathUtils.toRad(position.angle.pitch),
                MathUtils.toRad(-position.angle.yaw - 180F)
            );

            position.point.x += offset.x * distance;
            position.point.y += offset.y * distance;
            position.point.z += offset.z * distance;
        }

        float dolly = this.dolly.get();

        if (dolly != 0F)
        {
            int duration = this.duration.get();
            float progress = duration == 0 ? 0F : (context.relativeTick + context.transition) / duration;
            Vector3f look = Matrices.rotation(
                MathUtils.toRad(position.angle.pitch),
                MathUtils.toRad(180F - position.angle.yaw)
            ).normalize().mul(dolly * progress);

            position.point.x += look.x;
            position.point.y += look.y;
            position.point.z += look.z;
        }
    }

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
