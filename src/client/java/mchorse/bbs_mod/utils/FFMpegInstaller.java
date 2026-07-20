package mchorse.bbs_mod.utils;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.MinecraftClient;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Enumeration;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Downloads a pinned FFmpeg build, verifies its checksum, extracts just the
 * ffmpeg binary into BBS' settings folder (see {@link FFMpegUtils#getManagedFile()}),
 * and points the encoder path setting at it. This spares Windows users from ever
 * visiting the ffmpeg website, picking a build, extracting it and copying paths
 * around.
 *
 * The download runs on its own thread. UI code polls the phase and progress
 * through the volatile getters (see UIFFMpegOverlayPanel), so no callbacks need
 * to be marshaled between threads.
 */
public class FFMpegInstaller implements Runnable
{
    /**
     * SHA-256 of the pinned build the "bbs.ui.ffmpeg.url" language string points
     * at. Gyan's versioned release packages stay up indefinitely (unlike the
     * moving "release-essentials" alias or BtbN's pruned autobuilds), and the
     * essentials build has everything BBS' default arguments need (libx264 +
     * aac). To move to another build, replace the URL in BOTH language files
     * and this SHA-256 together — the checksum is what keeps a stale or
     * tampered URL from installing a wrong binary.
     */
    public static final String DOWNLOAD_SHA256 = "16b3314e8d6b8799411840547c0c8fa35786d30136c02be09db76b40f6eb72e8";

    /**
     * Background color of the persistent progress notification. Must be distinct
     * from the notifyInfo/Success/Error colors, since notifyOrUpdate coalesces
     * notifications by their background.
     */
    public static final int NOTIFICATION_COLOR = Colors.ACTIVE;

    private static volatile FFMpegInstaller current;

    /* Whether the current installation's final outcome was already announced */
    private static boolean notified;

    private volatile Phase phase = Phase.DOWNLOADING;
    private volatile long downloaded;
    private volatile long total = -1L;
    private volatile IKey error = IKey.EMPTY;
    private volatile boolean cancelled;

    public static FFMpegInstaller getCurrent()
    {
        return current;
    }

    /**
     * Start an installation, or return the one already in progress (so a
     * reopened overlay panel can attach to a running download instead of
     * kicking off a second one).
     */
    public static synchronized FFMpegInstaller start()
    {
        if (current == null || current.isFinished())
        {
            current = new FFMpegInstaller();
            notified = false;

            new Thread(current, "BBS ffmpeg installer").start();
        }

        return current;
    }

    /**
     * Notification pump, ticked from BBSModClient's client tick handler. The
     * download outlives the overlay panel that started it, so this keeps a
     * persistent progress notification up in whatever BBS menu is currently
     * open, and announces the final outcome once — even when the installation
     * finished while no menu was around to see it.
     */
    public static void update()
    {
        FFMpegInstaller installer = current;

        if (installer == null || notified)
        {
            return;
        }

        UIBaseMenu menu = UIScreen.getCurrentMenu();

        if (menu == null)
        {
            return;
        }

        if (!installer.isFinished())
        {
            if (installer.cancelled)
            {
                menu.context.dismiss(NOTIFICATION_COLOR);

                return;
            }

            IKey message = installer.phase == Phase.EXTRACTING
                ? UIKeys.GENERAL_FFMPEG_EXTRACTING
                : UIKeys.GENERAL_FFMPEG_DOWNLOADING.format(installer.getProgressLabel());

            menu.context.notifyOrUpdate(message, NOTIFICATION_COLOR);
        }
        else
        {
            notified = true;

            menu.context.dismiss(NOTIFICATION_COLOR);

            if (installer.cancelled)
            {
                return;
            }

            if (installer.phase == Phase.DONE)
            {
                menu.context.notifySuccess(UIKeys.GENERAL_FFMPEG_SUCCESS);
            }
            else
            {
                menu.context.notifyError(UIKeys.GENERAL_FFMPEG_FAILED.format(installer.getError().get()));
            }
        }
    }

    public Phase getPhase()
    {
        return this.phase;
    }

    public IKey getError()
    {
        return this.error;
    }

    public boolean isFinished()
    {
        return this.phase == Phase.DONE || this.phase == Phase.FAILED;
    }

    public float getProgress()
    {
        if (this.phase == Phase.DOWNLOADING)
        {
            return this.total > 0 ? this.downloaded / (float) this.total : 0F;
        }

        return 1F;
    }

    public String getProgressLabel()
    {
        double downloaded = this.downloaded / 1048576D;

        if (this.total > 0)
        {
            return String.format("%.1f / %.1f MB", downloaded, this.total / 1048576D);
        }

        return String.format("%.1f MB", downloaded);
    }

    public void cancel()
    {
        this.cancelled = true;
    }

    @Override
    public void run()
    {
        File target = FFMpegUtils.getManagedFile();
        File folder = target.getParentFile();
        File zip = new File(folder, "ffmpeg-download.tmp");

        folder.mkdirs();

        try
        {
            this.download(zip);

            this.phase = Phase.EXTRACTING;

            this.extract(zip, target);

            if (!FFMpegUtils.executeBinary(target.getAbsolutePath(), folder, "-version"))
            {
                throw new IOException("installed ffmpeg binary failed to run");
            }

            String path = target.getAbsolutePath();

            MinecraftClient.getInstance().execute(() -> BBSSettings.videoEncoderPath.set(path));

            this.phase = Phase.DONE;
        }
        catch (Exception e)
        {
            e.printStackTrace();

            if (this.error == IKey.EMPTY)
            {
                this.error = IKey.constant(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
            }

            this.phase = Phase.FAILED;
        }
        finally
        {
            zip.delete();
        }
    }

    private void download(File zip) throws Exception
    {
        HttpClient client = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(15))
            .build();
        HttpRequest request = HttpRequest.newBuilder(URI.create(UIKeys.GENERAL_FFMPEG_URL.get())).GET().build();
        HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());

        if (response.statusCode() != 200)
        {
            throw new IOException("HTTP " + response.statusCode());
        }

        this.total = response.headers().firstValueAsLong("Content-Length").orElse(-1L);

        MessageDigest digest = MessageDigest.getInstance("SHA-256");

        try (
            InputStream in = response.body();
            FileOutputStream out = new FileOutputStream(zip)
        )
        {
            byte[] buffer = new byte[65536];
            int read;

            while ((read = in.read(buffer)) != -1)
            {
                if (this.cancelled)
                {
                    throw new IOException("cancelled");
                }

                digest.update(buffer, 0, read);
                out.write(buffer, 0, read);

                this.downloaded += read;
            }
        }

        String hash = toHex(digest.digest());

        if (!hash.equalsIgnoreCase(DOWNLOAD_SHA256))
        {
            this.error = UIKeys.GENERAL_FFMPEG_CHECKSUM;

            throw new IOException("SHA-256 mismatch: " + hash);
        }
    }

    private void extract(File zip, File target) throws Exception
    {
        try (ZipFile zipFile = new ZipFile(zip))
        {
            ZipEntry binary = null;
            Enumeration<? extends ZipEntry> entries = zipFile.entries();

            while (entries.hasMoreElements())
            {
                ZipEntry entry = entries.nextElement();
                String name = entry.getName().replace('\\', '/');

                if (!entry.isDirectory() && (name.endsWith("bin/ffmpeg.exe") || name.equals("ffmpeg.exe")))
                {
                    binary = entry;

                    break;
                }
            }

            if (binary == null)
            {
                throw new IOException("ffmpeg.exe wasn't found in the downloaded archive");
            }

            try (InputStream in = zipFile.getInputStream(binary))
            {
                Files.copy(in, target.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    private static String toHex(byte[] bytes)
    {
        StringBuilder builder = new StringBuilder(bytes.length * 2);

        for (byte b : bytes)
        {
            int value = b & 0xFF;

            if (value < 16)
            {
                builder.append('0');
            }

            builder.append(Integer.toHexString(value));
        }

        return builder.toString();
    }

    public static enum Phase
    {
        DOWNLOADING, EXTRACTING, DONE, FAILED
    }
}
