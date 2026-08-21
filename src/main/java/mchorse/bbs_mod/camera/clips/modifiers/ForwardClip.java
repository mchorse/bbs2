package mchorse.bbs_mod.camera.clips.modifiers;

import mchorse.bbs_mod.camera.clips.CameraClip;
import mchorse.bbs_mod.camera.data.Angle;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.ClipContext;

public class ForwardClip extends CameraClip
{
    private final Position previous = new Position();

    @Override
    protected void applyClip(ClipContext context, Position position)
    {
        /* Look along motion: previous-tick stack position vs current position. */
        if (!context.applyUnderneath(context.ticks - 1, context.transition, this.previous))
        {
            this.previous.copy(position);
        }

        double dX = position.point.x - this.previous.point.x;
        double dY = position.point.y - this.previous.point.y;
        double dZ = position.point.z - this.previous.point.z;
        Angle angle = Angle.angle(dX, dY, dZ);

        position.angle.set(angle.yaw, angle.pitch);
    }

    @Override
    public Clip create()
    {
        return new ForwardClip();
    }
}
