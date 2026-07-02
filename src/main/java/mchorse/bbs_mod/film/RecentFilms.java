package mchorse.bbs_mod.film;

import mchorse.bbs_mod.data.DataStorageUtils;
import mchorse.bbs_mod.data.DataToString;
import mchorse.bbs_mod.data.types.BaseType;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Server side list of films that were most recently opened (or edited) in
 * this world. It's persisted next to the films folder, and synced to players
 * so the film editor's splash screen can offer quick access to them.
 */
public class RecentFilms
{
    public static final int LIMIT = 5;

    private final Supplier<File> file;

    public RecentFilms(Supplier<File> file)
    {
        this.file = file;
    }

    public List<String> getRecent()
    {
        try
        {
            BaseType data = DataToString.read(this.file.get());

            if (data != null && data.isList())
            {
                List<String> list = DataStorageUtils.stringListFromData(data);

                return list.size() > LIMIT ? new ArrayList<>(list.subList(0, LIMIT)) : list;
            }
        }
        catch (Exception e)
        {}

        return new ArrayList<>();
    }

    /**
     * Put given film at the top of the recent list.
     *
     * @return whether the list has changed
     */
    public boolean addRecent(String id)
    {
        if (id == null || id.trim().isEmpty())
        {
            return false;
        }

        List<String> list = this.getRecent();

        if (!list.isEmpty() && list.get(0).equals(id))
        {
            return false;
        }

        list.remove(id);
        list.add(0, id);

        while (list.size() > LIMIT)
        {
            list.remove(list.size() - 1);
        }

        this.save(list);

        return true;
    }

    public boolean onRenamed(String from, String to)
    {
        List<String> list = this.getRecent();
        int index = list.indexOf(from);

        if (index < 0)
        {
            return false;
        }

        list.set(index, to);
        this.save(list);

        return true;
    }

    public boolean onDeleted(String id)
    {
        List<String> list = this.getRecent();

        if (!list.remove(id))
        {
            return false;
        }

        this.save(list);

        return true;
    }

    /**
     * Update film ids that were within a renamed folder. Both arguments are
     * full folder paths, mirroring {@link mchorse.bbs_mod.utils.manager.FolderManager#renameFolder(String, String)}.
     */
    public boolean onFolderRenamed(String from, String to)
    {
        String oldPrefix = from.endsWith("/") ? from : from + "/";
        String newPrefix = to.endsWith("/") ? to : to + "/";
        List<String> list = this.getRecent();
        boolean changed = false;

        for (int i = 0; i < list.size(); i++)
        {
            String id = list.get(i);

            if (id.startsWith(oldPrefix))
            {
                list.set(i, newPrefix + id.substring(oldPrefix.length()));
                changed = true;
            }
        }

        if (changed)
        {
            this.save(list);
        }

        return changed;
    }

    private void save(List<String> list)
    {
        File file = this.file.get();

        file.getParentFile().mkdirs();
        DataToString.writeSilently(file, DataStorageUtils.stringListToData(list), true);
    }
}
