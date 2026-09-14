package mchorse.bbs_mod.utils;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.channels.FileChannel;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

public class AtomicFileWriter
{
    public static void write(File file, Writer writer) throws IOException
    {
        Path target = file.toPath().toAbsolutePath();
        Path directory = target.getParent();

        createDirectories(directory);

        Path temporary = Files.createTempFile(directory, ".bbs-", ".tmp");

        try
        {
            try (FileOutputStream output = new FileOutputStream(temporary.toFile()))
            {
                BufferedOutputStream buffer = new BufferedOutputStream(output)
                {
                    @Override
                    public void close() throws IOException
                    {
                        /* Serializers may close their wrappers before the file is synced. */
                        this.flush();
                    }
                };

                writer.write(buffer);
                buffer.flush();
                output.getFD().sync();
            }

            replace(temporary, target);
            syncDirectory(directory);
        }
        finally
        {
            Files.deleteIfExists(temporary);
        }
    }

    private static void replace(Path temporary, Path target) throws IOException
    {
        for (int attempt = 0; ; attempt++)
        {
            try
            {
                /* Do not fall back to a non-atomic replacement if this is unsupported. */
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);

                return;
            }
            catch (AccessDeniedException e)
            {
                /* Windows readers and antivirus software can briefly block replacement. */
                if (File.separatorChar != '\\' || attempt >= 4)
                {
                    throw e;
                }

                try
                {
                    Thread.sleep(10L * (attempt + 1));
                }
                catch (InterruptedException interrupted)
                {
                    Thread.currentThread().interrupt();

                    throw new IOException("Interrupted while replacing " + target, interrupted);
                }
            }
        }
    }

    private static void createDirectories(Path directory) throws IOException
    {
        if (directory == null || Files.isDirectory(directory))
        {
            return;
        }

        createDirectories(directory.getParent());
        Files.createDirectories(directory);
        syncDirectory(directory.getParent());
    }

    private static void syncDirectory(Path directory) throws IOException
    {
        /* Windows cannot open directories through FileChannel. */
        if (directory == null || File.separatorChar == '\\')
        {
            return;
        }

        try (FileChannel channel = FileChannel.open(directory, StandardOpenOption.READ))
        {
            channel.force(true);
        }
    }

    @FunctionalInterface
    public interface Writer
    {
        void write(OutputStream stream) throws IOException;
    }
}
