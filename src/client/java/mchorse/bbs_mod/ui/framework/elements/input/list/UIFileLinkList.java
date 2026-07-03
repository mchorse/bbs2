package mchorse.bbs_mod.ui.framework.elements.input.list;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.NaturalOrderComparator;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

public class UIFileLinkList extends UIList<UIFileLinkList.FileLink>
{
    public Consumer<Link> fileCallback;
    public Link path = new Link("", "");
    public Predicate<Link> filter;

    /** When true the list shows a flat search result (recursive/global) rendered as "filename - path". */
    public boolean flat;

    public UIFileLinkList(Consumer<Link> fileCallback)
    {
        super(null);

        this.callback = (list) ->
        {
            FileLink fileLink = list.get(0);

            if (!fileLink.folder)
            {
                if (this.fileCallback != null)
                {
                    this.fileCallback.accept(fileLink.link);
                }
            }
            else
            {
                this.setPath(fileLink.link, !fileLink.title.equals(".."));
            }
        };
        this.fileCallback = fileCallback;
        this.scroll.scrollItemSize = 16;
        this.scroll.scrollSpeed = 16;
    }

    public UIFileLinkList filter(Predicate<Link> filter)
    {
        this.filter = filter;

        return this;
    }

    public void setPath(Link link)
    {
        this.setPath(link, true);
    }

    /**
     * Set current link
     */
    public void setPath(Link link, boolean fastForward)
    {
        this.flat = false;

        if (link == null || link.source.isEmpty())
        {
            this.clear();

            for (String source : BBSMod.getProvider().getSourceKeys())
            {
                this.add(new FileLink(source, new Link(source, ""), true));
            }

            this.path = new Link("", "");

            this.sort();
        }
        else
        {
            Collection<Link> links = BBSMod.getProvider().getLinksFromPath(link, false);

            if (fastForward && links.size() == 1)
            {
                Link first = links.iterator().next();

                if (first.path.endsWith("/"))
                {
                    this.setPath(first);

                    return;
                }
            }

            this.path = link;

            FileLink parent = link.path.isEmpty()
                ? new FileLink("..", new Link("", ""), true)
                : new FileLink("..", new Link(link.source, StringUtils.parentPath(link.path)), true);

            this.clear();
            this.add(parent);

            for (Link l : links)
            {
                if (this.filter == null || this.filter.test(l))
                {
                    this.add(new FileLink(StringUtils.fileName(l.path).replaceAll("/", ""), l, l.path.endsWith("/")));
                }
            }

            this.sort();
        }
    }

    /**
     * Re-read the current folder from disk, keeping the selected entry and scroll position.
     * Used to reflect filesystem changes reported by the watch dog.
     */
    public void reload()
    {
        FileLink selected = this.getCurrentFirst();
        double scroll = this.scroll.getScroll();

        this.setPath(this.path, false);

        if (selected != null)
        {
            this.setCurrent(selected.link);
        }

        this.scroll.setScroll(scroll);
    }

    /**
     * Show a flat list of result links (recursive or global search) instead of a folder listing.
     * Entries carry no parent ".." and render as "filename - path"; used by the texture picker's
     * Ctrl+E (recursive) and Ctrl+F (global) search modes.
     */
    public void setResults(Collection<Link> links)
    {
        this.flat = true;

        this.clear();

        List<FileLink> result = new ArrayList<>();

        for (Link link : links)
        {
            if (this.filter == null || this.filter.test(link))
            {
                result.add(new FileLink(StringUtils.fileName(link.path).replaceAll("/", ""), link, false));
            }
        }

        this.add(result);
        this.sort();
    }

    public void setCurrent(Link link)
    {
        this.setCurrent(link, false);
    }

    public void setCurrent(Link link, boolean scroll)
    {
        this.deselect();

        if (link == null)
        {
            return;
        }

        for (FileLink entry : this.list)
        {
            if (entry.link.equals(link))
            {
                if (scroll) this.setCurrentScroll(entry);
                else this.setCurrent(entry);

                return;
            }
        }
    }

    @Override
    protected boolean sortElements()
    {
        this.list.sort((a, b) ->
        {
            if (a.folder != b.folder)
            {
                return a.folder ? -1 : 1;
            }

            return NaturalOrderComparator.compare(true, a.title, b.title);
        });

        return true;
    }

    @Override
    protected void renderElementPart(UIContext context, FileLink element, int i, int x, int y, boolean hover, boolean selected)
    {
        context.batcher.icon(element.folder ? Icons.FOLDER : Icons.IMAGE, Colors.setA(Colors.WHITE, hover ? 0.75F : 0.6F), x + 2, y);
        context.batcher.textShadow(element.title, x + 20, y + 4, hover ? Colors.HIGHLIGHT : Colors.WHITE);

        /* In flat search mode append the containing path after the filename, in a dimmer color */
        if (this.flat && element.link != null)
        {
            FontRenderer font = context.batcher.getFont();
            int nameW = font.getWidth(element.title);
            String path = font.limitToWidth(" - " + element.link.path, this.area.w - 20 - nameW - 6);

            context.batcher.textShadow(path, x + 20 + nameW, y + 4, Colors.setA(Colors.WHITE, 0.4F));
        }
    }

    @Override
    protected String elementToString(UIContext context, int i, FileLink element)
    {
        return this.flat && element.link != null ? element.link.toString() : element.title;
    }

    public static class FileLink
    {
        public String title;
        public Link link;
        public boolean folder;

        public FileLink(String title, Link link, boolean folder)
        {
            this.title = title;
            this.link = link;
            this.folder = folder;
        }
    }
}