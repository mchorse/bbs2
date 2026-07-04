package mchorse.bbs_mod.camera.clips.modifiers;

import mchorse.bbs_mod.camera.clips.CameraClip;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;

public abstract class ComponentClip extends CameraClip
{
    /**
     * Active value that uses only 8 bits for determining which components
     * should be processed.
     */
    public final ValueInt active;

    public ComponentClip()
    {
        this(0);
    }

    public ComponentClip(int defaultActive)
    {
        super();

        this.active = new ValueInt("active", defaultActive, 0, 0b11111111);

        this.add(this.active);
    }

    /**
     * Whether current given bit is 1
     */
    public boolean isActive(int bit)
    {
        return (this.active.get() >> bit & 1) == 1;
    }
}
