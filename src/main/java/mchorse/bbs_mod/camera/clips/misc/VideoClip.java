package mchorse.bbs_mod.camera.clips.misc;

import mchorse.bbs_mod.camera.clips.IPlaceableClip;
import mchorse.bbs_mod.camera.data.Placement;
import mchorse.bbs_mod.settings.values.core.ValueColor;
import mchorse.bbs_mod.settings.values.core.ValuePlacement;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.colors.Color;

/**
 * Plays back a video file: the picture goes on screen the way an image clip's does,
 * while the audio track rides the inherited audio clip machinery (the {@link #audio}
 * link points at the video file itself).
 */
public class VideoClip extends AudioClip implements IPlaceableClip
{
    public ValueColor color = new ValueColor("color", Color.white());
    public ValuePlacement placement = new ValuePlacement("placement", new Placement());
    public ValueBoolean loop = new ValueBoolean("loop", false);
    public ValueBoolean fullscreen = new ValueBoolean("fullscreen", false);
    public ValueBoolean smooth = new ValueBoolean("smooth", true);

    protected Video video = new Video();

    public VideoClip()
    {
        super();

        this.add(this.color);
        this.add(this.placement);
        this.add(this.loop);
        this.add(this.fullscreen);
        this.add(this.smooth);
    }

    @Override
    public ValuePlacement getPlacement()
    {
        /* Nothing to move while it covers the frame */
        return this.video.fullscreen ? null : this.placement;
    }

    @Override
    public OverlayBox getOverlayBox()
    {
        return this.video.box;
    }

    @Override
    protected Clip create()
    {
        return new VideoClip();
    }
}
