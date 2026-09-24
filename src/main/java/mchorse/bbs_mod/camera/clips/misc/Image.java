package mchorse.bbs_mod.camera.clips.misc;

import mchorse.bbs_mod.camera.data.Placement;
import mchorse.bbs_mod.resources.Link;

public class Image implements Overlay
{
    public Link texture;
    public int color;
    public Placement placement = new Placement();
    public OverlayBox box = new OverlayBox();
    public boolean fullscreen;
    public boolean smooth;

    public void update(Link texture, Placement placement, int color, boolean fullscreen, boolean smooth)
    {
        this.texture = texture;
        this.color = color;
        this.placement.set(placement);
        this.fullscreen = fullscreen;
        this.smooth = smooth;
    }
}
