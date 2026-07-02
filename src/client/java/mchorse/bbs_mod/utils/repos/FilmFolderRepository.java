package mchorse.bbs_mod.utils.repos;

import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.RecentFilms;
import mchorse.bbs_mod.network.ServerNetwork;
import mchorse.bbs_mod.utils.manager.FolderManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.server.MinecraftServer;

import java.util.function.Consumer;

/**
 * Film folder repository that also maintains a recent films list. It covers
 * the cases where films are accessed directly instead of through the server's
 * manager data packets: singleplayer (the world's film manager is in-process)
 * and serverless play (client-local films folder).
 */
public class FilmFolderRepository extends FolderManagerRepository<Film>
{
    private final RecentFilms recentFilms;

    public FilmFolderRepository(FolderManager<Film> manager, RecentFilms recentFilms)
    {
        super(manager);

        this.recentFilms = recentFilms;
    }

    @Override
    public void load(String id, Consumer<Film> callback)
    {
        Film film = this.manager.load(id);

        if (film != null)
        {
            this.notifyChanged(this.recentFilms.addRecent(id));
        }

        if (callback != null)
        {
            callback.accept(film);
        }
    }

    @Override
    public void save(String id, MapType data)
    {
        super.save(id, data);

        this.notifyChanged(this.recentFilms.addRecent(id));
    }

    @Override
    public void rename(String id, String name)
    {
        if (this.manager.rename(id, name))
        {
            this.notifyChanged(this.recentFilms.onRenamed(id, name));
        }
    }

    @Override
    public void delete(String id)
    {
        if (this.manager.delete(id))
        {
            this.notifyChanged(this.recentFilms.onDeleted(id));
        }
    }

    @Override
    public void renameFolder(String path, String name, Consumer<Boolean> callback)
    {
        boolean result = this.manager.renameFolder(path, name);

        if (result)
        {
            this.notifyChanged(this.recentFilms.onFolderRenamed(path, name));
        }

        if (callback != null)
        {
            callback.accept(result);
        }
    }

    /**
     * In singleplayer, sync the updated list to LAN players (if any). In
     * serverless mode there is no server, and the splash screen reads the
     * recent films directly, so nothing needs to be synced.
     */
    private void notifyChanged(boolean changed)
    {
        MinecraftServer server = MinecraftClient.getInstance().getServer();

        if (changed && server != null)
        {
            ServerNetwork.sendRecentFilmsToAll(server);
        }
    }
}
