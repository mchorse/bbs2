package mchorse.bbs_mod.utils.watchdog;

import java.io.IOException;
import java.nio.file.ClosedWatchServiceException;
import java.nio.file.FileSystems;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;

public class NioWatchDogEngine implements IWatchDogEngine
{
    private boolean onlyTop;
    private WatchService service;
    private Map<WatchKey, Path> keys = new HashMap<>();

    @Override
    public void open(Path root, boolean onlyTop) throws IOException
    {
        this.onlyTop = onlyTop;
        this.service = FileSystems.getDefault().newWatchService();

        this.registerFolderRecursive(root);
    }

    private void registerFolder(Path path)
    {
        try
        {
            WatchKey key = path.register(this.service,
                StandardWatchEventKinds.ENTRY_CREATE,
                StandardWatchEventKinds.ENTRY_MODIFY,
                StandardWatchEventKinds.ENTRY_DELETE
            );

            this.keys.put(key, path);
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }
    }

    private void registerFolderRecursive(final Path path) throws IOException
    {
        if (this.onlyTop)
        {
            this.registerFolder(path);
        }
        else
        {
            Files.walkFileTree(path, new SimpleFileVisitor<Path>()
            {
                @Override
                public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException
                {
                    NioWatchDogEngine.this.registerFolder(dir);

                    return FileVisitResult.CONTINUE;
                }
            });
        }
    }

    @Override
    public boolean poll(BiConsumer<Path, WatchDogEvent> onEvent)
    {
        WatchKey key;

        try
        {
            key = this.service.poll(1, TimeUnit.SECONDS);
        }
        catch (InterruptedException x)
        {
            return false;
        }
        catch (ClosedWatchServiceException x)
        {
            return false;
        }

        if (key == null)
        {
            return true;
        }

        Path folder = this.keys.get(key);

        for (WatchEvent<?> event : key.pollEvents())
        {
            WatchEvent.Kind<?> kind = event.kind();

            if (kind == StandardWatchEventKinds.OVERFLOW)
            {
                return true;
            }

            WatchEvent<Path> e = (WatchEvent<Path>) event;
            Path filename = e.context();
            Path file = folder.resolve(filename);

            if (Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) && file.toFile().length() == 0)
            {
                continue;
            }

            if (kind == StandardWatchEventKinds.ENTRY_CREATE && Files.isDirectory(file, LinkOption.NOFOLLOW_LINKS) && !this.onlyTop)
            {
                try
                {
                    this.registerFolderRecursive(file);
                }
                catch (Exception x)
                {
                    x.printStackTrace();
                }
            }

            WatchDogEvent type = WatchDogEvent.CREATED;

            if (kind == StandardWatchEventKinds.ENTRY_MODIFY) type = WatchDogEvent.MODIFIED;
            else if (kind == StandardWatchEventKinds.ENTRY_DELETE) type = WatchDogEvent.DELETED;

            onEvent.accept(file, type);
        }

        if (!key.reset())
        {
            this.keys.remove(key);

            if (this.keys.isEmpty())
            {
                return false;
            }
        }

        return true;
    }

    @Override
    public void close()
    {
        try
        {
            if (this.service != null)
            {
                this.service.close();
            }
        }
        catch (IOException e)
        {
            e.printStackTrace();
        }
    }
}
