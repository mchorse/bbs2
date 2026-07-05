package mchorse.bbs_mod.cubic.editor;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.data.animation.Animations;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.model.ModelManager;
import mchorse.bbs_mod.data.DataToString;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.utils.FIOUtils;
import mchorse.bbs_mod.utils.RecentIds;
import mchorse.bbs_mod.utils.repos.IRepository;
import org.joml.Vector2f;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * Repository that exposes the {@code assets/models/} folder to the data
 * dashboard panel framework. An entry id is a model folder (the same key
 * {@link ModelManager} uses); loading builds a private working-copy document
 * and saving splits it back into the model folder's files:
 *
 * <ul>
 *     <li>{@code config.json} — the document's config values;</li>
 *     <li>the model's {@code .bbs.json} — geometry plus animations, written
 *     for every format except BOBJ (whose geometry isn't serializable).
 *     {@code .geo.json}, {@code .obj} and {@code .vox} models get a
 *     {@code model.bbs.json} next to their source file; externally injected
 *     meshes are skipped by ModelGroup's serialization, so those files keep
 *     only hierarchy and pivots.</li>
 * </ul>
 */
public class ModelRepository implements IRepository<ModelEditorData>
{
    private static final String[] GEOMETRY_EXTENSIONS = {".bbs.json", ".geo.json", ".bobj", ".obj", ".vox"};

    private RecentIds recents;

    public ModelRepository(RecentIds recents)
    {
        this.recents = recents;
    }

    @Override
    public ModelEditorData create(String id, MapType data)
    {
        ModelManager models = BBSModClient.getModels();
        Model model = new Model(models.parser);
        Animations animations = new Animations(models.parser);

        if (data != null && data.has("model"))
        {
            model.fromData(data.getMap("model"));

            if (data.has("animations"))
            {
                animations.fromData(data.getMap("animations"));
            }
        }
        else
        {
            this.fillStarterModel(model);
        }

        model.initialize();

        Link texture = Link.assets(ModelManager.MODELS_PREFIX + id + "/model.png");
        ModelInstance instance = new ModelInstance(id, model, animations, texture);
        ModelEditorData document = new ModelEditorData(id, instance);

        if (data != null && data.has("config"))
        {
            document.config.fromData(data.getMap("config"));
            instance.applyConfig(document.config);
        }

        return document;
    }

    /**
     * A new model starts as a Blockbench-style single cube so there is
     * something to see and edit right away.
     */
    private void fillStarterModel(Model model)
    {
        ModelGroup group = new ModelGroup("cube");
        ModelCube cube = new ModelCube();

        model.textureWidth = 64;
        model.textureHeight = 64;

        cube.origin.set(-8F, 0F, -8F);
        cube.size.set(16F, 16F, 16F);
        cube.setupBoxUV(new Vector2f(0F, 0F), false);
        cube.generateQuads(model.textureWidth, model.textureHeight);

        group.cubes.add(cube);
        model.topGroups.add(group);
    }

    @Override
    public void load(String id, Consumer<ModelEditorData> callback)
    {
        ModelManager models = BBSModClient.getModels();
        ModelInstance model = models.createModel(id);
        ModelEditorData document = null;

        if (model != null)
        {
            MapType config = models.loadConfig(Link.assets(ModelManager.MODELS_PREFIX + id));

            document = new ModelEditorData(id, model);
            document.setFormat(this.detectFormat(new File(this.getFolder(), id)));

            if (config != null)
            {
                document.config.fromData(config);
            }

            if (this.recents != null)
            {
                this.recents.addRecent(id);
            }
        }

        if (callback != null)
        {
            callback.accept(document);
        }
    }

    /**
     * Detect a model folder's source format from its direct children. OBJ and
     * VOX take priority over an accompanying {@code .bbs.json}, since that
     * file only carries hierarchy for their externally provided meshes.
     */
    private ModelFormat detectFormat(File folder)
    {
        File[] files = folder.listFiles();

        if (files != null)
        {
            boolean bbs = false;
            boolean geo = false;

            for (File file : files)
            {
                if (!file.isFile())
                {
                    continue;
                }

                String name = file.getName();

                if (name.endsWith(".bobj")) return ModelFormat.BOBJ;
                else if (name.endsWith(".obj")) return ModelFormat.OBJ;
                else if (name.endsWith(".vox")) return ModelFormat.VOX;
                else if (name.endsWith(".bbs.json")) bbs = true;
                else if (name.endsWith(".geo.json")) geo = true;
            }

            if (geo && !bbs)
            {
                return ModelFormat.GEO;
            }
        }

        return ModelFormat.BBS;
    }

    /**
     * Copy a model's whole folder to a new id, so files the editor doesn't
     * write (source meshes, textures, shapes) survive duplication.
     */
    public void duplicate(String from, String to)
    {
        File source = new File(this.getFolder(), from);
        File destination = new File(this.getFolder(), to);

        if (!source.isDirectory() || destination.exists())
        {
            return;
        }

        Path sourcePath = source.toPath();
        Path destinationPath = destination.toPath();

        try (Stream<Path> stream = Files.walk(sourcePath))
        {
            for (Path path : (Iterable<Path>) stream::iterator)
            {
                Files.copy(path, destinationPath.resolve(sourcePath.relativize(path)), StandardCopyOption.REPLACE_EXISTING);
            }
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }
    }

    @Override
    public void save(String id, MapType data)
    {
        File folder = new File(this.getFolder(), id);

        folder.mkdirs();

        try
        {
            MapType config = data.getMap("config");
            File configFile = new File(folder, "config.json");

            /* an all-defaults config writes nothing, unless the file already
             * exists (then it must be updated to reflect the reset) */
            if (!config.isEmpty() || configFile.exists())
            {
                FIOUtils.writeText(configFile, DataToString.toString(config, true));
            }

            if (data.has("model"))
            {
                File target = this.getGeometryTarget(folder);

                if (target != null)
                {
                    MapType model = new MapType();

                    model.put("model", data.get("model"));
                    model.put("animations", data.get("animations"));

                    FIOUtils.writeText(target, DataToString.toString(model, true));
                }
            }

            if (this.recents != null)
            {
                this.recents.addRecent(id);
            }
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }
    }

    /**
     * The file the model's geometry and animations get written to: the
     * folder's existing {@code .bbs.json} if it has one, a fresh
     * {@code model.bbs.json} otherwise. The loader chain prefers
     * {@code .bbs.json} over {@code .geo.json}, so a converted geo model
     * loads from the written file from then on. BOBJ folders return null
     * (their geometry lives in the {@code .bobj} file).
     */
    private File getGeometryTarget(File folder)
    {
        File[] files = folder.listFiles();

        if (files != null)
        {
            for (File file : files)
            {
                if (file.isFile() && file.getName().endsWith(".bbs.json"))
                {
                    return file;
                }
            }

            for (File file : files)
            {
                if (file.isFile() && file.getName().endsWith(".bobj"))
                {
                    return null;
                }
            }
        }

        return new File(folder, "model.bbs.json");
    }

    @Override
    public void rename(String id, String name)
    {
        File folder = new File(this.getFolder(), id);

        if (folder.isDirectory() && folder.renameTo(new File(this.getFolder(), name)))
        {
            if (this.recents != null)
            {
                this.recents.onRenamed(id, name);
            }
        }
    }

    @Override
    public void delete(String id)
    {
        File folder = new File(this.getFolder(), id);

        if (folder.isDirectory())
        {
            FIOUtils.deleteFolder(folder);

            if (this.recents != null)
            {
                this.recents.onDeleted(id);
            }
        }
    }

    @Override
    public void requestKeys(Consumer<Collection<String>> callback)
    {
        Set<String> keys = new TreeSet<>();

        this.walk(keys, this.getFolder(), "");

        if (callback != null)
        {
            callback.accept(keys);
        }
    }

    /**
     * Collect model folders (as entry ids) and empty folders (as "path/"
     * entries, matching the folder manager convention). Model folders aren't
     * recursed into — their subfolders are textures, shapes and animations,
     * not other models.
     */
    private void walk(Set<String> keys, File folder, String prefix)
    {
        File[] files = folder.listFiles();

        if (files == null)
        {
            return;
        }

        for (File file : files)
        {
            String name = file.getName();

            if (!file.isDirectory() || name.startsWith("_"))
            {
                continue;
            }

            if (this.isModelFolder(file))
            {
                keys.add(prefix + name);
            }
            else
            {
                File[] children = file.listFiles();

                if (children == null || children.length == 0)
                {
                    keys.add(prefix + name + "/");
                }
                else
                {
                    this.walk(keys, file, prefix + name + "/");
                }
            }
        }
    }

    private boolean isModelFolder(File folder)
    {
        File[] files = folder.listFiles();

        if (files == null)
        {
            return false;
        }

        for (File file : files)
        {
            if (!file.isFile())
            {
                continue;
            }

            String name = file.getName();

            for (String extension : GEOMETRY_EXTENSIONS)
            {
                if (name.endsWith(extension))
                {
                    return true;
                }
            }
        }

        return false;
    }

    /* Folders */

    @Override
    public File getFolder()
    {
        File folder = BBSMod.getAssetsPath("models");

        if (!folder.exists())
        {
            folder.mkdirs();
        }

        return folder;
    }

    @Override
    public void addFolder(String path, Consumer<Boolean> callback)
    {
        File folder = new File(this.getFolder(), path);
        boolean result = !folder.exists() && folder.mkdirs();

        if (callback != null)
        {
            callback.accept(result);
        }
    }

    @Override
    public void renameFolder(String path, String name, Consumer<Boolean> callback)
    {
        File folder = new File(this.getFolder(), path);
        boolean result = folder.isDirectory() && folder.renameTo(new File(this.getFolder(), name));

        if (result && this.recents != null)
        {
            this.recents.onFolderRenamed(path, name);
        }

        if (callback != null)
        {
            callback.accept(result);
        }
    }

    @Override
    public void deleteFolder(String path, Consumer<Boolean> callback)
    {
        File folder = new File(this.getFolder(), path);

        /* like the folder manager, only empty folders can be deleted */
        boolean result = folder.isDirectory() && folder.delete();

        if (callback != null)
        {
            callback.accept(result);
        }
    }
}