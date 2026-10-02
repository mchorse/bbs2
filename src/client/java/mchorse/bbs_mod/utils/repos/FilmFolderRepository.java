package mchorse.bbs_mod.utils.repos;

import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.network.ServerNetwork;
import mchorse.bbs_mod.utils.RecentIds;
import mchorse.bbs_mod.utils.manager.FolderManager;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;

public class FilmFolderRepository extends FolderManagerRepository<Film>
{
    public FilmFolderRepository(FolderManager<Film> manager, RecentIds recentFilms)
    {
        super(manager, recentFilms);
    }

    @Override
    protected void onRecentsChanged(boolean changed)
    {
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();

        if (changed && server != null)
        {
            ServerNetwork.sendRecentFilmsToAll(server);
        }
    }
}
