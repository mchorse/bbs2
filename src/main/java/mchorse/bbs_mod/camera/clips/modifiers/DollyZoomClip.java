package mchorse.bbs_mod.camera.clips.modifiers;

import mchorse.bbs_mod.camera.clips.CameraClip;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.utils.clips.ClipContext;

public class DollyZoomClip extends CameraClip
{
    public Position position = new Position(0.0F, 0.0F, 0.0F, 0.0F, 0.0F);

    public final ValueFloat focus = new ValueFloat("focus", 0F);

    /**
     * How far back along the view axis this clip last pushed the camera. It is zero at the
     * clip's start (where the FOV still matches the reference one) and grows as the FOV
     * diverges from it, so anything measuring the subject from the rendered camera — the
     * editor's focus eyedropper — has to take it off to get back to the reference distance.
     */
    public double lastOffset;

    public DollyZoomClip()
    {
        super();

        this.add(this.focus);
    }

    @Override
    protected void applyClip(ClipContext context, Position position)
    {
        if (!context.applyUnderneath(this.tick.get(), 0F, this.position))
        {
            this.position.copy(position);
        }

        float focus = -this.focus.get();
        double dist = focus - focus * Math.tan(Math.toRadians(Math.max(this.position.angle.fov, 0.01F) / 2D)) / Math.tan(Math.toRadians(Math.max(position.angle.fov, 0.01F) / 2D));

        position.point.x += dist * Math.cos(Math.toRadians(position.angle.pitch)) * Math.sin(Math.toRadians(-position.angle.yaw));
        position.point.y += dist * Math.sin(Math.toRadians(position.angle.pitch));
        position.point.z += dist * Math.cos(Math.toRadians(position.angle.pitch)) * Math.cos(Math.toRadians(-position.angle.yaw));

        this.lastOffset = dist;
    }

    @Override
    public CameraClip create()
    {
        return new DollyZoomClip();
    }
}