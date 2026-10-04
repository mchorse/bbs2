package mchorse.bbs_mod.forms.structure;

import mchorse.bbs_mod.BBSMod;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class StructureLoader
{
    private static final String DEFAULT_NAMESPACE = "minecraft";
    private static final String BUILTIN_PREFIX = "assets/bbs/structures/";
    private static final long BUILTIN_MODIFIED = 1L;

    private static final Set<String> BUILTIN = Set.of("default_tree");

    public static StructureData load(String name)
    {
        if (name == null || name.isEmpty())
        {
            return null;
        }

        File file = findStructureFile(name);

        if (file != null)
        {
            CompoundTag tag = readNbt(file);

            return tag == null ? null : StructureData.parse(tag);
        }

        CompoundTag builtin = readBuiltinNbt(name);

        return builtin == null ? null : StructureData.parse(builtin);
    }

    public static File findStructureFile(String name)
    {
        if (name == null || name.isEmpty())
        {
            return null;
        }

        File assets = getAssetsFile(name);

        if (assets.isFile())
        {
            return assets;
        }

        File worldRoot = BBSMod.getWorldFolder();

        if (worldRoot == null)
        {
            return null;
        }

        File legacy = getLegacyFile(worldRoot, name);

        if (legacy.isFile())
        {
            return legacy;
        }

        File generated = getGeneratedFile(worldRoot, name);

        if (generated.isFile())
        {
            return generated;
        }

        return null;
    }

    public static long getLastModified(String name)
    {
        File file = findStructureFile(name);

        if (file != null)
        {
            return file.lastModified();
        }

        return hasBuiltin(name) ? BUILTIN_MODIFIED : 0L;
    }

    public static List<String> listStructures()
    {
        Set<String> names = new LinkedHashSet<>();

        names.addAll(BUILTIN);
        collectFolder(names, getAssetsFolder(), "", true);
        File worldRoot = BBSMod.getWorldFolder();

        if (worldRoot != null)
        {
            collectFolder(names, new File(worldRoot, "structures"), "", false);
            collectGenerated(names, new File(worldRoot, "generated"));
        }

        return new ArrayList<>(names);
    }

    public static boolean hasBuiltin(String name)
    {
        return name != null && BUILTIN.contains(normalizeBuiltinName(name));
    }

    public static CompoundTag readNbt(File file)
    {
        try
        {
            return NbtIo.readCompressed(file.toPath(), NbtAccounter.unlimitedHeap());
        }
        catch (Exception e)
        {
            e.printStackTrace();

            return null;
        }
    }

    private static CompoundTag readBuiltinNbt(String name)
    {
        String key = normalizeBuiltinName(name);

        if (!BUILTIN.contains(key))
        {
            return null;
        }

        String path = BUILTIN_PREFIX + key + ".nbt";

        try (InputStream stream = StructureLoader.class.getClassLoader().getResourceAsStream(path))
        {
            if (stream == null)
            {
                return null;
            }

            return NbtIo.readCompressed(stream, NbtAccounter.unlimitedHeap());
        }
        catch (Exception e)
        {
            e.printStackTrace();

            return null;
        }
    }

    private static String normalizeBuiltinName(String name)
    {
        Identifier id = Identifier.tryParse(name);

        if (id == null)
        {
            return name;
        }

        if (DEFAULT_NAMESPACE.equals(id.getNamespace()) || BBSMod.MOD_ID.equals(id.getNamespace()))
        {
            return id.getPath();
        }

        return name;
    }

    private static File getAssetsFolder()
    {
        return BBSMod.getAssetsPath("structures");
    }

    private static File getAssetsFile(String name)
    {
        Identifier id = Identifier.tryParse(name);

        if (id != null)
        {
            File namespaced = new File(getAssetsFolder(), id.getNamespace() + "/" + id.getPath() + ".nbt");

            if (namespaced.isFile() || !DEFAULT_NAMESPACE.equals(id.getNamespace()))
            {
                return namespaced;
            }

            return new File(getAssetsFolder(), id.getPath() + ".nbt");
        }

        return new File(getAssetsFolder(), name + ".nbt");
    }

    private static File getLegacyFile(File worldRoot, String name)
    {
        Identifier id = Identifier.tryParse(name);
        String path = id == null ? name : (DEFAULT_NAMESPACE.equals(id.getNamespace()) ? id.getPath() : id.getNamespace() + "/" + id.getPath());

        return new File(worldRoot, "structures/" + path + ".nbt");
    }

    private static File getGeneratedFile(File worldRoot, String name)
    {
        Identifier id = Identifier.tryParse(name);

        if (id == null)
        {
            id = Identifier.fromNamespaceAndPath(DEFAULT_NAMESPACE, name);
        }

        File generated = new File(worldRoot, "generated/" + id.getNamespace() + "/" + StructureTemplateManager.STRUCTURE_DIRECTORY_NAME + "/" + id.getPath() + ".nbt");

        if (generated.isFile())
        {
            return generated;
        }

        return new File(worldRoot, "generated/" + id.getNamespace() + "/structures/" + id.getPath() + ".nbt");
    }

    private static void collectGenerated(Set<String> names, File generatedRoot)
    {
        File[] namespaces = generatedRoot.listFiles();

        if (namespaces == null)
        {
            return;
        }

        for (File namespace : namespaces)
        {
            if (namespace.isDirectory())
            {
                collectTemplates(names, new File(namespace, StructureTemplateManager.STRUCTURE_DIRECTORY_NAME), namespace.getName(), "");
                collectTemplates(names, new File(namespace, "structures"), namespace.getName(), "");
            }
        }
    }

    private static void collectTemplates(Set<String> names, File folder, String namespace, String prefix)
    {
        File[] listed = folder.listFiles();

        if (listed == null)
        {
            return;
        }

        for (File file : listed)
        {
            String fileName = file.getName();

            if (file.isDirectory())
            {
                collectTemplates(names, file, namespace, prefix + fileName + "/");

                continue;
            }

            if (!file.isFile() || !fileName.endsWith(".nbt"))
            {
                continue;
            }

            String path = prefix + fileName.substring(0, fileName.lastIndexOf('.'));

            names.add(DEFAULT_NAMESPACE.equals(namespace) ? path : namespace + ":" + path);
        }
    }

    private static void collectFolder(Set<String> names, File folder, String prefix, boolean namespacedRoot)
    {
        File[] listed = folder.listFiles();

        if (listed == null)
        {
            return;
        }

        for (File file : listed)
        {
            String fileName = file.getName();

            if (file.isDirectory())
            {
                if (namespacedRoot && prefix.isEmpty())
                {
                    collectFolder(names, file, fileName + ":", false);
                }
                else
                {
                    collectFolder(names, file, prefix + fileName + "/", false);
                }

                continue;
            }

            if (!file.isFile() || !fileName.endsWith(".nbt"))
            {
                continue;
            }

            String path = prefix + fileName.substring(0, fileName.lastIndexOf('.'));

            if (path.startsWith(DEFAULT_NAMESPACE + ":"))
            {
                names.add(path.substring(DEFAULT_NAMESPACE.length() + 1));
            }
            else
            {
                names.add(path);
            }
        }
    }
}
