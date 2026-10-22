package mchorse.bbs_mod.utils;

import org.lwjgl.opengl.GL21;

import org.lwjgl.opengl.GL15;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.ui.utils.UIUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.init.SoundEvents;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;
import mchorse.bbs_mod.utils.NativeBuffers;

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
    private volatile boolean recording;

    private ByteBuffer buffer;
    private int textureId = -1;
    private int counter;

    public volatile int serverTicks;
    public volatile int lastServerTicks;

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

            this.buffer = NativeBuffers.memAlloc(size);

            if (OS.CURRENT == OS.MACOS)
            {
                this.pbos = null;
            }
            else
            {
                this.pbos = new int[2];
                this.pboIndex = 0;
                int previousPackBuffer = GL11.glGetInteger(GL21.GL_PIXEL_PACK_BUFFER_BINDING);

                try
                {
                    for (int i = 0; i < 2; i++)
                    {
                        this.pbos[i] = GL15.glGenBuffers();

                        GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, this.pbos[i]);
                        GL15.glBufferData(GL21.GL_PIXEL_PACK_BUFFER, size, GL15.GL_STREAM_READ);
                    }
                }
                finally
                {
                    GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, previousPackBuffer);
                }
            }

            /*
             * Java wraps the process output stream into a BufferedOutputStream,
             *
             * but its little buffer is just slowing everything down with the
             * huge amount of data we're dealing here, so unwrap it with this little
             * hack.
             */
            OutputStream os = this.process.getOutputStream();

            if (os instanceof FilterOutputStream)
            {
                try
                {
                    Field outField = FilterOutputStream.class.getDeclaredField("out");

                    os = (OutputStream) UnsafeUtils.getField(os, outField);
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
            Minecraft.getMinecraft().getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(SoundEvents.BLOCK_NOTE_BELL, 1F));
        }

        if (BBSSettings.videoOpenFolderAfterExport.get())
        {
            File folder = BBSRendering.getVideoFolder();
            Minecraft.getMinecraft().addScheduledTask(() -> UIUtils.openFolder(folder));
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
                GL15.glDeleteBuffers(pbo);
            }
        }

        this.pbos = null;
        this.textureId = -1;

        if (this.buffer != null)
        {
            NativeBuffers.memFree(this.buffer);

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

        int previousTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        int previousPackBuffer = GL11.glGetInteger(GL21.GL_PIXEL_PACK_BUFFER_BINDING);
        int previousPackAlignment = GL11.glGetInteger(GL11.GL_PACK_ALIGNMENT);

        try
        {
            GlStateManager.bindTexture(this.textureId);
            GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 1);

            if (OS.CURRENT == OS.MACOS)
            {
                GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
                this.recordFrameDirect();
            }
            else
            {
                this.recordFramePBO();
            }
        }
        finally
        {
            GlStateManager.bindTexture(previousTexture);
            GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, previousPackBuffer);
            GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, previousPackAlignment);
        }

        this.counter += 1;
    }

    private void recordFramePBO()
    {
        try
        {
            int pbo = this.pboIndex;
            int nextPbo = (this.pboIndex + 1) % this.pbos.length;

            GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, this.pbos[pbo]);
            GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL12.GL_BGR, GL11.GL_UNSIGNED_BYTE, 0);

            GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, this.pbos[nextPbo]);

            ByteBuffer mappedBuffer = GL15.glMapBuffer(GL21.GL_PIXEL_PACK_BUFFER, GL15.GL_READ_ONLY, null);

            if (mappedBuffer != null)
            {
                try
                {
                    if (this.counter != 0)
                    {
                        this.channel.write(mappedBuffer);
                    }
                }
                finally
                {
                    GL15.glUnmapBuffer(GL21.GL_PIXEL_PACK_BUFFER);
                }
            }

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
