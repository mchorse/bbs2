package mchorse.bbs_mod.camera.clips.misc;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.camera.utils.TimeUtils;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.ClipContext;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.video.VideoPlayer;

public class VideoClientClip extends VideoClip
{
    @Override
    public boolean isGlobal()
    {
        return true;
    }

    @Override
    public void shutdown(ClipContext context)
    {
        Link link = this.audio.get();

        if (link != null)
        {
            BBSModClient.getSounds().stop(link);
        }

        BBSModClient.getVideos().release(this.video);
    }

    @Override
    protected void applyClip(ClipContext context, Position position)
    {
        Link link = this.audio.get();

        if (link == null)
        {
            return;
        }

        float factor = this.envelope.factorEnabled(this.duration.get(), context.relativeTick + context.transition);
        float tickTime = (context.relativeTick + context.transition) / 20F;
        float seconds = TimeUtils.toSeconds(this.offset.get()) + tickTime;

        /* A video clip is GLOBAL (like the audio clip, whose sound has to be kept
         * paused and in sync outside the clip too), so applyClip runs on every tick
         * of the film. Only the sound wants that: the picture must not be drawn outside
         * the clip, and the decoder must not be kept awake by ticks that don't show it */
        boolean inside = tickTime >= 0F && context.relativeTick < this.duration.get();

        if (inside && this.loop.get())
        {
            /* The clip's OWN player, the one that decodes for it */
            VideoPlayer player = BBSModClient.getVideos().getPlayer(this.video, link);
            float loop = player != null && player.isValid() ? player.getDuration() : 0F;

            if (loop > 0F)
            {
                seconds = seconds % loop;

                if (seconds < 0F)
                {
                    seconds += loop;
                }
            }
        }

        AudioClientClip.scheduleSound(context, link, inside, seconds, this.volume.get() * factor);

        if (!inside)
        {
            return;
        }

        int c = this.color.get().getARGBColor();
        int color = Colors.setA(c, factor * Colors.getA(c));

        this.video.update(null, this.placement.get(), color, this.fullscreen.get(), this.smooth.get());
        this.video.updateVideo(link, seconds);

        Overlay.get(context).add(this.video);
    }

    @Override
    protected Clip create()
    {
        return new VideoClientClip();
    }
}
