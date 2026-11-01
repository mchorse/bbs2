package mchorse.bbs_mod.camera.clips.misc;

import mchorse.bbs_mod.resources.Link;

/**
 * An image overlay whose picture is a video frame at given time.
 */
public class Video extends Image
{
    public Link video;
    public float seconds;

    public void updateVideo(Link video, float seconds)
    {
        this.video = video;
        this.seconds = seconds;
    }
}
