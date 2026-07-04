package mchorse.bbs_mod.camera.clips.overwrite;

import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.clips.modifiers.ComponentClip;
import mchorse.bbs_mod.camera.data.Angle;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.camera.values.ValuePosition;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.ClipContext;
import mchorse.bbs_mod.utils.joml.Matrices;
import org.joml.Vector3f;

/**
 * Movement clip
 *
 * The primary camera clip: it sets the camera's position and angle, both of
 * which are track-capable (see {@link ValuePosition}), so attaching keyframe
 * tracks turns this clip into a full keyframe animation. Each of the seven
 * position/angle components carries an "active" bit (see {@link ComponentClip});
 * the default is all-on, so every component overrides the camera. Turning a bit
 * off makes that component add on top of the camera accumulated so far, which
 * lets a Movement clip double as an offset modifier. On top of that it offers
 * two animatable scalar offsets: {@link #distance} pushes the camera away from
 * its point along the look axis (orbit-pivot style), and {@link #dolly} travels
 * a length along the angle's direction across the clip's entire duration.
 */
public class MovementClip extends ComponentClip
{
    public final ValuePosition position = new ValuePosition("position");
    public final ValueFloat distance = new ValueFloat("distance", 0F);
    public final ValueFloat dolly = new ValueFloat("dolly", 0F);

    public MovementClip()
    {
        super(0b1111111);

        this.add(this.position);
        this.add(this.distance);
        this.add(this.dolly);
    }

    @Override
    public void fromCamera(Camera camera)
    {
        this.position.get().set(camera);
    }

    @Override
    public void shift(double dx, double dy, double dz)
    {
        super.shift(dx, dy, dz);

        this.position.get().point.add(dx, dy, dz);
    }

    @Override
    public void applyClip(ClipContext context, Position position)
    {
        /* Read through the delegates so animated point/angle runtime values apply.
         * Active components overwrite the camera; inactive ones add on top of it. */
        Point point = this.position.getPoint().get();

        position.point.x = this.applyProperty(context.count, 0, position.point.x, point.x);
        position.point.y = this.applyProperty(context.count, 1, position.point.y, point.y);
        position.point.z = this.applyProperty(context.count, 2, position.point.z, point.z);

        Angle angle = this.position.getAngle().get();

        position.angle.yaw = (float) this.applyProperty(context.count, 3, position.angle.yaw, angle.yaw);
        position.angle.pitch = (float) this.applyProperty(context.count, 4, position.angle.pitch, angle.pitch);
        position.angle.roll = (float) this.applyProperty(context.count, 5, position.angle.roll, angle.roll);
        position.angle.fov = (float) this.applyProperty(context.count, 6, position.angle.fov, angle.fov);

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
     * Active components use the stored value outright; inactive ones keep the
     * accumulated camera on the first clip of a layer, else add the stored value.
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
