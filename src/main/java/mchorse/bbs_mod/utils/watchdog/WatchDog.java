package mchorse.bbs_mod.utils.watchdog;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.function.Consumer;

public class WatchDog implements Runnable
{
    private Path folder;
    private Consumer<Runnable> spawner;
    private WatchDogProxy proxy = new WatchDogProxy();

    private IWatchDogEngine engine;
    private Thread thread;
    private boolean stopThread;

    private boolean onlyTop;

    public WatchDog(File folder, boolean onlyTop, Consumer<Runnable> spawner)
    {
        this.folder = folder.toPath();
        this.spawner = spawner;
        this.onlyTop = onlyTop;
    }

    public WatchDogProxy getProxy()
    {
        return this.proxy;
    }

    public void start()
    {
        this.thread = new Thread(this);

        this.thread.start();
    }

    public void stop()
    {
        this.stopThread = true;

        if (this.engine != null)
        {
            this.engine.close();
        }
    }

    @Override
    public void run()
    {
        this.engine = this.openEngine();

        if (this.engine == null)
        {
            return;
        }

        while (!this.stopThread)
        {
            if (!this.engine.poll((file, type) -> this.spawner.accept(() -> this.proxy.accept(file, type))))
            {
                return;
            }
        }
    }

    /**
     * Picks the native, single-handle recursive engine on Windows (java.nio.file.WatchService
     * always registers one native handle per folder, which is what makes Windows refuse to
     * delete a watched folder that contains other folders); falls back to the JDK engine
     * everywhere else, and also if the native engine fails to initialize for any reason.
     */
    private IWatchDogEngine openEngine()
    {
        if (WindowsChangeJournalEngine.isSupported())
        {
            IWatchDogEngine windows = new WindowsChangeJournalEngine();

            try
            {
                windows.open(this.folder, this.onlyTop);

                return windows;
            }
            catch (Throwable t)
            {
                System.err.println("Failed to start the native Windows watch dog engine, falling back to WatchService!");

                t.printStackTrace();
            }
        }

        IWatchDogEngine nio = new NioWatchDogEngine();

        try
        {
            nio.open(this.folder, this.onlyTop);

            return nio;
        }
        catch (IOException e)
        {
            System.err.println("Failed to start a watch dog thread!");

            e.printStackTrace();

            return null;
        }
    }
}
