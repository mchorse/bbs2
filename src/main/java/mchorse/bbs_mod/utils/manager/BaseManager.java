package mchorse.bbs_mod.utils.manager;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.utils.AtomicFileWriter;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.manager.storage.IDataStorage;
import mchorse.bbs_mod.utils.manager.storage.JSONLikeStorage;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.function.Supplier;

public abstract class BaseManager <T extends ValueGroup> extends FolderManager<T>
{
    protected IDataStorage storage = new JSONLikeStorage();
    protected boolean backUps;

    public BaseManager(Supplier<File> folder)
    {
        super(folder);
    }

    @Override
    public final T create(String id, MapType data)
    {
        T object = this.createData(id, data);

        object.setId(id);

        return object;
    }

    protected abstract T createData(String id, MapType mapType);

    @Override
    public T load(String id)
    {
        return this.loadFile(this.getFile(id), id);
    }

    protected T loadFile(File file, String id)
    {
        try
        {
            MapType mapType = this.storage.load(file);

            if (mapType == null)
            {
                throw new IOException("Invalid data in " + file);
            }

            T data = this.create(id, mapType);

            return data;
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }

        return null;
    }

    @Override
    public boolean save(String id, MapType data)
    {
        File file = this.getFile(id);

        try
        {
            if (this.backUps)
            {
                String path = file.getParentFile().getAbsolutePath();
                Date date = new Date();
                String backupFileName = new SimpleDateFormat("yyyy_MM_dd_HH").format(date);

                if (BBSSettings.editorMinutesBackup.get())
                {
                    String minutes = new SimpleDateFormat("mm").format(date);
                    int m = (int) Math.floor(Integer.parseInt(minutes) / 10F);

                    backupFileName += "_" + m + "0";
                }

                String filename = StringUtils.fileName(id);
                File backupFile = new File(path, "_" + filename + File.separator + filename + "." + backupFileName + this.getExtension());

                if (file.exists())
                {
                    AtomicFileWriter.write(backupFile, (OutputStream stream) -> Files.copy(file.toPath(), stream));
                }
            }
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }

        try
        {
            this.storage.save(file, data);

            return true;
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }

        return false;
    }

    @Override
    public T loadBackup(String id, String backup)
    {
        File file = this.getFile(id);
        File folder = new File(file.getParentFile(), "_" + StringUtils.fileName(id) + File.separator + backup + this.getExtension());

        return this.loadFile(folder, backup);
    }
}
