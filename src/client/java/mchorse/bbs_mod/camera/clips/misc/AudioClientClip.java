package mchorse.bbs_mod.camera.clips.misc;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.audio.SoundPlayer;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.camera.utils.TimeUtils;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.ClipContext;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class AudioClientClip extends AudioClip
{
    public static Map<Link, Playback> getPlayback(ClipContext context)
    {
        return context.clipData.get("audio", ConcurrentHashMap::new);
    }

    public static void manageSounds(ClipContext context)
    {
        Map<Link, Playback> playback = getPlayback(context);
        boolean muteFilmAudioDuringVideoCapture = BBSSettings.videoMuteAudioWhileRender.get() && BBSModClient.getVideoRecorder().isRecording();

        for (Map.Entry<Link, Playback> entry : playback.entrySet())
        {
            Playback state = entry.getValue();
            float tickTime = state.seconds;
            SoundPlayer player = BBSModClient.getSounds().playUnique(entry.getKey());

            if (player == null)
            {
                continue;
            }

            player.setVolume(muteFilmAudioDuringVideoCapture ? 0F : state.gain);

            if (tickTime < 0 || tickTime >= player.getBuffer().getDuration())
            {
                if (player.isPlaying())
                {
                    player.pause();
                }

                continue;
            }

            float time = player.getPlaybackPosition();
            float diff = Math.abs(tickTime - time);

            if (context.playing && !player.isPlaying())
            {
                player.play();
            }
            else if (!context.playing && player.isPlaying())
            {
                player.pause();
            }

            if (diff > 0.05F)
            {
                player.setPlaybackPosition(tickTime);
            }
        }
    }

    /**
     * Ask for the link's sound to be at given playback position. Outside of the clip
     * it pauses, unless another clip of the same sound plays it.
     */
    public static void scheduleSound(ClipContext context, Link link, boolean inside, float seconds, float gain)
    {
        if (BBSModClient.getSounds().playUnique(link) == null)
        {
            return;
        }

        Map<Link, Playback> playback = getPlayback(context);

        if (!inside)
        {
            playback.putIfAbsent(link, new Playback(-1F, gain));
        }
        else
        {
            playback.put(link, new Playback(seconds, gain));
        }
    }

    public AudioClientClip()
    {
        super();
    }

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
    }

    @Override
    protected void applyClip(ClipContext context, Position position)
    {
        Link link = this.audio.get();

        if (link != null)
        {
            float tickTime = (context.relativeTick + context.transition) / 20F;
            boolean inside = context.relativeTick < this.duration.get() && tickTime >= 0;

            scheduleSound(context, link, inside, TimeUtils.toSeconds(this.offset.get()) + tickTime, this.volume.get());
        }
    }

    @Override
    protected Clip create()
    {
        return new AudioClientClip();
    }

    public static final class Playback
    {
        final float seconds;
        final float gain;

        Playback(float seconds, float gain)
        {
            this.seconds = seconds;
            this.gain = gain;
        }
    }
}