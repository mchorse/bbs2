package mchorse.bbs_mod.camera.clips.modifiers;

import mchorse.bbs_mod.camera.clips.CameraClip;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.utils.clips.ClipContext;

public class DollyZoomClip extends CameraClip
{
    public final ValueFloat focus = new ValueFloat("focus", 0F);
    public final ValueFloat fov = new ValueFloat("fov", 0F);

    public double lastOffset;

    public DollyZoomClip()
    {
        super();

        this.add(this.focus);
        this.add(this.fov);
    }

    @Override
    protected void applyClip(ClipContext context, Position position)
    {
        float focus = -this.focus.get();
        float fov = position.angle.fov;
        double dist = focus - focus * Math.tan(Math.toRadians(Math.max(fov, 0.01F) / 2D)) / Math.tan(Math.toRadians(Math.max(fov + this.fov.get(), 0.01F) / 2D));

        position.point.x += dist * Math.cos(Math.toRadians(position.angle.pitch)) * Math.sin(Math.toRadians(-position.angle.yaw));
        position.point.y += dist * Math.sin(Math.toRadians(position.angle.pitch));
        position.point.z += dist * Math.cos(Math.toRadians(position.angle.pitch)) * Math.cos(Math.toRadians(-position.angle.yaw));
        position.angle.fov += this.fov.get();

        this.lastOffset = dist;
    }

    @Override
    public CameraClip create()
    {
        return new DollyZoomClip();
    }
}