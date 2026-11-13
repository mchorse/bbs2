package mchorse.bbs_mod.audio;

import mchorse.bbs_mod.audio.wav.WaveList;
import mchorse.bbs_mod.utils.MathUtils;
import org.lwjgl.openal.AL10;

import java.util.ArrayList;
import java.util.List;

public class Wave
{
    public int audioFormat;
    public int numChannels;
    public int sampleRate;
    public int byteRate;
    public int blockAlign;
    public int bitsPerSample;

    public byte[] data;

    public List<WaveList> lists = new ArrayList<>();

    public Wave(int audioFormat, int numChannels, int sampleRate, int bitsPerSample, byte[] data)
    {
        int bytesPerSample = bitsPerSample / 8;
        int byteRate = sampleRate * numChannels * bytesPerSample;
        int blockAlign = numChannels * bytesPerSample;

        this.audioFormat = audioFormat;
        this.numChannels = numChannels;
        this.sampleRate = sampleRate;
        this.byteRate = byteRate;
        this.blockAlign = blockAlign;
        this.bitsPerSample = bitsPerSample;
        this.data = data;
    }

    public Wave(int audioFormat, int numChannels, int sampleRate, int byteRate, int blockAlign, int bitsPerSample, byte[] data)
    {
        this.audioFormat = audioFormat;
        this.numChannels = numChannels;
        this.sampleRate = sampleRate;
        this.byteRate = byteRate;
        this.blockAlign = blockAlign;
        this.bitsPerSample = bitsPerSample;
        this.data = data;
    }

    public int getBytesPerSample()
    {
        return this.bitsPerSample / 8;
    }

    public float getDuration()
    {
        return this.data.length / (float) this.numChannels / (float) this.getBytesPerSample() / (float) this.sampleRate;
    }

    public int getALFormat()
    {
        int bytes = this.getBytesPerSample();

        if (bytes == 1)
        {
            if (this.numChannels == 2)
            {
                return AL10.AL_FORMAT_STEREO8;
            }
            else if (this.numChannels == 1)
            {
                return AL10.AL_FORMAT_MONO8;
            }
        }
        else if (bytes == 2)
        {
            if (this.numChannels == 2)
            {
                return AL10.AL_FORMAT_STEREO16;
            }
            else if (this.numChannels == 1)
            {
                return AL10.AL_FORMAT_MONO16;
            }
        }

        throw new IllegalStateException("Current WAV file has unusual configuration... channels: " + this.numChannels + ", BPS: " + bytes);
    }

    public int getScanRegion(float pixelsPerSecond)
    {
        return (int) (this.sampleRate / pixelsPerSecond) * this.getBytesPerSample() * this.numChannels;
    }

    public Wave convertTo16()
    {
        int bytes = this.getBytesPerSample();
        int channels = Math.max(this.numChannels, 1);
        int count = bytes <= 0 ? 0 : this.data.length / bytes;

        count -= count % channels;

        byte[] data = new byte[count * 2];
        boolean isFloat = bytes == 4 && this.audioFormat != 1;
        Wave wave = new Wave(1, this.numChannels, this.sampleRate, this.sampleRate * channels * 2, channels * 2, 16, data);

        for (int i = 0; i < count; i++)
        {
            int at = i * bytes;
            int value;

            if (bytes == 1)
            {
                /* 8-bit PCM is unsigned */
                value = ((this.data[at] & 0xFF) - 128) << 8;
            }
            else if (bytes == 2)
            {
                value = (short) ((this.data[at] & 0xFF) | (this.data[at + 1] << 8));
            }
            else if (bytes == 3)
            {
                /* The top byte is not masked, so the sign carries into the int */
                value = ((this.data[at] & 0xFF) | ((this.data[at + 1] & 0xFF) << 8) | (this.data[at + 2] << 16)) >> 8;
            }
            else
            {
                int bits = (this.data[at] & 0xFF) | ((this.data[at + 1] & 0xFF) << 8) | ((this.data[at + 2] & 0xFF) << 16) | (this.data[at + 3] << 24);

                value = isFloat
                    ? Math.round(MathUtils.clamp(Float.intBitsToFloat(bits), -1F, 1F) * Short.MAX_VALUE)
                    : bits >> 16;
            }

            data[i * 2] = (byte) value;
            data[i * 2 + 1] = (byte) (value >> 8);
        }

        wave.lists = this.lists;

        return wave;
    }

    public Wave excerpt(float fromSeconds, float toSeconds)
    {
        Wave dest = this.getBytesPerSample() == 2 ? this : this.convertTo16();
        int start = dest.bytesAt(fromSeconds);
        int end = dest.bytesAt(toSeconds);

        if (end < start)
        {
            int tmp = start;

            start = end;
            end = tmp;
        }

        if (end <= start)
        {
            return new Wave(dest.audioFormat, dest.numChannels, dest.sampleRate, dest.byteRate, dest.blockAlign, dest.bitsPerSample, new byte[0]);
        }

        byte[] out = new byte[end - start];
        Wave wave = new Wave(dest.audioFormat, dest.numChannels, dest.sampleRate, dest.byteRate, dest.blockAlign, dest.bitsPerSample, out);

        System.arraycopy(dest.data, start, out, 0, out.length);
        wave.lists = dest.lists;

        return wave;
    }

    public Wave remove(float fromSeconds, float toSeconds)
    {
        Wave dest = this.getBytesPerSample() == 2 ? this : this.convertTo16();
        int start = dest.bytesAt(fromSeconds);
        int end = dest.bytesAt(toSeconds);

        if (end < start)
        {
            int tmp = start;

            start = end;
            end = tmp;
        }

        if (end <= start)
        {
            return dest;
        }

        byte[] data = new byte[dest.data.length - (end - start)];
        Wave wave = new Wave(dest.audioFormat, dest.numChannels, dest.sampleRate, dest.byteRate, dest.blockAlign, dest.bitsPerSample, data);

        System.arraycopy(dest.data, 0, data, 0, start);
        System.arraycopy(dest.data, end, data, start, dest.data.length - end);
        wave.lists = dest.lists;

        return wave;
    }

    public Wave silence(float duration)
    {
        Wave dest = this.getBytesPerSample() == 2 ? this : this.convertTo16();
        int frame = dest.numChannels * dest.getBytesPerSample();
        int samples = Math.max(0, Math.round(duration * dest.sampleRate));
        byte[] data = new byte[samples * frame];
        Wave wave = new Wave(dest.audioFormat, dest.numChannels, dest.sampleRate, dest.byteRate, dest.blockAlign, dest.bitsPerSample, data);

        wave.lists = dest.lists;

        return wave;
    }

    public Wave insert(Wave other, float time)
    {
        Wave dest = this.getBytesPerSample() == 2 ? this : this.convertTo16();
        Wave source = dest.convert(other);
        int at = dest.bytesAt(time);
        byte[] data = new byte[dest.data.length + source.data.length];

        System.arraycopy(dest.data, 0, data, 0, at);
        System.arraycopy(source.data, 0, data, at, source.data.length);
        System.arraycopy(dest.data, at, data, at + source.data.length, dest.data.length - at);

        Wave wave = new Wave(dest.audioFormat, dest.numChannels, dest.sampleRate, dest.byteRate, dest.blockAlign, dest.bitsPerSample, data);

        wave.lists = dest.lists;

        return wave;
    }

    public Wave gain(float fromSeconds, float toSeconds, float startGain, float endGain)
    {
        Wave dest = this.getBytesPerSample() == 2 ? this : this.convertTo16();
        int start = dest.bytesAt(fromSeconds);
        int end = dest.bytesAt(toSeconds);

        if (end < start)
        {
            int tmp = start;

            start = end;
            end = tmp;
        }

        if (end <= start)
        {
            return dest;
        }

        byte[] data = new byte[dest.data.length];
        int frame = dest.numChannels * dest.getBytesPerSample();
        int span = end - start;

        System.arraycopy(dest.data, 0, data, 0, dest.data.length);

        for (int i = start; i < end; i += frame)
        {
            float t = span <= frame ? 0F : (i - start) / (float) span;
            float g = startGain + (endGain - startGain) * t;

            for (int c = 0; c < dest.numChannels; c++)
            {
                int idx = i + c * 2;

                if (idx + 1 >= end)
                {
                    break;
                }

                int sample = (short) ((data[idx] & 0xFF) | (data[idx + 1] << 8));
                int scaled = Math.round(sample * g);

                scaled = MathUtils.clamp(scaled, Short.MIN_VALUE, Short.MAX_VALUE);
                data[idx] = (byte) scaled;
                data[idx + 1] = (byte) (scaled >> 8);
            }
        }

        Wave wave = new Wave(dest.audioFormat, dest.numChannels, dest.sampleRate, dest.byteRate, dest.blockAlign, dest.bitsPerSample, data);

        wave.lists = dest.lists;

        return wave;
    }

    private int bytesAt(float time)
    {
        int frame = this.numChannels * this.getBytesPerSample();

        if (frame <= 0 || this.data == null)
        {
            return 0;
        }

        int at = ((int) (MathUtils.clamp(time, 0F, this.getDuration()) * this.sampleRate)) * frame;

        return MathUtils.clamp(at, 0, this.data.length);
    }

    private Wave convert(Wave other)
    {
        Wave in = other.getBytesPerSample() == 2 ? other : other.convertTo16();
        int inFrame = in.numChannels * in.getBytesPerSample();
        int inSamples = inFrame <= 0 ? 0 : in.data.length / inFrame;

        if (inSamples <= 0)
        {
            return new Wave(this.audioFormat, this.numChannels, this.sampleRate, this.byteRate, this.blockAlign, this.bitsPerSample, new byte[0]);
        }

        if (in.sampleRate == this.sampleRate && in.numChannels == this.numChannels && in.getBytesPerSample() == this.getBytesPerSample())
        {
            return in;
        }

        int outSamples = Math.max(0, Math.round(inSamples * (this.sampleRate / (float) in.sampleRate)));
        int outFrame = this.numChannels * 2;
        byte[] data = new byte[outSamples * outFrame];
        float ratio = in.sampleRate / (float) this.sampleRate;

        for (int i = 0; i < outSamples; i++)
        {
            float srcIndex = i * ratio;
            int i0 = MathUtils.clamp((int) srcIndex, 0, inSamples - 1);
            int i1 = Math.min(i0 + 1, inSamples - 1);
            float frac = srcIndex - (int) srcIndex;

            if (this.numChannels == 1 && in.numChannels > 1)
            {
                this.write16(data, i, 0, this.mixSample(in, i0, frac, i1));
            }
            else
            {
                for (int ch = 0; ch < this.numChannels; ch++)
                {
                    int inCh = in.numChannels == 1 ? 0 : Math.min(ch, in.numChannels - 1);
                    short s0 = this.read16(in, i0, inCh);
                    short s1 = this.read16(in, i1, inCh);

                    this.write16(data, i, ch, (short) (s0 + (s1 - s0) * frac));
                }
            }
        }

        return new Wave(this.audioFormat, this.numChannels, this.sampleRate, this.byteRate, this.blockAlign, this.bitsPerSample, data);
    }

    private short mixSample(Wave wave, int i0, float frac, int i1)
    {
        int sum0 = 0;
        int sum1 = 0;

        for (int ch = 0; ch < wave.numChannels; ch++)
        {
            sum0 += this.read16(wave, i0, ch);
            sum1 += this.read16(wave, i1, ch);
        }

        float s0 = sum0 / (float) wave.numChannels;
        float s1 = sum1 / (float) wave.numChannels;

        return (short) (s0 + (s1 - s0) * frac);
    }

    private short read16(Wave wave, int sample, int channel)
    {
        int index = (sample * wave.numChannels + channel) * 2;

        if (index < 0 || index + 1 >= wave.data.length)
        {
            return 0;
        }

        return (short) ((wave.data[index] & 0xFF) | (wave.data[index + 1] << 8));
    }

    private void write16(byte[] data, int sample, int channel, short value)
    {
        int index = (sample * this.numChannels + channel) * 2;

        data[index] = (byte) (value & 0xFF);
        data[index + 1] = (byte) (value >> 8);
    }
}