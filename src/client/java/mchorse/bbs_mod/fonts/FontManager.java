package mchorse.bbs_mod.fonts;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.utils.watchdog.IWatchDogListener;
import mchorse.bbs_mod.utils.watchdog.WatchDogEvent;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * TrueType fonts from the "fonts" assets folder, loaded on demand as {@link SDFFont}s.
 */
public class FontManager implements IWatchDogListener
{
    public static final String FOLDER = "fonts";

    public static final int MIN_SIZE = 4;
    public static final int MAX_SIZE = 96;

    private static final long DELETE_MS = 30_000;

    private final Map<Link, FontEntry> fonts = new HashMap<>();

    public static boolean isFont(String path)
    {
        String lower = path.toLowerCase();

        return lower.endsWith(".ttf") || lower.endsWith(".otf");
    }

    public static List<Link> getFontLinks()
    {
        List<Link> links = new ArrayList<>();

        for (Link link : BBSMod.getProvider().getLinksFromPath(Link.assets(FOLDER)))
        {
            if (isFont(link.path))
            {
                links.add(link);
            }
        }

        return links;
    }

    public static File getFolder()
    {
        return new File(BBSMod.getAssetsFolder(), FOLDER);
    }

    /**
     * Returns null when there is no such font file, so the caller falls back to Minecraft's font.
     */
    public SDFFont get(Link link)
    {
        if (link == null)
        {
            return null;
        }

        FontEntry entry = this.fonts.get(link);

        if (entry == null)
        {
            entry = new FontEntry(this.load(link));

            this.fonts.put(link, entry);
        }

        entry.lastUsed = System.currentTimeMillis();

        return entry.font;
    }

    public void update()
    {
        long now = System.currentTimeMillis();
        Iterator<FontEntry> it = this.fonts.values().iterator();

        while (it.hasNext())
        {
            FontEntry entry = it.next();

            if (now - entry.lastUsed > DELETE_MS)
            {
                entry.delete();
                it.remove();
            }
        }
    }

    @Override
    public void accept(Path path, WatchDogEvent event)
    {
        if (!isFont(path.toString()))
        {
            return;
        }

        Link link = BBSMod.getProvider().getLink(path.toFile());
        FontEntry entry = link == null ? null : this.fonts.remove(link);

        if (entry != null)
        {
            entry.delete();
        }
    }

    public void delete()
    {
        for (FontEntry entry : this.fonts.values())
        {
            entry.delete();
        }

        this.fonts.clear();
    }

    private SDFFont load(Link link)
    {
        File file = BBSMod.getProvider().getFile(link);

        if (file == null || !file.isFile())
        {
            return null;
        }

        try
        {
            return SDFFont.load(file);
        }
        catch (Exception e)
        {
            e.printStackTrace();

            return null;
        }
    }

    private static class FontEntry
    {
        public final SDFFont font;
        public long lastUsed = System.currentTimeMillis();

        public FontEntry(SDFFont font)
        {
            this.font = font;
        }

        public void delete()
        {
            if (this.font != null)
            {
                this.font.delete();
            }
        }
    }
}
