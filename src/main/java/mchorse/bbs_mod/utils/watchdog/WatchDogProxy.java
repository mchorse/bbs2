package mchorse.bbs_mod.utils.watchdog;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class WatchDogProxy implements IWatchDogListener
{
    /** consecutive quiet ticks (no new events) to wait before flushing a batch */
    private static final int DEBOUNCE_TICKS = 5;

    /** flush anyway after this many ticks, even if events never stop arriving (e.g. a long bulk copy) */
    private static final int MAX_WAIT_TICKS = 100;

    private List<IWatchDogListener> listeners = new ArrayList<>();

    /**
     * Path to its most recent event. A map (rather than a list) so that repeated events on the
     * same path -- e.g. a folder getting a MODIFIED for every file written into it during a bulk
     * copy -- collapse into a single dispatch instead of piling up one per event.
     */
    private Map<Path, WatchDogEvent> queue = new LinkedHashMap<>();

    private int tick = -1;
    private int waited;

    public void register(IWatchDogListener listener)
    {
        this.listeners.add(listener);
    }

    public void unregister(IWatchDogListener listener)
    {
        this.listeners.remove(listener);
    }

    public void tick()
    {
        if (this.queue.isEmpty())
        {
            return;
        }

        this.tick -= 1;
        this.waited += 1;

        if (this.tick <= 0 || this.waited >= MAX_WAIT_TICKS)
        {
            this.flush();
        }
    }

    private void flush()
    {
        Map<Path, WatchDogEvent> batch = this.queue;

        this.queue = new LinkedHashMap<>();
        this.tick = -1;
        this.waited = 0;

        for (Map.Entry<Path, WatchDogEvent> entry : batch.entrySet())
        {
            for (IWatchDogListener listener : this.listeners)
            {
                listener.accept(entry.getKey(), entry.getValue());
            }
        }
    }

    @Override
    public void accept(Path path, WatchDogEvent event)
    {
        this.queue.put(path, event);
        this.tick = DEBOUNCE_TICKS;
    }
}
