package mchorse.bbs_mod.utils.watchdog;

import java.io.IOException;
import java.nio.file.Path;
import java.util.function.BiConsumer;

/**
 * Platform-specific mechanism that turns filesystem changes under a root folder
 * into a stream of (path, event) pairs. Implementations are free to use whatever
 * native or JDK facility fits the host OS best.
 */
public interface IWatchDogEngine
{
    void open(Path root, boolean onlyTop) throws IOException;

    /**
     * Blocks for a short while, dispatching any changes found through {@code onEvent}.
     *
     * @return {@code true} if everything is fine, {@code false} if the watch dog has to be stopped.
     */
    boolean poll(BiConsumer<Path, WatchDogEvent> onEvent);

    void close();
}
