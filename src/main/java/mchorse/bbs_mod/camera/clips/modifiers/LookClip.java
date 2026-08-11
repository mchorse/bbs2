package mchorse.bbs_mod.camera.clips.modifiers;

import mchorse.bbs_mod.camera.clips.CameraClip;
import mchorse.bbs_mod.camera.data.Angle;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.ClipContext;

public class LookClip extends CameraClip
{
    public final ValueDouble x = new ValueDouble("x", 0D);
    public final ValueDouble y = new ValueDouble("y", 0D);
    public final ValueDouble z = new ValueDouble("z", 0D);

    public LookClip()
    {
        super();

        this.add(this.x);
        this.add(this.y);
        this.add(this.z);
    }

    @Override
    public void applyClip(ClipContext context, Position position)
    {
        double x = this.x.get();
        double y = this.y.get();
        double z = this.z.get();

        Angle angle = Angle.angle(x - position.point.x, y - position.point.y, z - position.point.z);

        position.angle.set(angle.yaw, angle.pitch);
    }

    @Override
    public Clip create()
    {
        return new LookClip();
    }
}
