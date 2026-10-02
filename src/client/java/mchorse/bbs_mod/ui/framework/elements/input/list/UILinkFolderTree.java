package mchorse.bbs_mod.ui.framework.elements.input.list;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.NaturalOrderComparator;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.resources.GifFrames;
import mchorse.bbs_mod.graphics.window.BBSInput;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public class UILinkFolderTree extends UIList<UILinkFolderTree.Node>
{
    private static final int LABEL_TEXT_LEFT = 5;
    private static final int LABEL_RIGHT_PAD = 2;
    private static final int LABEL_ICON_SIZE = 16;
    private static final int LABEL_TEXT_ICON_GAP = 3;
    private static final int INDENT = 10;
    private static final int STRIPE = 3;

    public Consumer<Link> folderCallback;
    public Consumer<Link> fileCallback;

    private final List<Node> roots = new ArrayList<>();

    public UILinkFolderTree(Consumer<Link> folderCallback)
    {
        super(null);

        this.folderCallback = folderCallback;
        this.callback = (list) ->
        {
            Node node = list.get(0);

            if (node.favoriteRoot)
            {
                if (!node.expanded)
                {
                    this.setExpanded(node, true);
                }

                return;
            }

            if (node.file)
            {
                if (this.fileCallback != null)
                {
                    this.fileCallback.accept(node.link);
                }

                return;
            }

            if (!node.expanded)
            {
                this.setExpanded(node, true);
            }

            if (this.folderCallback != null)
            {
                this.folderCallback.accept(node.link);
            }
        };
        this.scroll.scrollItemSize = 16;
        this.scroll.scrollSpeed = 16;
        this.cancelScrolling();
        this.context((menu) ->
        {
            int index = this.getIndexAtCursor(this.getContext());

            if (!this.exists(index))
            {
                return;
            }

            Node node = this.list.get(index);

            if (!node.favoriteRoot)
            {
                this.favoriteMenu(menu, node.link);
            }
        });
        this.rebuild();
    }

    public static String normalize(String path)
    {
        if (path == null || path.isEmpty())
        {
            return "";
        }

        int end = path.length();

        while (end > 0 && path.charAt(end - 1) == '/')
        {
            end -= 1;
        }

        return path.substring(0, end);
    }

    public static boolean sameFolder(Link a, Link b)
    {
        if (a == null || b == null)
        {
            return a == b;
        }

        return a.source.equals(b.source) && normalize(a.path).equals(normalize(b.path));
    }

    public static boolean contains(Link folder, Link child)
    {
        if (folder == null || child == null || !folder.source.equals(child.source))
        {
            return false;
        }

        String a = normalize(folder.path);
        String b = normalize(child.path);

        return a.isEmpty() || b.equals(a) || b.startsWith(a + "/");
    }

    public Link firstRootLink()
    {
        for (Node node : this.roots)
        {
            if (!node.favoriteRoot)
            {
                return node.link;
            }
        }

        return null;
    }

    public void rebuild()
    {
        this.rebuild(null);
    }

    public void rebuild(String source)
    {
        this.roots.clear();

        List<String> keys = new ArrayList<>();

        if (source == null || source.isEmpty())
        {
            keys.addAll(BBSMod.getProvider().getSourceKeys());
            keys.sort((a, b) -> NaturalOrderComparator.compare(true, a, b));
        }
        else
        {
            keys.add(source);
        }

        this.roots.add(this.createFavoritesRoot());

        for (String key : keys)
        {
            this.roots.add(new Node(new Link(key, ""), key, 0, colorFor(key), null));
        }

        this.flatten(null);
    }

    public void favoriteMenu(ContextMenuManager menu, Link link)
    {
        if (link == null)
        {
            return;
        }

        if (this.hasFavorite(link))
        {
            menu.action(Icons.REMOVE, UIKeys.TEXTURE_FAVORITES_REMOVE, () -> this.removeFavorite(link));
        }
        else
        {
            menu.action(Icons.FAVORITE, UIKeys.TEXTURE_FAVORITES_ADD, () -> this.addFavorite(link));
        }
    }

    public void addFavorite(Link link)
    {
        if (link == null || this.hasFavorite(link))
        {
            return;
        }

        BaseValue.edit(BBSSettings.textureFavorites, (v) -> v.get().add(link.toString()));
        this.reloadFavorites(true);
    }

    public void removeFavorite(Link link)
    {
        if (link == null)
        {
            return;
        }

        BaseValue.edit(BBSSettings.textureFavorites, (v) ->
        {
            v.get().removeIf((entry) -> this.matchesFavorite(Link.create(entry), link));
        });
        this.reloadFavorites(false);
    }

    public boolean hasFavorite(Link link)
    {
        if (link == null || BBSSettings.textureFavorites == null)
        {
            return false;
        }

        for (String entry : BBSSettings.textureFavorites.get())
        {
            if (this.matchesFavorite(Link.create(entry), link))
            {
                return true;
            }
        }

        return false;
    }

    public void selectPath(Link folder)
    {
        if (this.roots.isEmpty())
        {
            this.rebuild();
        }

        if (folder == null || folder.source.isEmpty())
        {
            this.flatten(null);
            this.deselect();

            return;
        }

        Node node = this.findOrLoad(folder);

        if (node != null)
        {
            Node parent = node.parent;

            while (parent != null)
            {
                this.load(parent);
                parent.expanded = !parent.children.isEmpty();
                parent = parent.parent;
            }
        }

        this.flatten(node);

        if (node != null)
        {
            this.setCurrent(node);
            this.scrollCurrentIntoView();
        }
    }

    public void reloadParent(Link changed)
    {
        if (changed == null)
        {
            return;
        }

        Node node = this.findLoaded(changed.parent());

        if (node == null)
        {
            Node self = this.findLoaded(changed);

            node = self == null ? null : self.parent;
        }

        if (node != null)
        {
            this.reload(node.link);
        }
    }

    public void reload(Link folder)
    {
        Node node = this.findLoaded(folder);

        if (node == null || !node.loaded)
        {
            return;
        }

        Map<String, Node> existing = new HashMap<>();

        for (Node child : node.children)
        {
            existing.put(normalize(child.link.path), child);
        }

        List<Node> next = new ArrayList<>();

        for (Link link : this.listFolders(node.link))
        {
            Node child = existing.get(normalize(link.path));

            if (child == null)
            {
                child = new Node(link, folderTitle(link), node.depth + 1, node.color, node);
            }

            next.add(child);
        }

        node.children.clear();
        node.children.addAll(next);
        node.expanded = node.expanded && !node.children.isEmpty();
        this.flatten(this.getCurrentFirst());
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (this.scroll.mouseClicked(context))
        {
            return true;
        }

        if (this.area.isInside(context) && context.mouseButton == 0)
        {
            int index = this.scroll.getIndex(context.mouseX, context.mouseY);

            if (this.exists(index))
            {
                Node node = this.list.get(index);
                int y = this.rowY(index);

                if (this.showsArrow(node) && this.isOnArrow(context, y))
                {
                    this.setExpanded(node, !node.expanded);

                    return true;
                }
            }
        }

        return super.subMouseClicked(context);
    }

    @Override
    public boolean navigateArrows(UIContext context)
    {
        Node node = this.getCurrentFirst();

        if (node != null && context.isPressed(BBSInput.KEY_LEFT))
        {
            if (node.expanded)
            {
                this.setExpanded(node, false);
            }
            else if (node.parent != null)
            {
                this.setCurrent(node.parent);
                this.scrollCurrentIntoView();
                this.onSelectionMoved();
            }

            return true;
        }

        if (node != null && context.isPressed(BBSInput.KEY_RIGHT))
        {
            this.load(node);

            if (!node.children.isEmpty() && !node.expanded)
            {
                this.setExpanded(node, true);
            }

            return true;
        }

        return super.navigateArrows(context);
    }

    @Override
    protected void onSelectionMoved()
    {
        Node node = this.getCurrentFirst();

        if (node == null || node.favoriteRoot)
        {
            return;
        }

        if (node.file)
        {
            if (this.fileCallback != null)
            {
                this.fileCallback.accept(node.link);
            }

            return;
        }

        if (this.folderCallback != null)
        {
            this.folderCallback.accept(node.link);
        }
    }

    @Override
    public void renderListElement(UIContext context, Node element, int i, int x, int y, boolean hover, boolean selected)
    {
        this.renderElementPart(context, element, i, x, y, hover, selected);
    }

    @Override
    protected void renderElementPart(UIContext context, Node element, int i, int x, int y, boolean hover, boolean selected)
    {
        int h = this.scroll.scrollItemSize;
        int contentRight = this.contentRight();

        if (selected)
        {
            context.batcher.gradientHBox(x, y, contentRight, y + h, Colors.setA(element.color, 0.25F), Colors.setA(element.color, 0.06F));
        }

        if (hover)
        {
            context.batcher.gradientHBox(x, y, contentRight, y + h, Colors.setA(element.color, 0.2F), Colors.setA(element.color, 0.04F));
        }

        if (element.depth == 0)
        {
            context.batcher.box(x, y, x + STRIPE, y + h, element.color | Colors.A100);
        }

        boolean arrow = this.showsArrow(element);
        int arrowX = contentRight - LABEL_RIGHT_PAD - LABEL_ICON_SIZE;
        FontRenderer font = context.batcher.getFont();
        int textColor = hover || selected ? Colors.WHITE : Colors.setA(Colors.WHITE, 0.75F);
        int iconX = x + LABEL_TEXT_LEFT + element.depth * INDENT;
        int textX = iconX + LABEL_ICON_SIZE;
        int textRight = arrow ? arrowX - LABEL_TEXT_ICON_GAP : contentRight - LABEL_RIGHT_PAD;
        String label = font.limitToWidth(element.title, Math.max(0, textRight - textX));
        int my = y + h / 2;

        context.batcher.icon(iconFor(element), textColor, iconX, my - 8);
        context.batcher.textShadow(label, textX, my - font.getHeight() / 2, textColor);

        if (arrow)
        {
            context.batcher.icon(element.expanded ? Icons.ARROW_SMALL_DOWN : Icons.ARROW_SMALL, arrowX, my - 8);
        }
    }

    @Override
    protected String elementToString(UIContext context, int i, Node element)
    {
        return element.title;
    }

    private void setExpanded(Node node, boolean expanded)
    {
        if (expanded)
        {
            this.load(node);

            if (node.children.isEmpty())
            {
                return;
            }
        }

        Node keep = this.getCurrentFirst();

        if (!expanded && keep != null && this.isAncestor(node, keep))
        {
            keep = node;
        }

        node.expanded = expanded;
        this.flatten(keep);
    }

    private void load(Node node)
    {
        if (node.loaded || node.file)
        {
            node.loaded = true;

            return;
        }

        if (node.favoriteRoot)
        {
            node.loaded = true;
            this.fillFavorites(node);

            return;
        }

        node.loaded = true;

        for (Link link : this.listFolders(node.link))
        {
            node.children.add(new Node(link, folderTitle(link), node.depth + 1, node.color, node));
        }
    }

    private List<Link> listFolders(Link folder)
    {
        Collection<Link> links = BBSMod.getProvider().getLinksFromPath(folder, false);
        List<Link> folders = new ArrayList<>();

        for (Link link : links)
        {
            if (link.path.endsWith("/"))
            {
                folders.add(link);
            }
        }

        folders.sort((a, b) -> NaturalOrderComparator.compare(true, folderTitle(a), folderTitle(b)));

        return folders;
    }

    private Node findOrLoad(Link folder)
    {
        Node root = null;

        for (Node node : this.roots)
        {
            if (!node.favoriteRoot && node.link.source.equals(folder.source))
            {
                root = node;

                break;
            }
        }

        if (root == null)
        {
            return null;
        }

        String path = normalize(folder.path);

        if (path.isEmpty())
        {
            return root;
        }

        Node current = root;
        String[] parts = path.split("/");

        for (String part : parts)
        {
            if (part.isEmpty())
            {
                continue;
            }

            this.load(current);

            Node next = null;

            for (Node child : current.children)
            {
                if (folderTitle(child.link).equals(part))
                {
                    next = child;

                    break;
                }
            }

            if (next == null)
            {
                return current;
            }

            current = next;
        }

        return current;
    }

    private Node findLoaded(Link folder)
    {
        return this.findLoaded(this.roots, folder);
    }

    private Node findLoaded(List<Node> nodes, Link folder)
    {
        for (Node node : nodes)
        {
            if (sameFolder(node.link, folder))
            {
                return node;
            }

            if (node.loaded)
            {
                Node child = this.findLoaded(node.children, folder);

                if (child != null)
                {
                    return child;
                }
            }
        }

        return null;
    }

    private void flatten(Node keep)
    {
        this.list.clear();

        for (Node root : this.roots)
        {
            this.collect(root);
        }

        this.update();

        if (keep != null)
        {
            if (this.list.indexOf(keep) < 0)
            {
                Node parent = keep.parent;

                while (parent != null && this.list.indexOf(parent) < 0)
                {
                    parent = parent.parent;
                }

                keep = parent;
            }

            if (keep != null)
            {
                this.setCurrent(keep);
            }
        }
    }

    private void collect(Node node)
    {
        this.list.add(node);

        if (node.expanded)
        {
            for (Node child : node.children)
            {
                this.collect(child);
            }
        }
    }

    private boolean showsArrow(Node node)
    {
        return !node.loaded || !node.children.isEmpty();
    }

    private boolean isAncestor(Node ancestor, Node node)
    {
        Node parent = node;

        while (parent != null)
        {
            if (parent == ancestor)
            {
                return true;
            }

            parent = parent.parent;
        }

        return false;
    }

    private boolean isOnArrow(UIContext context, int y)
    {
        int arrowX = this.contentRight() - LABEL_RIGHT_PAD - LABEL_ICON_SIZE;
        int h = this.scroll.scrollItemSize;

        return context.mouseX >= arrowX && context.mouseX < this.contentRight()
            && context.mouseY >= y && context.mouseY < y + h;
    }

    private int rowY(int index)
    {
        return this.area.y + index * this.scroll.scrollItemSize - (int) this.scroll.getScroll();
    }

    private int contentRight()
    {
        return this.area.ex() - (this.scroll.hasScrollbar() ? this.scroll.getScrollbarWidth() : 0);
    }

    private static String folderTitle(Link link)
    {
        return StringUtils.fileName(link.path).replace("/", "");
    }

    private static int colorFor(String source)
    {
        if (source.equals(Link.ASSETS))
        {
            return Colors.GARFIELD;
        }

        if (source.equals("http"))
        {
            return Colors.RED;
        }

        if (source.equals("https"))
        {
            return Colors.BLUE;
        }

        if (source.equals("minecraft"))
        {
            return Colors.GREEN;
        }

        float hue = Math.floorMod(source.hashCode(), 360) / 360F;

        return Colors.HSVtoRGB(hue, 0.55F, 0.9F).getRGBColor();
    }

    private Node createFavoritesRoot()
    {
        Node node = new Node(new Link("", ""), UIKeys.TEXTURE_FAVORITES.get(), 0, Colors.YELLOW, null);

        node.favoriteRoot = true;
        node.loaded = true;
        this.fillFavorites(node);
        node.expanded = !node.children.isEmpty();

        return node;
    }

    private void fillFavorites(Node root)
    {
        root.children.clear();

        if (BBSSettings.textureFavorites == null)
        {
            return;
        }

        for (String entry : BBSSettings.textureFavorites.get())
        {
            Link link = Link.create(entry);
            String title = folderTitle(link);

            if (title.isEmpty())
            {
                title = link.source.isEmpty() ? entry : link.source;
            }

            Node child = new Node(link, title, 1, Colors.YELLOW, root);

            child.file = isFileLink(link);
            child.loaded = true;
            root.children.add(child);
        }
    }

    private void reloadFavorites(boolean expand)
    {
        Node keep = this.getCurrentFirst();
        Node favorites = null;

        for (Node node : this.roots)
        {
            if (node.favoriteRoot)
            {
                favorites = node;

                break;
            }
        }

        if (favorites == null)
        {
            return;
        }

        this.fillFavorites(favorites);

        if (expand)
        {
            favorites.expanded = !favorites.children.isEmpty();
        }
        else
        {
            favorites.expanded = favorites.expanded && !favorites.children.isEmpty();
        }

        this.flatten(keep);
    }

    private boolean matchesFavorite(Link a, Link b)
    {
        if (a.equals(b))
        {
            return true;
        }

        return !isFileLink(a) && !isFileLink(b) && sameFolder(a, b);
    }

    private static boolean isFileLink(Link link)
    {
        return link.path.endsWith(".png") || GifFrames.isGif(link);
    }

    private static Icon iconFor(Node node)
    {
        if (node.favoriteRoot)
        {
            return Icons.FAVORITE;
        }

        if (node.file)
        {
            return Icons.FILE;
        }

        if (node.depth != 0)
        {
            return Icons.FOLDER;
        }

        if (node.link.source.equals(Link.ASSETS))
        {
            return Icons.GLOBE;
        }

        if (node.link.source.equals("http") || node.link.source.equals("https"))
        {
            return Icons.LINK;
        }

        if (node.link.source.equals("minecraft"))
        {
            return Icons.BLOCK;
        }

        return Icons.FOLDER;
    }

    public static class Node
    {
        public final Link link;
        public final String title;
        public final int depth;
        public final int color;
        public final Node parent;
        public final List<Node> children = new ArrayList<>();
        public boolean expanded;
        public boolean loaded;
        public boolean favoriteRoot;
        public boolean file;

        public Node(Link link, String title, int depth, int color, Node parent)
        {
            this.link = link;
            this.title = title;
            this.depth = depth;
            this.color = color;
            this.parent = parent;
        }
    }
}
