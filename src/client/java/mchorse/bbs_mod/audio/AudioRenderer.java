package mchorse.bbs_mod.audio;

import com.github.bsideup.jabel.Desugar;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.audio.wav.WaveWriter;
import mchorse.bbs_mod.camera.clips.misc.AudioClip;
import mchorse.bbs_mod.camera.utils.TimeUtils;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.colors.Colors;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class AudioRenderer
{
    private static final float WAVEFORM_PAST_BRIGHTNESS = 0.45F;
    private static final int WAVEFORM_PLAYHEAD_COLOR = 0xff57f52a;
    private static final int EXPORT_CHANNELS = 2;
    private static final int EXPORT_BLOCK = 1 << 16;

    /**
     * One preview bar with every audible clip layered in the same strip, using the same scrolling window as
     * {@link #renderWaveform}: playhead stays centered; left = past (dim), right = future; the window moves with {@code tick}.
     */
    public static void renderPreviewCombined(Batcher2D batcher, List<AudioClip> clips, float tick, int x, int y, int w, int h, int sw, int sh)
    {
        int dimColor = waveformDimColor();

        drawWaveformPanelChrome(batcher, x, y, w, h);

        int innerX = x + 2;
        int innerY = y + 2;
        int innerW = w - 4;
        int half = w / 2;
        int centerX = x + half;

        int pps = resolveWaveformPixelsPerSecond(clips);

        /* Same visible time span as renderWaveform (full panel width w, not inner) */
        float duration = w / (float) pps;
        float windowTicks = duration * 20F;
        float visibleStart = tick - windowTicks / 2F;
        float visibleEnd = tick + windowTicks / 2F;

        batcher.clip(innerX, innerY, innerW, h - 4, sw, sh);

        for (AudioClip clip : clips)
        {
            SoundBuffer audio = BBSModClient.getSounds().get(clip.audio.get(), true);

            if (audio == null || audio.getWaveform() == null)
            {
                continue;
            }

            Waveform wave = audio.getWaveform();
            int clipDurTicks = Math.min((int) (wave.getDuration() * 20), clip.duration.get());
            float clipStart = clip.tick.get();
            float clipEnd = clipStart + clipDurTicks;

            float s1 = Math.max(visibleStart, clipStart);
            float s2 = Math.min(visibleEnd, clipEnd);

            if (s1 >= s2)
            {
                continue;
            }

            float rel1 = half + (s1 - tick) * w / (duration * 20F);
            float rel2 = half + (s2 - tick) * w / (duration * 20F);

            int drawX1 = x + (int) rel1;
            int drawX2 = x + (int) Math.ceil(rel2);

            drawX1 = Math.max(innerX, drawX1);
            drawX2 = Math.min(innerX + innerW, Math.max(drawX1 + 1, drawX2));

            float a1 = TimeUtils.toSeconds(s1 - clip.tick.get() + clip.offset.get());
            float a2 = TimeUtils.toSeconds(s2 - clip.tick.get() + clip.offset.get());
            float aCenter = TimeUtils.toSeconds(tick - clip.tick.get() + clip.offset.get());

            float maxA = wave.getDuration();
            a1 = Math.max(0F, Math.min(maxA, a1));
            a2 = Math.max(0F, Math.min(maxA, a2));
            aCenter = Math.max(0F, Math.min(maxA, aCenter));

            if (a2 <= a1)
            {
                continue;
            }

            if (drawX2 <= centerX)
            {
                wave.render(batcher, dimColor, drawX1, y, drawX2 - drawX1, h, a1, a2);
            }
            else if (drawX1 >= centerX)
            {
                wave.render(batcher, Colors.WHITE, drawX1, y, drawX2 - drawX1, h, a1, a2);
            }
            else
            {
                wave.render(batcher, dimColor, drawX1, y, centerX - drawX1, h, a1, aCenter);
                wave.render(batcher, Colors.WHITE, centerX, y, drawX2 - centerX, h, aCenter, a2);
            }
        }

        batcher.unclip(sw, sh);

        drawWaveformPlayhead(batcher, x, y, w, h);

        ActiveAudioAtTick active = findActiveAudioAtTick(clips, tick);

        if (BBSSettings.audioWaveformFilename.get() && active != null && active.buffer != null)
        {
            batcher.textCard(active.buffer.getId().toString(), x + 8, y + h / 2 - 4, 0xffffff, 0x99000000);
        }

        if (BBSSettings.audioWaveformTime.get())
        {
            float playback = active != null
                ? TimeUtils.toSeconds(tick - active.clip.tick.get() + active.clip.offset.get())
                : TimeUtils.toSeconds(tick);

            drawWaveformTimeLabel(batcher, tick, playback, x, y, w, h);
        }
    }

    private static int waveformDimColor()
    {
        return Colors.COLOR.set(WAVEFORM_PAST_BRIGHTNESS, WAVEFORM_PAST_BRIGHTNESS, WAVEFORM_PAST_BRIGHTNESS, 1F).getARGBColor();
    }

    private static int resolveWaveformPixelsPerSecond(List<AudioClip> clips)
    {
        for (AudioClip clip : clips)
        {
            SoundBuffer audio = BBSModClient.getSounds().get(clip.audio.get(), true);

            if (audio != null && audio.getWaveform() != null)
            {
                int pps = audio.getWaveform().getPixelsPerSecond();

                if (pps > 0)
                {
                    return pps;
                }
            }
        }

        return BBSSettings.audioWaveformDensity.get();
    }

    private static void drawWaveformPlayhead(Batcher2D batcher, int x, int y, int w, int h)
    {
        int half = w / 2;

        batcher.box(x + half, y + 1, x + half + 1, y + h - 1, WAVEFORM_PLAYHEAD_COLOR);
    }

    private static String formatWaveformTickLabel(float tick, float playbackSeconds)
    {
        int milliseconds = (int) (tick % 20 == 0 ? 0 : tick % 20 * 5D);

        return (int) (tick) + "t (" + (int) playbackSeconds + "." + StringUtils.leftPad(String.valueOf(milliseconds), 2, "0") + "s)";
    }

    private static void drawWaveformTimeLabel(Batcher2D batcher, float tick, float playbackSeconds, int x, int y, int w, int h)
    {
        FontRenderer fontRenderer = batcher.getFont();
        String tickLabel = formatWaveformTickLabel(tick, playbackSeconds);

        batcher.textCard(tickLabel, x + w - 8 - fontRenderer.getWidth(tickLabel), y + h / 2 - 4, 0xffffff, 0x99000000);
    }

    private static ActiveAudioAtTick findActiveAudioAtTick(List<AudioClip> clips, float tick)
    {
        int t = (int) tick;

        for (AudioClip clip : clips)
        {
            if (clip.isInside(t))
            {
                SoundBuffer buffer = BBSModClient.getSounds().get(clip.audio.get(), true);

                return new ActiveAudioAtTick(clip, buffer);
            }
        }

        return null;
    }

    private static void drawWaveformPanelChrome(Batcher2D batcher, int x, int y, int w, int h)
    {
        batcher.gradientVBox(x + 2, y + 2, x + w - 2, y + h, 0, Colors.A50);
        batcher.box(x + 1, y, x + 2, y + h, 0xaaffffff);
        batcher.box(x + w - 2, y, x + w - 1, y + h, 0xaaffffff);
        batcher.box(x, y + h - 1, x + w, y + h, 0xffffffff);
    }

    public static void renderAll(Batcher2D batcher, List<AudioClip> clips, float tick, int x, int y, int w, int h, int sw, int sh)
    {
        for (AudioClip clip : clips)
        {
            SoundBuffer audio = BBSModClient.getSounds().get(clip.audio.get(), true);

            if (audio != null && audio.getWaveform() != null && clip.isInside((int) tick))
            {
                renderWaveform(batcher, audio, clip, tick, x, y, w, h, sw, sh);

                y += h + 8;
            }
        }
    }

    public static void renderWaveform(Batcher2D batcher, SoundBuffer audio, AudioClip clip, float tick, int x, int y, int w, int h, int sw, int sh)
    {
        int half = w / 2;

        drawWaveformPanelChrome(batcher, x, y, w, h);

        batcher.clip(x + 2, y + 2, w - 4, h - 4, sw, sh);

        Waveform wave = audio.getWaveform();

        float duration = w / (float) wave.getPixelsPerSecond();
        float playback = TimeUtils.toSeconds(tick - clip.tick.get() + clip.offset.get());
        int offset = (int) (playback * wave.getPixelsPerSecond());
        int waveW = wave.getWidth();

        /* Draw the waveform */
        int runningOffset = waveW - offset;

        if (runningOffset > 0)
        {
            wave.render(batcher, Colors.WHITE, x + half, y, half, h, playback, playback + duration / 2);
        }

        /* Draw the passed waveform */
        if (offset > 0)
        {
            wave.render(batcher, waveformDimColor(), x, y, half, h, playback - duration / 2, playback);
        }

        batcher.unclip(sw, sh);

        drawWaveformPlayhead(batcher, x, y, w, h);

        if (BBSSettings.audioWaveformFilename.get())
        {
            batcher.textCard(audio.getId().toString(), x + 8, y + h / 2 - 4, 0xffffff, 0x99000000);
        }

        if (BBSSettings.audioWaveformTime.get())
        {
            drawWaveformTimeLabel(batcher, tick, playback, x, y, w, h);
        }
    }

    /**
     * Mix the enabled audio clips into a 16-bit stereo WAV file. When from and to are a valid range
     * (in seconds), only that range is written.
     */
    public static boolean renderAudio(File file, List<AudioClip> clips, int totalDuration, int sampleRate, float from, float to)
    {
        List<AudioClip> mixed = new ArrayList<>();
        List<Wave> waves = new ArrayList<>();

        for (AudioClip clip : clips)
        {
            if (!clip.enabled.get())
            {
                continue;
            }

            try
            {
                Wave wave = AudioReader.read(BBSMod.getProvider(), clip.audio.get());

                if (wave != null && wave.numChannels > 0 && wave.data.length > 0)
                {
                    mixed.add(clip);
                    waves.add(wave.getBytesPerSample() == 2 ? wave : wave.convertTo16());
                }
            }
            catch (Exception e)
            {
                e.printStackTrace();
            }
        }

        if (mixed.isEmpty())
        {
            return false;
        }

        int totalFrames = (int) Math.ceil(totalDuration / 20D * sampleRate);
        int start = 0;
        int end = totalFrames;

        if (from != to && from >= 0 && to >= 0)
        {
            start = MathUtils.clamp((int) Math.floor(Math.min(from, to) * sampleRate), 0, totalFrames);
            end = MathUtils.clamp((int) Math.ceil(Math.max(from, to) * sampleRate), start, totalFrames);
        }

        byte[] bytes = new byte[(end - start) * EXPORT_CHANNELS * 2];
        float[] block = new float[EXPORT_BLOCK * EXPORT_CHANNELS];

        /* Clips are summed in float and clamped once, as OpenAL does when it plays them in game */
        for (int blockStart = start; blockStart < end; blockStart += EXPORT_BLOCK)
        {
            int blockEnd = Math.min(blockStart + EXPORT_BLOCK, end);
            int out = (blockStart - start) * EXPORT_CHANNELS * 2;

            Arrays.fill(block, 0F);

            for (int i = 0; i < mixed.size(); i++)
            {
                mixClip(block, blockStart, blockEnd, mixed.get(i), waves.get(i), sampleRate);
            }

            for (int i = 0, c = (blockEnd - blockStart) * EXPORT_CHANNELS; i < c; i++)
            {
                int sample = Math.round(MathUtils.clamp(block[i], -1F, 1F) * Short.MAX_VALUE);

                bytes[out + i * 2] = (byte) sample;
                bytes[out + i * 2 + 1] = (byte) (sample >> 8);
            }
        }

        try
        {
            WaveWriter.write(file, new Wave(1, EXPORT_CHANNELS, sampleRate, 16, bytes));

            return true;
        }
        catch (IOException e)
        {
            e.printStackTrace();
        }

        return false;
    }

    /**
     * Add one clip to the output frames [blockStart, blockEnd). The source position is computed
     * for each frame in double precision from the clip start, so it does not lose precision late in
     * long clips, and every read starts on a whole source frame, so stereo channels stay in place.
     */
    private static void mixClip(float[] block, int blockStart, int blockEnd, AudioClip clip, Wave wave, int sampleRate)
    {
        int clipStart = (int) Math.round(clip.tick.get() / 20D * sampleRate);
        int clipEnd = (int) Math.round((clip.tick.get() + clip.duration.get()) / 20D * sampleRate);
        int first = Math.max(blockStart, clipStart);
        int last = Math.min(blockEnd, clipEnd);
        int channels = wave.numChannels;
        int frames = wave.data.length / (channels * 2);
        double ratio = wave.sampleRate / (double) sampleRate;
        double shift = clip.offset.get() / 20D * wave.sampleRate;
        float gain = clip.volume.get() / 32768F;

        for (int frame = first; frame < last; frame++)
        {
            double position = shift + (frame - clipStart) * ratio;

            /* A negative offset starts the audio later in the clip */
            if (position < 0D)
            {
                continue;
            }

            int a = (int) position;

            if (a >= frames)
            {
                break;
            }

            int b = Math.min(a + 1, frames - 1);
            float fraction = (float) (position - a);
            int out = (frame - blockStart) * EXPORT_CHANNELS;

            for (int channel = 0; channel < EXPORT_CHANNELS; channel++)
            {
                int source = Math.min(channel, channels - 1);
                int sampleA = readSample(wave.data, (a * channels + source) * 2);
                int sampleB = readSample(wave.data, (b * channels + source) * 2);

                block[out + channel] += (sampleA + (sampleB - sampleA) * fraction) * gain;
            }
        }
    }

    private static int readSample(byte[] data, int index)
    {
        return (short) ((data[index] & 0xFF) | (data[index + 1] << 8));
    }

    @Desugar
    private record ActiveAudioAtTick(AudioClip clip, SoundBuffer buffer)
    {}
}