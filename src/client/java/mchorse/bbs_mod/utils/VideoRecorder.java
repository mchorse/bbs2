package mchorse.bbs_mod.utils;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.graphics.texture.OpenGLTextures;
import mchorse.bbs_mod.graphics.texture.Texture;
import com.mojang.renderpearl.backend.opengl.GlStateManager;
import mchorse.bbs_mod.ui.utils.UIUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryUtil;
import sun.misc.Unsafe;

import java.io.File;
import java.io.FileOutputStream;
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
    private Texture texture;
    private int width;
    private int height;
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
    private int pendingPbo = -1;

    public boolean isRecording()
    {
        return this.recording;
    }

    public int getCounter()
    {
        return this.counter;
    }

    public void startRecording(File audioFile, Texture texture, int width, int height) throws IOException
    {
        if (this.recording)
        {
            return;
        }

        this.counter = 0;
        this.texture = texture;
        this.width = width;
        this.height = height;
        this.pendingPbo = -1;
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

            int size = Math.multiplyExact(Math.multiplyExact(width, height), 3);

            this.buffer = MemoryUtil.memAlloc(size);

            if (OS.CURRENT == OS.MACOS)
            {
                this.pbos = null;
            }
            else
            {
                this.pbos = new int[2];
                this.pboIndex = 0;

                int previous = GL11.glGetInteger(GL30.GL_PIXEL_PACK_BUFFER_BINDING);

                try
                {
                    for (int i = 0; i < this.pbos.length; i++)
                    {
                        this.pbos[i] = GL30.glGenBuffers();

                        GlStateManager._glBindBuffer(GL30.GL_PIXEL_PACK_BUFFER, this.pbos[i]);
                        GL30.glBufferData(GL30.GL_PIXEL_PACK_BUFFER, size, GL30.GL_STREAM_READ);
                    }
                }
                finally
                {
                    GlStateManager._glBindBuffer(GL30.GL_PIXEL_PACK_BUFFER, previous);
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

            /* Java 25 process pipes subclass FileOutputStream, so Channels.newChannel would copy frames through an 8 KB array. */
            this.channel = os instanceof FileOutputStream stream ? stream.getChannel() : Channels.newChannel(os);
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
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BELL_BLOCK, 1F));
        }

        if (BBSSettings.videoOpenFolderAfterExport.get())
        {
            File folder = BBSRendering.getVideoFolder();
            Minecraft.getInstance().execute(() -> UIUtils.openFolder(folder));
        }
    }

    private void releaseResources(boolean finish)
    {
        this.recording = false;
        this.serverTicks = this.lastServerTicks = this.serverReadyTicks = 0;

        if (finish && this.pendingPbo >= 0)
        {
            try
            {
                this.writePbo(this.pendingPbo);
            }
            catch (IOException | RuntimeException e)
            {
                e.printStackTrace();
            }
        }

        this.pendingPbo = -1;

        if (this.pbos != null)
        {
            for (int pbo : this.pbos)
            {
                GL30.glDeleteBuffers(pbo);
            }
        }

        this.pbos = null;
        this.texture = null;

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

        try
        {
            if (this.texture.width != this.width || this.texture.height != this.height)
            {
                throw new IllegalStateException("Capture dimensions changed while recording");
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
        catch (IOException | RuntimeException e)
        {
            e.printStackTrace();
            this.stopRecording();
        }
    }

    private void recordFramePBO() throws IOException
    {
        int pbo = this.pbos[this.pboIndex];

        OpenGLTextures.readBGR(this.texture.getTexture(), pbo, null);

        if (this.pendingPbo >= 0)
        {
            int previous = this.pendingPbo;

            this.pendingPbo = -1;
            this.writePbo(previous);
        }

        this.pendingPbo = pbo;
        this.pboIndex = (this.pboIndex + 1) % this.pbos.length;
    }

    private void writePbo(int pbo) throws IOException
    {
        int previous = GL11.glGetInteger(GL30.GL_PIXEL_PACK_BUFFER_BINDING);

        try
        {
            GlStateManager._glBindBuffer(GL30.GL_PIXEL_PACK_BUFFER, pbo);

            ByteBuffer mapped = GL30.glMapBuffer(GL30.GL_PIXEL_PACK_BUFFER, GL30.GL_READ_ONLY);

            if (mapped == null)
            {
                throw new IOException("Unable to read video frame from the GPU");
            }

            try
            {
                this.writeFrame(mapped);
            }
            finally
            {
                GL30.glUnmapBuffer(GL30.GL_PIXEL_PACK_BUFFER);
            }
        }
        finally
        {
            GlStateManager._glBindBuffer(GL30.GL_PIXEL_PACK_BUFFER, previous);
        }
    }

    private void recordFrameDirect() throws IOException
    {
        this.buffer.clear();
        OpenGLTextures.readBGR(this.texture.getTexture(), 0, this.buffer);
        this.writeFrame(this.buffer);
    }

    private void writeFrame(ByteBuffer frame) throws IOException
    {
        while (frame.hasRemaining())
        {
            this.channel.write(frame);
        }
    }
}
