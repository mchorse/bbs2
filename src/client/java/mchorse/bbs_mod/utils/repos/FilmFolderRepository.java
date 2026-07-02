package mchorse.bbs_mod.utils.repos;

import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.network.ServerNetwork;
import mchorse.bbs_mod.utils.RecentIds;
import mchorse.bbs_mod.utils.manager.FolderManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.server.MinecraftServer;

/**
 * Film folder repository that also maintains a recent films list. It covers
 * the cases where films are accessed directly instead of through the server's
 * manager data packets: singleplayer (the world's film manager is in-process)
 * and serverless play (client-local films folder).
 */
public class FilmFolderRepository extends FolderManagerRepository<Film>
{
    public FilmFolderRepository(FolderManager<Film> manager, RecentIds recentFilms)
    {
        super(manager, recentFilms);
    }

    /**
     * In singleplayer, sync the updated list to LAN players (if any). In
     * serverless mode there is no server, and the splash screen reads the
     * recent films directly, so nothing needs to be synced.
     */
    @Override
    protected void onRecentsChanged(boolean changed)
    {
        MinecraftServer server = MinecraftClient.getInstance().getServer();

        if (changed && server != null)
        {
            ServerNetwork.sendRecentFilmsToAll(server);
        }
    }
}
