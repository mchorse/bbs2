package mchorse.bbs_mod.ui.framework.elements.input.list;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.NaturalOrderComparator;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.util.math.MatrixStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

public class UIFileLinkList extends UIList<UIFileLinkList.FileLink>
{
    private static final int[] VIEW_SIZES = {0, 16, 24, 32, 48, 64, 96, 128};

    public Consumer<Link> fileCallback;
    public Link path = new Link("", "");
    public Predicate<Link> filter;
    public boolean parentEntry = true;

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
                this.setPath(fileLink.link, !fileLink.isParent());
            }
        };
        this.fileCallback = fileCallback;
        this.scroll.scrollItemSize = 16;
        this.scroll.scrollSpeed = 16;

        this.setGridSize(VIEW_SIZES[4]);
    }

    public UIFileLinkList filter(Predicate<Link> filter)
    {
        this.filter = filter;

        return this;
    }

    public UIFileLinkList parentEntry(boolean parentEntry)
    {
        this.parentEntry = parentEntry;

        return this;
    }

    public FileLink getHoverLink(UIContext context)
    {
        if (this.isGrid())
        {
            return this.getElementAt(this.getGridIndexAt(context.mouseX, context.mouseY));
        }

        int index = this.getIndexAtCursor(context);

        return this.exists(index) ? this.list.get(index) : null;
    }

    /**
     * Step between the list and the 16/32/64px preview grids (+1 bigger, -1 smaller), clamped at the
     * ends.
     */
    public void cycleGridSize(int direction)
    {
        int index = 0;

        for (int i = 0; i < VIEW_SIZES.length; i++)
        {
            if (VIEW_SIZES[i] == this.getGridSize())
            {
                index = i;

                break;
            }
        }

        index = MathUtils.clamp(index + direction, 0, VIEW_SIZES.length - 1);

        this.setGridSize(VIEW_SIZES[index]);
    }

    @Override
    public boolean subMouseScrolled(UIContext context)
    {
        /* Ctrl + wheel over the list cycles the preview grid instead of scrolling */
        if (Window.isCtrlPressed() && this.area.isInside(context))
        {
            this.cycleGridSize(context.mouseWheel > 0 ? 1 : -1);

            return true;
        }

        return super.subMouseScrolled(context);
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

            this.clear();
            this.addParentEntry();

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

    private void addParentEntry()
    {
        if (this.parentEntry && (this.flat || !this.path.source.isEmpty()))
        {
            Link parent = this.flat ? this.path : this.path.path.isEmpty() ? new Link("", "") : this.path.parent();

            this.add(new FileLink("../", parent, true));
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

    public void setResults(Collection<Link> links)
    {
        this.flat = true;

        this.clear();
        this.addParentEntry();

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
    protected boolean matchesFilter(FileLink element, int index, String filter, String qwerty)
    {
        return element.isParent() || super.matchesFilter(element, index, filter, qwerty);
    }

    @Override
    protected boolean sortElements()
    {
        this.list.sort((a, b) ->
        {
            if (a.isParent() != b.isParent())
            {
                return a.isParent() ? -1 : 1;
            }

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
        context.batcher.icon(element.isParent() ? Icons.IN : element.folder ? Icons.FOLDER : Icons.IMAGE, Colors.setA(Colors.WHITE, hover ? 0.75F : 0.6F), x + 2, y);
        context.batcher.textShadow(element.title, x + 20, y + 4, hover ? Colors.HIGHLIGHT : Colors.WHITE);

        /* In flat search mode append the containing path after the filename, in a dimmer color */
        if (this.flat && element.link != null && !element.isParent())
        {
            FontRenderer font = context.batcher.getFont();
            int nameW = font.getWidth(element.title);
            String path = font.limitToWidth(" - " + element.link.path, this.area.w - 20 - nameW - 6);

            context.batcher.textShadow(path, x + 20 + nameW, y + 4, Colors.setA(Colors.WHITE, 0.4F));
        }
    }

    @Override
    protected void renderGridCellPart(UIContext context, FileLink element, int i, int x, int y, int w, int h, boolean hover, boolean selected)
    {
        int preview = this.gridSize;
        int boxX = x + (w - preview) / 2;
        int boxY = y + GRID_CELL_PADDING;

        if (element.folder)
        {
            /* Magnify the folder icon to fill the preview box with a scaled matrix (drawing it at its
             * native size), so it grows with the grid instead of tiling across the cell */
            MatrixStack matrices = context.batcher.getContext().getMatrices();
            Icon icon = element.isParent() ? Icons.IN : Icons.FOLDER;
            float scale = preview / (float) icon.w;

            matrices.push();
            matrices.translate(boxX, boxY, 0F);
            matrices.scale(scale, scale, 1F);
            context.batcher.icon(icon, Colors.setA(Colors.WHITE, hover ? 0.9F : 0.7F), 0, 0);
            matrices.pop();
        }
        else
        {
            /* Checkered backdrop, the texture scaled to fit, and an outline framing the cell */
            context.batcher.iconArea(Icons.CHECKBOARD, Colors.setA(Colors.WHITE, 0.7F), boxX, boxY, preview, preview);

            Texture texture = context.render.getTextures().getTexture(element.link);

            if (texture != null)
            {
                float scale = Math.min(preview / (float) texture.width, preview / (float) texture.height);
                int dw = Math.max(1, Math.round(texture.width * scale));
                int dh = Math.max(1, Math.round(texture.height * scale));

                context.batcher.fullTexturedBox(texture, boxX + (preview - dw) / 2, boxY + (preview - dh) / 2, dw, dh);
            }

            context.batcher.outline(boxX, boxY, boxX + preview, boxY + preview, hover ? Colors.HIGHLIGHT : Colors.A25);
        }

        /* Filename underneath, clipped to the cell width and centered */
        FontRenderer font = context.batcher.getFont();
        String label = font.limitToWidth(element.title, w - 4);

        context.batcher.textShadow(label, x + (w - font.getWidth(label)) / 2, boxY + preview + 2, hover ? Colors.HIGHLIGHT : Colors.WHITE);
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

        public boolean isParent()
        {
            return this.folder && this.title.equals("../");
        }
    }
}
