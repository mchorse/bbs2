package mchorse.bbs_mod.camera.clips.misc;

import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.utils.pose.Transform;

public class Image implements Overlay
{
    public Link texture;
    public int color;
    public Transform transform = new Transform();
    public float anchorX;
    public float anchorY;
    public float windowX;
    public float windowY;

    public void update(Link texture, int color, Transform transform, float anchorX, float anchorY, float windowX, float windowY)
    {
        this.texture = texture;
        this.color = color;
        this.transform.copy(transform);
        this.anchorX = anchorX;
        this.anchorY = anchorY;
        this.windowX = windowX;
        this.windowY = windowY;
    }
}
