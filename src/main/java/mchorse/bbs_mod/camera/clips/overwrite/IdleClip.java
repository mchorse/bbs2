package mchorse.bbs_mod.camera.clips.overwrite;

import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.clips.CameraClip;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.camera.values.ValuePosition;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.ClipContext;
import mchorse.bbs_mod.utils.joml.Matrices;
import org.joml.Vector3f;

/**
 * Camera clip
 *
 * The single overwrite clip that sets the camera's position and angle. Both are
 * track-capable (see {@link ValuePosition}), so attaching keyframe tracks to them
 * turns this clip into a full keyframe animation. On top of that it offers two
 * animatable scalar offsets: {@link #distance} pushes the camera away from its
 * point along the look axis (as if the point were an orbit pivot), and
 * {@link #dolly} travels a length along the angle's own direction across the
 * clip's entire duration.
 */
public class IdleClip extends CameraClip
{
    public final ValuePosition position = new ValuePosition("position");
    public final ValueFloat distance = new ValueFloat("distance", 0F);
    public final ValueFloat dolly = new ValueFloat("dolly", 0F);

    public IdleClip()
    {
        super();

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
        /* Read through the delegates so animated point/angle runtime values apply */
        position.point.set(this.position.getPoint().get());
        position.angle.set(this.position.getAngle().get());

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

    @Override
    protected Clip create()
    {
        return new IdleClip();
    }
}
