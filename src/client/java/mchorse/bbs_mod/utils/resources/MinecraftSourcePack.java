package mchorse.bbs_mod.utils.resources;

import java.util.stream.Stream;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.Enumeration;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.file.Path;
import java.net.JarURLConnection;
import java.net.URL;
import java.lang.reflect.Field;
import java.io.FilterInputStream;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import net.minecraft.client.resources.AbstractResourcePack;
import net.minecraft.client.resources.IResourcePack;
import net.minecraft.client.resources.ResourcePackRepository;
import net.minecraft.client.resources.DefaultResourcePack;
import mchorse.bbs_mod.resources.ISourcePack;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.utils.DataPath;
import mchorse.bbs_mod.utils.StringUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class MinecraftSourcePack implements ISourcePack
{
    private static final Field PACK_FILE = ReflectionHelper.findField(AbstractResourcePack.class, "resourcePackFile", "field_110597_b");

    private final IResourceManager manager;
    private Map<String, Object> links = new HashMap<>();

    public MinecraftSourcePack()
    {
        this.manager = Minecraft.getMinecraft().getResourceManager();

        this.setupPaths();
    }

    public void setupPaths()
    {
        this.links.clear();

        try
        {
            URL texture = DefaultResourcePack.class.getResource("/assets/minecraft/textures/blocks/stone.png");

            if (texture != null && texture.getProtocol().equals("jar"))
            {
                JarURLConnection connection = (JarURLConnection) texture.openConnection();

                connection.setUseCaches(false);

                try (JarFile jar = connection.getJarFile())
                {
                    this.scanEntries(jar);
                }
            }
            else if (texture != null && texture.getProtocol().equals("file"))
            {
                Path root = Paths.get(texture.toURI()).getParent().getParent();

                this.scanDirectory(root, "textures/");
            }

            Minecraft mc = Minecraft.getMinecraft();

            for (ResourcePackRepository.Entry entry : mc.getResourcePackRepository().getRepositoryEntries())
            {
                this.scanPack(entry.getResourcePack());
            }

            this.scanPack(mc.getResourcePackRepository().getServerResourcePack());
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }
    }

    private void scanPack(IResourcePack pack) throws Exception
    {
        if (pack instanceof AbstractResourcePack)
        {
            File file = (File) PACK_FILE.get(pack);

            if (file.isDirectory())
            {
                this.scanDirectory(file.toPath().resolve("assets/minecraft/textures"), "textures/");
            }
            else if (file.isFile())
            {
                try (JarFile jar = new JarFile(file))
                {
                    this.scanEntries(jar);
                }
            }
        }
    }

    private void scanDirectory(Path root, String prefix) throws IOException
    {
        if (!Files.isDirectory(root))
        {
            return;
        }

        try (Stream<Path> paths = Files.walk(root))
        {
            paths.filter(Files::isRegularFile).filter(path -> path.toString().endsWith(".png")).forEach(path -> this.insert(new DataPath(prefix + root.relativize(path).toString().replace('\\', '/'))));
        }
    }

    private void scanEntries(JarFile jar)
    {
        Enumeration<JarEntry> entries = jar.entries();
        String prefix = "assets/minecraft/";

        while (entries.hasMoreElements())
        {
            String name = entries.nextElement().getName();

            if (name.startsWith(prefix + "textures/") && name.endsWith(".png"))
            {
                this.insert(new DataPath(name.substring(prefix.length())));
            }
        }
    }

    private void insert(DataPath path)
    {
        Map<String, Object> links = this.links;

        for (String string : path.strings)
        {
            if (string.endsWith(".png"))
            {
                links.put(string, string);

                return;
            }
            else
            {
                if (!links.containsKey(string))
                {
                    links.put(string, new HashMap<>());
                }

                links = (Map<String, Object>) links.get(string);
            }
        }
    }


    @Override
    public String getPrefix()
    {
        return "minecraft";
    }

    @Override
    public boolean hasAsset(Link link)
    {
        try (IResource resource = this.manager.getResource(new ResourceLocation(link.toString())))
        {
            return true;
        }
        catch (IOException e)
        {
            return false;
        }
    }

    @Override
    public InputStream getAsset(Link link) throws IOException
    {
        IResource resource = this.manager.getResource(new ResourceLocation(link.toString()));

        return new FilterInputStream(resource.getInputStream())
        {
            @Override
            public void close() throws IOException
            {
                resource.close();
            }
        };
    }

    @Override
    public File getFile(Link link)
    {
        return null;
    }

    @Override
    public Link getLink(File file)
    {
        return null;
    }

    @Override
    public void getLinksFromPath(Collection<Link> links, Link link, boolean recursive)
    {
        String path = link.path.endsWith("/") ? link.path.substring(0, link.path.length() - 1) : link.path;
        Map<String, Object> allLinks = this.findBasePath(path);

        if (allLinks != null)
        {
            this.traverse(links, path, allLinks, recursive);
        }
    }

    private Map<String, Object> findBasePath(String path)
    {
        if (path.isEmpty())
        {
            return this.links;
        }

        DataPath dataPath = new DataPath(path);
        Map<String, Object> map = this.links;

        for (String next : dataPath.strings)
        {
            Object o = map.get(next);

            if (o instanceof Map)
            {
                map = (Map<String, Object>) o;
            }
            else
            {
                return null;
            }
        }

        return map;
    }

    private void traverse(Collection<Link> links, String path, Map<String, Object> allLinks, boolean recursive)
    {
        for (Map.Entry<String, Object> entry : allLinks.entrySet())
        {
            if (entry.getValue() instanceof Map)
            {
                if (recursive)
                {
                    this.traverse(links, StringUtils.combinePaths(path, entry.getKey()), (Map<String, Object>) entry.getValue(), recursive);
                }

                links.add(new Link(this.getPrefix(), StringUtils.combinePaths(path, entry.getKey()) + "/"));
            }
            else
            {
                links.add(new Link(this.getPrefix(), StringUtils.combinePaths(path, entry.getKey())));
            }
        }
    }
}