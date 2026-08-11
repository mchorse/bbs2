package mchorse.bbs_mod.camera.clips.modifiers;

import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.ClipContext;

public class TrackerClip extends EntityClip
{
    public final ValueDouble x = new ValueDouble("x", 0D);
    public final ValueDouble y = new ValueDouble("y", 0D);
    public final ValueDouble z = new ValueDouble("z", 0D);
    public final ValueDouble yaw = new ValueDouble("yaw", 0D);
    public final ValueDouble pitch = new ValueDouble("pitch", 0D);
    public final ValueDouble roll = new ValueDouble("roll", 0D);
    public final ValueDouble fov = new ValueDouble("fov", 70D);
    public final ValueString group = new ValueString("group", "");
    public final ValueBoolean lookAt = new ValueBoolean("look_at", false);
    public final ValueInt active = new ValueInt("active", 0b1111111, 0, 0b1111111);

    public TrackerClip()
    {
        super();

        /* Position offset is per-axis ValueDoubles (same as MovementClip), not EntityClip.offset. */
        this.remove(this.offset);

        this.add(this.x);
        this.add(this.y);
        this.add(this.z);
        this.add(this.yaw);
        this.add(this.pitch);
        this.add(this.roll);
        this.add(this.fov);
        this.add(this.group);
        this.add(this.lookAt);
        this.add(this.active);
    }

    public boolean isActive(int bit)
    {
        return (this.active.get() >> bit & 1) == 1;
    }

    @Override
    protected void applyClip(ClipContext context, Position position)
    {}

    @Override
    protected Clip create()
    {
        return new TrackerClip();
    }
}
