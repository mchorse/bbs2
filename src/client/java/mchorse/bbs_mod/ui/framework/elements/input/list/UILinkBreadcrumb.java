package mchorse.bbs_mod.ui.framework.elements.input.list;

import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/**
 * Clickable breadcrumb bar for a {@link Link} folder path.
 *
 * Renders the current folder as a row of clickable segments (e.g. "assets / textures / block");
 * clicking a segment fires the navigation callback with that ancestor's link. Ancestor links are
 * derived with {@link Link#parent()} so they navigate exactly like the file list's ".." entry.
 * When the trail is wider than the element it anchors to the right (keeping the current folder
 * visible) and clips on the left.
 */
public class UILinkBreadcrumb extends UIElement
{
    private static final String SEPARATOR = " / ";

    public Consumer<Link> callback;

    private List<Segment> segments = new ArrayList<>();

    public UILinkBreadcrumb(Consumer<Link> callback)
    {
        super();

        this.callback = callback;
    }

    public void setPath(Link path)
    {
        this.segments.clear();

        if (path == null || path.source.isEmpty())
        {
            return;
        }

        /* Strip trailing slashes so the parent-walk doesn't yield a duplicate leaf segment */
        String trimmed = path.path;

        while (trimmed.endsWith("/"))
        {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }

        /* Walk from the current folder up to the source root, collecting ancestor links */
        List<Link> chain = new ArrayList<>();
        Link link = new Link(path.source, trimmed);

        while (!link.path.isEmpty())
        {
            chain.add(link);
            link = link.parent();
        }

        chain.add(new Link(path.source, ""));
        Collections.reverse(chain);

        for (Link ancestor : chain)
        {
            String label = ancestor.path.isEmpty() ? ancestor.source : StringUtils.fileName(ancestor.path);

            this.segments.add(new Segment(label, ancestor));
        }
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (context.mouseButton == 0 && this.area.isInside(context))
        {
            for (Segment segment : this.segments)
            {
                if (context.mouseX >= segment.x && context.mouseX < segment.x + segment.w)
                {
                    if (this.callback != null)
                    {
                        this.callback.accept(segment.link);
                    }

                    return true;
                }
            }
        }

        return super.subMouseClicked(context);
    }

    @Override
    public void render(UIContext context)
    {
        FontRenderer font = context.batcher.getFont();
        int separator = font.getWidth(SEPARATOR);

        /* Measure the whole trail so it can be right-anchored when it overflows */
        int total = 0;

        for (int i = 0; i < this.segments.size(); i++)
        {
            total += (i > 0 ? separator : 0) + font.getWidth(this.segments.get(i).label);
        }

        int x = total > this.area.w ? this.area.ex() - total : this.area.x;
        int y = this.area.my() - font.getHeight() / 2;

        context.batcher.clip(this.area, context);

        for (int i = 0; i < this.segments.size(); i++)
        {
            Segment segment = this.segments.get(i);

            if (i > 0)
            {
                context.batcher.text(SEPARATOR, x, y, Colors.setA(Colors.WHITE, 0.3F));
                x += separator;
            }

            int w = font.getWidth(segment.label);
            boolean last = i == this.segments.size() - 1;
            boolean hover = this.area.isInside(context) && context.mouseX >= x && context.mouseX < x + w;
            int color = hover ? Colors.HIGHLIGHT : Colors.setA(Colors.WHITE, last ? 1F : 0.6F);

            segment.x = x;
            segment.w = w;

            context.batcher.text(segment.label, x, y, color);

            x += w;
        }

        context.batcher.unclip(context);

        super.render(context);
    }

    private static class Segment
    {
        public String label;
        public Link link;
        public int x;
        public int w;

        public Segment(String label, Link link)
        {
            this.label = label;
            this.link = link;
        }
    }
}
