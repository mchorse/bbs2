package mchorse.bbs_mod.utils;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.ui.utils.UIUtils;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryUtil;
import sun.misc.Unsafe;

import java.io.File;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.lang.reflect.Field;
import java.nio.ByteBuffer;
import java.nio.channels.Channels;
import java.nio.channels.WritableByteChannel;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

public class VideoRecorder
{
    private Process process;
    private WritableByteChannel channel;
    private boolean recording;

    private ByteBuffer buffer;
    private int textureId = -1;
    private int counter;

    public int serverTicks;
    public int lastServerTicks;

    /**
     * How many ticks the integrated server has both simulated and force-loaded the surrounding
     * chunks for. The render thread blocks until this catches up to {@link #serverTicks} so it
     * never captures a frame before the server has the terrain ready. Volatile because it is
     * written on the server thread and polled on the render thread.
     */
    public volatile int serverReadyTicks;

    private int[] pbos;
    private int pboIndex;

    public boolean isRecording()
    {
        return this.recording;
    }

    public int getCounter()
    {
        return this.counter;
    }

    public void startRecording(File audioFile, int textureId, int width, int height) throws IOException
    {
        if (this.recording)
        {
            return;
        }

        this.counter = 0;
        this.textureId = textureId;
        this.serverTicks = this.lastServerTicks = this.serverReadyTicks = 0;

        try
        {
            File movies = BBSRendering.getVideoFolder();

            movies.mkdirs();

            Path path = movies.toPath();
            String movieName = StringUtils.createTimestampFilename();
            String params = audioFile == null
                ? BBSSettings.videoArguments.get()
                : BBSSettings.videoArgumentsAudio.get();
            StringBuilder filters = new StringBuilder("vflip");
            float frameRate = (float) BBSRendering.getVideoFrameRate();

            int motionBlur = BBSRendering.getMotionBlur();

            for (int i = 0; i < motionBlur; i++)
            {
                filters.append(",tblend=all_mode=average,framestep=2");
            }

            List<String> args = new ArrayList<>();
            String encoder = FFMpegUtils.getFFMPEG();

            args.add(encoder);

            /* Placeholders are substituted per argument after splitting, because the process
             * gets no shell: quotes would reach ffmpeg literally, and paths may contain spaces */
            for (String arg : params.split(" "))
            {
                if (arg.isEmpty())
                {
                    continue;
                }

                arg = arg.replace("%WIDTH%", String.valueOf(width));
                arg = arg.replace("%HEIGHT%", String.valueOf(height));
                arg = arg.replace("%FPS%", String.valueOf(frameRate));
                arg = arg.replace("%NAME%", movieName);
                arg = arg.replace("%FILTERS%", filters.toString());

                if (audioFile != null)
                {
                    arg = arg.replace("%AUDIO_TRACK%", audioFile.getAbsolutePath());
                }

                args.add(arg);
            }

            System.out.println("Recording video with following arguments: " + args);

            ProcessBuilder builder = new ProcessBuilder(args);
            File log = path.resolve(movieName.concat(".log")).toFile();

            if (!BBSSettings.videoEncoderLog.get())
            {
                log = BBSMod.getSettingsPath("video.log");
            }

            builder.directory(movies);
            builder.redirectErrorStream(true);
            builder.redirectOutput(log);

            this.process = builder.start();

            int size = width * height * 3;

            this.buffer = MemoryUtil.memAlloc(size);

            if (OS.CURRENT == OS.MACOS)
            {
                this.pbos = null;
            }
            else
            {
                this.pbos = new int[2];
                this.pboIndex = 0;

                for (int i = 0; i < 2; i++)
                {
                    this.pbos[i] = GL30.glGenBuffers();

                    GL30.glBindBuffer(GL30.GL_PIXEL_PACK_BUFFER, this.pbos[i]);
                    GL30.glBufferData(GL30.GL_PIXEL_PACK_BUFFER, size, GL30.GL_STREAM_READ);
                }

                GL30.glBindBuffer(GL30.GL_PIXEL_PACK_BUFFER, 0);
            }

            /*
             * Java wraps the process output stream into a BufferedOutputStream,
             *
             * but its little buffer is just slowing everything down with the
             * huge amount of data we're dealing here, so unwrap it with this little
             * hack.
             */
            OutputStream os = this.process.getOutputStream();
            Unsafe unsafe = UnsafeUtils.getUnsafe();

            if (os instanceof FilterOutputStream)
            {
                try
                {
                    Field outField = FilterOutputStream.class.getDeclaredField("out");

                    os = (OutputStream) unsafe.getObject(os, unsafe.objectFieldOffset(outField));
                }
                catch (Exception e)
                {
                    e.printStackTrace();
                }
            }

            this.channel = Channels.newChannel(os);
            this.recording = true;

            UIUtils.playClick(2F);
        }
        catch (IOException | RuntimeException e)
        {
            this.releaseResources(false);

            throw e;
        }
    }

    public void stopRecording()
    {
        if (!this.recording)
        {
            return;
        }

        this.releaseResources(true);

        if (BBSSettings.videoPlaySoundAfterExport.get())
        {
            MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.master(SoundEvents.BLOCK_BELL_USE, 1F));
        }

        if (BBSSettings.videoOpenFolderAfterExport.get())
        {
            File folder = BBSRendering.getVideoFolder();
            MinecraftClient.getInstance().execute(() -> UIUtils.openFolder(folder));
        }
    }

    private void releaseResources(boolean finish)
    {
        this.recording = false;
        this.serverTicks = this.lastServerTicks = this.serverReadyTicks = 0;

        if (this.pbos != null)
        {
            for (int pbo : this.pbos)
            {
                GL30.glDeleteBuffers(pbo);
            }
        }

        this.pbos = null;
        this.textureId = -1;

        if (this.buffer != null)
        {
            MemoryUtil.memFree(this.buffer);

            this.buffer = null;
        }

        try
        {
            if (this.channel != null && this.channel.isOpen())
            {
                this.channel.close();
            }
        }
        catch (IOException ex)
        {
            ex.printStackTrace();
        }
        finally
        {
            this.channel = null;
        }

        try
        {
            if (finish && this.process != null)
            {
                this.process.waitFor(1, TimeUnit.MINUTES);
            }
        }
        catch (InterruptedException ex)
        {
            Thread.currentThread().interrupt();
            ex.printStackTrace();
        }
        finally
        {
            if (this.process != null)
            {
                this.process.destroy();
            }

            this.process = null;
        }
    }

    /**
     * Record a frame
     */
    public void recordFrame()
    {
        if (!this.recording)
        {
            return;
        }

        if (OS.CURRENT == OS.MACOS)
        {
            this.recordFrameDirect();
        }
        else
        {
            this.recordFramePBO();
        }

        this.counter += 1;
    }

    private void recordFramePBO()
    {
        try
        {
            int pbo = this.pboIndex;
            int nextPbo = (this.pboIndex + 1) % this.pbos.length;

            GL30.glPixelStorei(GL30.GL_PACK_ALIGNMENT, 1);
            GL30.glBindBuffer(GL30.GL_PIXEL_PACK_BUFFER, this.pbos[pbo]);
            GL30.glBindTexture(GL30.GL_TEXTURE_2D, this.textureId);
            GL30.glGetTexImage(GL30.GL_TEXTURE_2D, 0, GL30.GL_BGR, GL30.GL_UNSIGNED_BYTE, 0);

            GL30.glBindBuffer(GL30.GL_PIXEL_PACK_BUFFER, this.pbos[nextPbo]);

            ByteBuffer mappedBuffer = GL30.glMapBuffer(GL30.GL_PIXEL_PACK_BUFFER, GL30.GL_READ_ONLY);

            if (mappedBuffer != null && this.counter != 0)
            {
                this.channel.write(mappedBuffer);
            }

            GL30.glUnmapBuffer(GL30.GL_PIXEL_PACK_BUFFER);
            GL30.glBindBuffer(GL30.GL_PIXEL_PACK_BUFFER, 0);

            this.pboIndex = nextPbo;
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }
    }

    private void recordFrameDirect()
    {
        this.buffer.clear();

        GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 1);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, this.textureId);
        GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL12.GL_BGR, GL11.GL_UNSIGNED_BYTE, this.buffer);
        this.buffer.rewind();

        try
        {
            this.channel.write(this.buffer);
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }
    }
}
