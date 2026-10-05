package mchorse.bbs_mod.resources.packs;

import mchorse.bbs_mod.resources.ISourcePack;
import mchorse.bbs_mod.resources.Link;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.JarURLConnection;
import java.net.URL;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public class InternalAssetsSourcePack implements ISourcePack
{
    private final String prefix;
    private final String internalPrefix;
    private final Class<?> clazz;
    private final Map<File, List<String>> zipCache = new HashMap<>();

    public InternalAssetsSourcePack()
    {
        this(Link.ASSETS, "assets/bbs/assets", InternalAssetsSourcePack.class);
    }

    public InternalAssetsSourcePack(String prefix, String internalPrefix, Class<?> clazz)
    {
        this.prefix = prefix;
        this.internalPrefix = internalPrefix;
        this.clazz = clazz;
    }

    @Override
    public String getPrefix()
    {
        return this.prefix;
    }

    @Override
    public boolean hasAsset(Link link)
    {
        return this.clazz.getClassLoader().getResource(this.internalPrefix + "/" + link.path) != null;
    }

    @Override
    public InputStream getAsset(Link link) throws IOException
    {
        return this.clazz.getClassLoader().getResourceAsStream(this.internalPrefix + "/" + link.path);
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
        Set<Link> found = new LinkedHashSet<>();

        try
        {
            Enumeration<URL> roots = this.clazz.getClassLoader().getResources(this.internalPrefix);

            while (roots.hasMoreElements())
            {
                URL root = roots.nextElement();

                if (root.getProtocol().equals("file"))
                {
                    File folder = new File(Paths.get(root.toURI()).toFile(), link.path);

                    ExternalAssetsSourcePack.getLinksFromPathRecursively(folder, found, link, link.path, recursive ? Integer.MAX_VALUE : 1);
                }
                else if (root.getProtocol().equals("jar"))
                {
                    JarURLConnection connection = (JarURLConnection) root.openConnection();

                    this.getLinksFromZipFile(Paths.get(connection.getJarFileURL().toURI()).toFile(), link, found, recursive);
                }
            }

            if (this.clazz.getProtectionDomain().getCodeSource() != null)
            {
                URL location = this.clazz.getProtectionDomain().getCodeSource().getLocation();

                if (location.getProtocol().equals("file"))
                {
                    File file = Paths.get(location.toURI()).toFile();

                    if (file.isFile())
                    {
                        this.getLinksFromZipFile(file, link, found, recursive);
                    }
                }
            }
        }
        catch (Exception e)
        {
            throw new IllegalStateException("Cannot list internal assets: " + link, e);
        }

        links.addAll(found);
    }

    private void getLinksFromZipFile(File file, Link link, Collection<Link> links, boolean recursive) throws IOException
    {
        List<String> paths = this.zipCache.get(file);
        String root = this.internalPrefix + "/";

        if (paths == null)
        {
            paths = new ArrayList<>();

            try (ZipFile zip = new ZipFile(file))
            {
                Enumeration<? extends ZipEntry> entries = zip.entries();

                while (entries.hasMoreElements())
                {
                    String name = entries.nextElement().getName();

                    if (name.startsWith(root) && name.length() > root.length())
                    {
                        paths.add(name.substring(root.length()));
                    }
                }
            }

            this.zipCache.put(file, paths);
        }

        String folder = link.path.isEmpty() || link.path.endsWith("/") ? link.path : link.path + "/";

        for (String path : paths)
        {
            if (!path.startsWith(folder) || path.equals(folder))
            {
                continue;
            }

            int separator = path.indexOf('/', folder.length());

            if (separator < 0)
            {
                links.add(new Link(this.prefix, path));
            }
            else
            {
                links.add(new Link(this.prefix, path.substring(0, separator + 1)));

                if (recursive)
                {
                    while ((separator = path.indexOf('/', separator + 1)) >= 0)
                    {
                        links.add(new Link(this.prefix, path.substring(0, separator + 1)));
                    }

                    links.add(new Link(this.prefix, path));
                }
            }
        }
    }
}
