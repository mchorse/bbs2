package mchorse.bbs_mod.ui.film.audio;

import mchorse.bbs_mod.audio.Wave;
import org.lwjgl.BufferUtils;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.ALC11;
import org.lwjgl.openal.ALCdevice;
import java.util.Arrays;
import java.util.ArrayList;
import java.nio.IntBuffer;
import mchorse.bbs_mod.utils.NativeBuffers;

import java.nio.ByteBuffer;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

public class OpenALRecorder implements Runnable
{
    private static final int SAMPLE_RATE = 44100;
    private static final int FORMAT = AL10.AL_FORMAT_MONO16;
    private static final int BUFFER_SAMPLES = SAMPLE_RATE;

    private static final String OPENAL_SOFT_PREFIX = "OpenAL Soft on ";

    private static final int WAVEFORM_RESOLUTION = 256;
    private static final int WAVEFORM_POINTS_PER_POLL = 8;

    private String device;
    private ALCdevice captureDevice;
    private final IntBuffer availableSamples = BufferUtils.createIntBuffer(1);
    private ByteBuffer buffer;
    private volatile boolean running = true;
    private volatile boolean cancelled;
    private Consumer<Wave> consumer;
    private long startTime;
    private volatile float volume;

    private final float[] waveformPeak = new float[WAVEFORM_RESOLUTION];
    private final float[] waveformAverage = new float[WAVEFORM_RESOLUTION];
    private int waveformHead;

    public static List<String> listCaptureDevices()
    {
        String devices = ALC10.alcGetString(null, ALC11.ALC_CAPTURE_DEVICE_SPECIFIER);

        return devices == null || devices.isEmpty() ? Collections.emptyList() : new ArrayList<>(Arrays.asList(devices.split("\u0000")));
    }

    public static String defaultCaptureDevice()
    {
        String s = ALC10.alcGetString(null, ALC11.ALC_CAPTURE_DEFAULT_DEVICE_SPECIFIER);

        return s == null ? "" : s;
    }

    public static String displayName(String deviceName)
    {
        if (deviceName != null && deviceName.startsWith(OPENAL_SOFT_PREFIX))
        {
            return deviceName.substring(OPENAL_SOFT_PREFIX.length());
        }

        return deviceName;
    }

    public OpenALRecorder(String device, Consumer<Wave> consumer)
    {
        this.device = device;
        this.consumer = consumer;
    }

    public void stop()
    {
        this.running = false;
    }

    public void cancel()
    {
        this.cancelled = true;
        this.running = false;
    }

    public long getTime()
    {
        return System.currentTimeMillis() - this.startTime;
    }

    public float getVolume()
    {
        return this.volume;
    }

    public synchronized float[][] getWaveform(float[][] out)
    {
        int n = this.waveformPeak.length;

        if (out == null || out.length != 2 || out[0].length != n)
        {
            out = new float[][] { new float[n], new float[n] };
        }

        for (int i = 0; i < n; i++)
        {
            int idx = (this.waveformHead + i) % n;

            out[0][i] = this.waveformPeak[idx];
            out[1][i] = this.waveformAverage[idx];
        }

        return out;
    }

    private synchronized void captureWaveform(ByteBuffer chunk, int available)
    {
        int per = Math.max(1, available / WAVEFORM_POINTS_PER_POLL);

        for (int p = 0; p < WAVEFORM_POINTS_PER_POLL; p++)
        {
            int start = p * per;
            int end = p == WAVEFORM_POINTS_PER_POLL - 1 ? available : Math.min(available, start + per);
            float peak = 0F;
            float sum = 0F;
            int count = 0;

            for (int i = start; i < end; i++)
            {
                float sample = Math.abs(chunk.getShort(i * 2) / 32768F);

                peak = Math.max(peak, sample);
                sum += sample;
                count++;
            }

            this.waveformPeak[this.waveformHead] = peak;
            this.waveformAverage[this.waveformHead] = count > 0 ? sum / count : 0F;
            this.waveformHead = (this.waveformHead + 1) % this.waveformPeak.length;
        }
    }

    public void init()
    {
        String defaultDeviceName = ALC10.alcGetString(null, ALC11.ALC_CAPTURE_DEFAULT_DEVICE_SPECIFIER);

        if (defaultDeviceName == null)
        {
            throw new IllegalStateException("No capture devices available.");
        }

        if (this.device != null && !this.device.isEmpty())
        {
            defaultDeviceName = this.device;
        }

        this.captureDevice = ALC11.alcCaptureOpenDevice(defaultDeviceName, SAMPLE_RATE, FORMAT, BUFFER_SAMPLES);

        if (this.captureDevice == null)
        {
            throw new RuntimeException("Failed to open capture device.");
        }

        ALC11.alcCaptureStart(this.captureDevice);

        this.buffer = NativeBuffers.memAlloc(SAMPLE_RATE * 2);
        this.startTime = System.currentTimeMillis();
    }

    public void pollAndProcess()
    {
        this.availableSamples.clear();
        ALC10.alcGetInteger(this.captureDevice, ALC11.ALC_CAPTURE_SAMPLES, this.availableSamples);

        int available = this.availableSamples.get(0);

        if (available > 0)
        {
            if (this.buffer.position() + available * 2 > this.buffer.capacity())
            {
                ByteBuffer newBuffer = NativeBuffers.memAlloc(Math.max(this.buffer.capacity() * 2, this.buffer.position() + available * 2));

                this.buffer.flip();
                newBuffer.put(this.buffer);
                NativeBuffers.memFree(this.buffer);

                this.buffer = newBuffer;
            }

            ByteBuffer buffer = BufferUtils.createByteBuffer(available * 2);

            ALC11.alcCaptureSamples(this.captureDevice, buffer, available);
            this.buffer.put(buffer);

            this.volume = 0F;

            for (int i = 0; i < available; i++)
            {
                this.volume = Math.max(Math.abs(buffer.getShort(i * 2) / 32768F), this.volume);
            }

            this.captureWaveform(buffer, available);
        }
    }

    public void cleanup()
    {
        try
        {
            if (this.captureDevice != null)
            {
                ALC11.alcCaptureStop(this.captureDevice);
                ALC11.alcCaptureCloseDevice(this.captureDevice);
                this.captureDevice = null;
            }

            if (this.buffer != null && !this.cancelled && this.consumer != null)
            {
                this.buffer.flip();

                byte[] pcm = new byte[this.buffer.limit()];

                this.buffer.get(pcm);
                this.consumer.accept(new Wave(1, 1, SAMPLE_RATE, 16, pcm));
            }
        }
        finally
        {
            if (this.buffer != null)
            {
                NativeBuffers.memFree(this.buffer);
                this.buffer = null;
            }
        }
    }

    @Override
    public void run()
    {
        try
        {
            this.init();

            while (this.running)
            {
                this.pollAndProcess();
                Thread.sleep(50);
            }

            this.pollAndProcess();
        }
        catch (InterruptedException e)
        {
            this.cancelled = true;
            Thread.currentThread().interrupt();
        }
        finally
        {
            this.running = false;
            this.cleanup();
        }
    }
}
