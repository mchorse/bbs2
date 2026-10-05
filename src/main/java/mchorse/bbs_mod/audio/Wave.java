package mchorse.bbs_mod.audio;

import mchorse.bbs_mod.audio.wav.WaveList;
import mchorse.bbs_mod.utils.MathUtils;
import org.lwjgl.openal.AL10;
import mchorse.bbs_mod.utils.NativeBuffers;

import java.nio.ByteBuffer;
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
        final int bytes = 16 / 8;

        int c = this.data.length / this.numChannels / this.getBytesPerSample();
        int byteRate = this.sampleRate * this.numChannels * bytes;
        byte[] data = new byte[c * this.numChannels * bytes];
        boolean isFloat = this.getBytesPerSample() == 4;

        Wave wave = new Wave(this.audioFormat, this.numChannels, this.sampleRate, byteRate, bytes * this.numChannels, 16, data);

        ByteBuffer sample = NativeBuffers.memAlloc(4);
        ByteBuffer dataBuffer = NativeBuffers.memAlloc(data.length);

        for (int i = 0; i < c * this.numChannels; i++)
        {
            sample.clear();

            for (int j = 0; j < this.getBytesPerSample(); j++)
            {
                sample.put(this.data[i * this.getBytesPerSample() + j]);
            }

            if (isFloat)
            {
                sample.flip();
                float floatValue = sample.getFloat();

                /* Bit depth conversion for float */
                floatValue = Math.max(-1.0f, Math.min(1.0f, floatValue));
                dataBuffer.putShort((short) (floatValue * Short.MAX_VALUE));
            }
            else
            {
                sample.put((byte) 0);
                sample.flip();
                int intValue = sample.getInt();
                
                /* Bit depth conversion for integer */
                if (this.bitsPerSample == 24)
                {
                    double scaledValue = intValue / 8388608.0 * Short.MAX_VALUE;

                    dataBuffer.putShort((short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, (long) scaledValue)));
                }
                else if (this.bitsPerSample == 32)
                {
                    double scaledValue = intValue / 2147483648.0 * Short.MAX_VALUE;

                    dataBuffer.putShort((short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, (long) scaledValue)));
                }
                else
                {
                    double maxOriginalValue = Math.pow(2, this.bitsPerSample - 1) - 1;
                    double scaledValue = intValue / maxOriginalValue * Short.MAX_VALUE;

                    dataBuffer.putShort((short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, (long) scaledValue)));
                }
            }
        }

        dataBuffer.flip();
        dataBuffer.get(data);

        NativeBuffers.memFree(sample);
        NativeBuffers.memFree(dataBuffer);

        wave.lists = this.lists;

        return wave;
    }

    /**
     * Improved sample rate conversion with linear interpolation
     * Reduces aliasing distortion and frequency loss during audio mixing
     * Fixed stereo to mono conversion and sample position calculation
     */
    public void add(ByteBuffer buffer, Wave wave, float offset, float shift, float duration)
    {
        this.add(buffer, wave, offset, shift, duration, 1F);
    }

    public void add(ByteBuffer buffer, Wave wave, float offset, float shift, float duration, float gain)
    {
        int waveStart = this.truncate((int) (shift * wave.byteRate));
        int start = this.truncate((int) (offset * this.byteRate));
        int end = this.truncate((int) ((offset + duration) * this.byteRate));

        end = this.truncate(Math.min(end, this.data.length));

        /* Calculate sample rate ratio for conversion */
        float ratio = (float) wave.sampleRate / (float) this.sampleRate;
        
        
        /* Use linear interpolation for better quality when sample rates differ */
        boolean useLinearInterpolation = Math.abs(ratio - 1.0f) > 0.01f;

        /* Calculate step size based on channel count and sample rate ratio */
        int targetStep = this.numChannels * this.getBytesPerSample();
        int sourceStep = wave.numChannels * wave.getBytesPerSample();

        for (int i = 0; start + i < end; i += targetStep)
        {
            /* Fixed sample position calculation to prevent duration doubling
             * Account for channel count difference in stereo to mono conversion */
            float sampleIndex = (i / targetStep) * ratio;
            float exactPos = waveStart + sampleIndex * sourceStep;
            int a = this.truncate((int) exactPos);
            int b = start + i;

            /* Ensure we don't go beyond the source audio data range */
            int requiredSourceBytes = useLinearInterpolation ? sourceStep * 2 : sourceStep;

            if (a + requiredSourceBytes - 1 >= wave.data.length)
            {
                break;
            }

            /* Ensure we don't go beyond the target audio data range */
            if (b + targetStep - 1 >= this.data.length)
            {
                break;
            }

            int waveShort;
            
            if (useLinearInterpolation)
            {
                /* Linear interpolation for better sample rate conversion */
                waveShort = this.getLinearInterpolatedSample(wave, exactPos);
            }
            else
            {
                /* Direct sample access when sample rates match
                 * Handle stereo to mono conversion by averaging channels */
                if (wave.numChannels == 2 && this.numChannels == 1)
                {
                    /* Stereo to mono conversion: average left and right channels */
                    buffer.position(0);
                    buffer.put(wave.data[a]);
                    buffer.put(wave.data[a + 1]);

                    short leftSample = buffer.getShort(0);
                    
                    buffer.position(0);
                    buffer.put(wave.data[a + 2]);
                    buffer.put(wave.data[a + 3]);

                    short rightSample = buffer.getShort(0);
                    
                    waveShort = (leftSample + rightSample) / 2;
                }
                else
                {
                    /* Direct sample access for same channel configuration */
                    buffer.position(0);
                    buffer.put(wave.data[a]);
                    buffer.put(wave.data[a + 1]);
                    waveShort = buffer.getShort(0);
                }
            }

            buffer.position(0);
            buffer.put(this.data[b]);
            buffer.put(this.data[b + 1]);

            int bytesShort = buffer.getShort(0);
            
            /* Improved audio mixing algorithm with smart volume normalization
             * Convert to float for precise calculations */
            float waveFloat = waveShort / (float) Short.MAX_VALUE * gain;
            float bytesFloat = bytesShort / (float) Short.MAX_VALUE;
            
            /* Calculate sum and check for clipping */
            float sum = waveFloat + bytesFloat;
            
            /* Apply smart normalization only when clipping would occur */
            float mixedFloat;

            if (sum > 1F || sum < -1F)
            {
                /* Dynamic normalization to preserve as much volume as possible */
                float absSum = Math.abs(sum);
                float normalizationFactor = 1F / absSum;

                /* Slight headroom */
                mixedFloat = sum * normalizationFactor * 0.95F;
            }
            else
            {
                /* No clipping, use direct sum to preserve volume */
                mixedFloat = sum;
            }
            
            /* Convert back to short */
            int finalShort = (int) (mixedFloat * Short.MAX_VALUE);

            buffer.putShort(0, (short) MathUtils.clamp(finalShort, Short.MIN_VALUE, Short.MAX_VALUE));

            this.data[b + 1] = buffer.get(1);
            this.data[b] = buffer.get(0);
        }
        
    }
    
    /**
     * Linear interpolation between samples for high-quality sample rate conversion
     * Reduces aliasing and preserves high-frequency content better than nearest neighbor
     * Fixed fraction calculation and stereo to mono handling
     */
    private int getLinearInterpolatedSample(Wave wave, float exactPos)
    {
        int bytesPerSample = wave.getBytesPerSample();
        int sourceStep = wave.numChannels * bytesPerSample;
        
        /* Calculate base index aligned to sample boundaries */
        int baseIndex = this.truncate((int) exactPos);
        /* Fixed fraction calculation to account for actual sample size */
        float fraction = (exactPos - baseIndex) / sourceStep;

        /* Ensure we have valid sample positions */
        int requiredBytes = sourceStep * 2; // Need two samples for interpolation

        if (baseIndex + requiredBytes - 1 >= wave.data.length || baseIndex < 0)
        {
            /* Return silence if out of bounds */
            return 0;
        }

        /* Get the two surrounding samples for interpolation */
        ByteBuffer buffer = NativeBuffers.memAlloc(4);
        
        /* First sample (handle stereo to mono conversion if needed) */
        buffer.position(0);

        short sample1;

        if (wave.numChannels == 2 && this.numChannels == 1)
        {
            /* Stereo to mono: average left and right channels */
            buffer.put(wave.data[baseIndex]);
            buffer.put(wave.data[baseIndex + 1]);

            short leftSample1 = buffer.getShort(0);
            
            buffer.position(0);
            buffer.put(wave.data[baseIndex + 2]);
            buffer.put(wave.data[baseIndex + 3]);

            short rightSample1 = buffer.getShort(0);
            
            sample1 = (short) ((leftSample1 + rightSample1) / 2);
        }
        else
        {
            /* Direct sample access */
            buffer.put(wave.data[baseIndex]);
            buffer.put(wave.data[baseIndex + 1]);

            sample1 = buffer.getShort(0);
        }
        
        /* Second sample (handle stereo to mono conversion if needed) */
        buffer.position(0);

        int nextSampleIndex = baseIndex + sourceStep;
        short sample2;

        if (wave.numChannels == 2 && this.numChannels == 1)
        {
            /* Stereo to mono: average left and right channels */
            buffer.put(wave.data[nextSampleIndex]);
            buffer.put(wave.data[nextSampleIndex + 1]);

            short leftSample2 = buffer.getShort(0);
            
            buffer.position(0);
            buffer.put(wave.data[nextSampleIndex + 2]);
            buffer.put(wave.data[nextSampleIndex + 3]);

            short rightSample2 = buffer.getShort(0);
            
            sample2 = (short) ((leftSample2 + rightSample2) / 2);
        }
        else
        {
            /* Direct sample access */
            buffer.put(wave.data[nextSampleIndex]);
            buffer.put(wave.data[nextSampleIndex + 1]);

            sample2 = buffer.getShort(0);
        }
        
        NativeBuffers.memFree(buffer);
        
        /* Linear interpolation: sample1 + (sample2 - sample1) * fraction */
        float interpolated = sample1 + (sample2 - sample1) * fraction;

        return (int) MathUtils.clamp(interpolated, Short.MIN_VALUE, Short.MAX_VALUE);
    }

    private int truncate(int offset)
    {
        return offset - offset % 2;
    }

    /**
     * Creates a mono excerpt (copy) of this Wave in the time range [fromSeconds, toSeconds).
     * - Clamps out-of-bounds times to [0, duration]
     * - If the clamped range is empty, returns an empty Wave (same format, empty data)
     * - Assumes PCM-like layout and mono; does not handle stereo/channel remapping
     */
    public Wave excerptMono(float fromSeconds, float toSeconds)
    {
        float duration = this.getDuration();
        float from = MathUtils.clamp(fromSeconds, 0F, duration);
        float to = MathUtils.clamp(toSeconds, 0F, duration);

        if (to < from)
        {
            float tmp = from;

            from = to;
            to = tmp;
        }

        int bps = this.getBytesPerSample();

        if (to <= from || this.data == null || this.data.length == 0 || bps <= 0)
        {
            Wave empty = new Wave(this.audioFormat, 1, this.sampleRate, this.byteRate, this.blockAlign, this.bitsPerSample, new byte[0]);

            empty.lists = this.lists;

            return empty;
        }

        int fromSample = (int) Math.floor(from * this.sampleRate);
        int toSample = (int) Math.ceil(to * this.sampleRate);
        int startByte = fromSample * bps;
        int endByte = toSample * bps;

        startByte = MathUtils.clamp(startByte, 0, this.data.length);
        endByte = MathUtils.clamp(endByte, 0, this.data.length);

        startByte -= startByte % bps;
        endByte -= endByte % bps;

        if (endByte <= startByte)
        {
            Wave empty = new Wave(this.audioFormat, 1, this.sampleRate, this.byteRate, this.blockAlign, this.bitsPerSample, new byte[0]);

            empty.lists = this.lists;

            return empty;
        }

        byte[] out = new byte[endByte - startByte];
        Wave copy = new Wave(this.audioFormat, 1, this.sampleRate, this.sampleRate * bps, bps, this.bitsPerSample, out);

        System.arraycopy(this.data, startByte, out, 0, out.length);

        copy.lists = this.lists;

        return copy;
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