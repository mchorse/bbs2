package mchorse.bbs_mod.utils.repos;

import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.utils.RecentIds;
import mchorse.bbs_mod.utils.manager.FolderManager;

import java.io.File;
import java.util.Collection;
import java.util.function.Consumer;

public class FolderManagerRepository <T extends ValueGroup> implements IRepository<T>
{
    protected FolderManager<T> manager;
    protected RecentIds recents;

    public FolderManagerRepository(FolderManager<T> manager, RecentIds recents)
    {
        this.manager = manager;
        this.recents = recents;
    }

    @Override
    public T create(String id, MapType data)
    {
        return this.manager.create(id, data);
    }

    @Override
    public void load(String id, Consumer<T> callback)
    {
        T load = this.manager.load(id);

        if (load != null && this.recents != null)
        {
            this.onRecentsChanged(this.recents.addRecent(id));
        }

        if (callback != null)
        {
            callback.accept(load);
        }
    }

    @Override
    public void save(String id, MapType data)
    {
        this.manager.save(id, data);

        if (this.recents != null)
        {
            this.onRecentsChanged(this.recents.addRecent(id));
        }
    }

    @Override
    public void rename(String id, String name)
    {
        if (this.manager.rename(id, name) && this.recents != null)
        {
            this.onRecentsChanged(this.recents.onRenamed(id, name));
        }
    }

    @Override
    public void delete(String id)
    {
        if (this.manager.delete(id) && this.recents != null)
        {
            this.onRecentsChanged(this.recents.onDeleted(id));
        }
    }

    /**
     * Called after every recents list operation. Subclasses can use it to
     * propagate the updated list further (e.g. sync it over the network).
     */
    protected void onRecentsChanged(boolean changed)
    {}

    @Override
    public void requestKeys(Consumer<Collection<String>> callback)
    {
        if (callback != null)
        {
            callback.accept(this.manager.getKeys());
        }
    }

    @Override
    public File getFolder()
    {
        return this.manager.getFolder();
    }

    @Override
    public void addFolder(String path, Consumer<Boolean> callback)
    {
        if (callback != null)
        {
            callback.accept(this.manager.addFolder(path));
        }
    }

    @Override
    public void renameFolder(String path, String name, Consumer<Boolean> callback)
    {
        boolean result = this.manager.renameFolder(path, name);

        if (result && this.recents != null)
        {
            this.onRecentsChanged(this.recents.onFolderRenamed(path, name));
        }

        if (callback != null)
        {
            callback.accept(result);
        }
    }

    @Override
    public void deleteFolder(String path, Consumer<Boolean> callback)
    {
        if (callback != null)
        {
            callback.accept(this.manager.deleteFolder(path));
        }
    }

    @Override
    public void requestBackupKeys(String id, Consumer<Collection<String>> callback)
    {
        if (callback != null)
        {
            callback.accept(this.manager.getBackupKeys(id));
        }
    }

    @Override
    public void loadBackup(String id, String backup, Consumer<T> callback)
    {
        T load = this.manager.loadBackup(id, backup);

        if (callback != null)
        {
            callback.accept(load);
        }
    }
}