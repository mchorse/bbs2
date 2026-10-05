package mchorse.bbs_mod.forms.structure;

import mchorse.bbs_mod.utils.IdentifierUtils;

import mchorse.bbs_mod.utils.CollectionUtils;

import mchorse.bbs_mod.BBSMod;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.CompressedStreamTools;
import java.io.FileInputStream;
import net.minecraft.util.ResourceLocation;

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

    private static final Set<String> BUILTIN = CollectionUtils.immutableSet("default_tree");

    public static StructureData load(String name)
    {
        if (name == null || name.isEmpty())
        {
            return null;
        }

        File file = findStructureFile(name);

        if (file != null)
        {
            NBTTagCompound tag = readNbt(file);

            return tag == null ? null : StructureData.parse(tag);
        }

        NBTTagCompound builtin = readBuiltinNbt(name);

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

    public static NBTTagCompound readNbt(File file)
    {
        try (InputStream stream = new FileInputStream(file))
        {
            return CompressedStreamTools.readCompressed(stream);
        }
        catch (Exception e)
        {
            e.printStackTrace();

            return null;
        }
    }

    private static NBTTagCompound readBuiltinNbt(String name)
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

            return CompressedStreamTools.readCompressed(stream);
        }
        catch (Exception e)
        {
            e.printStackTrace();

            return null;
        }
    }

    private static String normalizeBuiltinName(String name)
    {
        ResourceLocation id = IdentifierUtils.parse(name);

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
        ResourceLocation id = IdentifierUtils.parse(name);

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
        ResourceLocation id = IdentifierUtils.parse(name);
        String path = id == null ? name : (DEFAULT_NAMESPACE.equals(id.getNamespace()) ? id.getPath() : id.getNamespace() + "/" + id.getPath());

        return new File(worldRoot, "structures/" + path + ".nbt");
    }

    private static File getGeneratedFile(File worldRoot, String name)
    {
        ResourceLocation id = IdentifierUtils.parse(name);

        if (id == null)
        {
            id = new ResourceLocation(DEFAULT_NAMESPACE, name);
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
            File folder = new File(namespace, "structures");

            if (namespace.isDirectory() && folder.isDirectory())
            {
                collectTemplates(names, folder, namespace.getName(), "");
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
