package mchorse.bbs_mod.ui.framework.elements.input;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSResources;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.importers.IImportPathProvider;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.resources.packs.URLSourcePack;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.textures.UITexturePainter;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UISeparator;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.context.UISimpleBarContextMenu;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIFileLinkList;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIFilteredLinkList;
import mchorse.bbs_mod.ui.framework.elements.input.list.UILinkBreadcrumb;
import mchorse.bbs_mod.ui.framework.elements.input.list.UILinkFolderTree;
import mchorse.bbs_mod.ui.framework.elements.input.multilink.UIMultiLinkEditor;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIConfirmOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIListOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;

import mchorse.bbs_mod.ui.framework.elements.utils.EventPropagation;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.help.IUIHelpBlocker;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.context.UICrudContextMenu;
import mchorse.bbs_mod.ui.utils.presets.UICopyPasteController;
import mchorse.bbs_mod.ui.utils.presets.UIPresetContextMenu;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.FIOUtils;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.presets.PresetManager;
import mchorse.bbs_mod.utils.resources.FilteredLink;
import mchorse.bbs_mod.utils.resources.GifFrames;
import mchorse.bbs_mod.utils.resources.LinkUtils;
import mchorse.bbs_mod.utils.resources.MultiLink;
import mchorse.bbs_mod.utils.watchdog.IWatchDogListener;
import mchorse.bbs_mod.utils.watchdog.WatchDog;
import mchorse.bbs_mod.utils.watchdog.WatchDogEvent;
import org.apache.commons.io.IOUtils;
import mchorse.bbs_mod.graphics.window.BBSInput;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

public class UITexturePicker extends UIElement implements IImportPathProvider, IUIHelpBlocker, IWatchDogListener
{
    private static final int PAD = UIConstants.MARGIN;
    private static final int GAP = UIConstants.MARGIN;
    private static final int BAR = 20;
    private static final int TREE = 160;
    private static final int BREADCRUMB = 16;
    private static final int MULTI_LIST = 16 * 6;

    private static final int SEARCH_NONE = 0;
    private static final int SEARCH_RECURSIVE = 1;
    private static final int SEARCH_GLOBAL = 2;

    private static int lastGridSize = 48;

    /* Top bar */
    public UITextbox search;
    public UIIcon close;
    public UILinkBreadcrumb breadcrumb;

    /* Left folder tree */
    public UIElement sidebar;
    public UILinkFolderTree tree;
    public UIFilteredLinkList multiList;

    /* Right column: info bar, grid, optional URL field */
    public UIElement right;
    public UIElement infoBar;
    public UIIcon linear;
    public UIIcon mipmap;
    public UIIcon folder;
    public UIIcon multiToggle;
    private UIElement barIcons;

    /* Center file navigator */
    public UIElement navigator;
    public UIFileLinkList picker;
    public UITextbox url;

    /* Overlays over the navigator */
    public UIMultiLinkEditor editor;
    public UIIcon editorBack;
    public UITexturePainter pixelEditor;

    public Consumer<Link> callback;

    public MultiLink multiLink;
    public FilteredLink currentFiltered;
    public Link current;

    private String initialModelPreview;
    private String initialModelMaterial;
    private boolean canBeClosed = true;

    private int searchMode;

    private UICopyPasteController copyPasteController;

    public static UITexturePicker open(UIContext context, Link current, Consumer<Link> callback)
    {
        return open(context.menu.overlay, current, callback);
    }

    public static UITexturePicker open(UIElement parent, Link current, Consumer<Link> callback)
    {
        if (!parent.getChildren(UITexturePicker.class).isEmpty())
        {
            return null;
        }

        UITexturePicker picker = new UITexturePicker(callback);

        picker.full(parent);
        picker.resize();
        picker.fill(current);

        parent.add(picker);

        return picker;
    }

    public static List<Link> collectAllTextures()
    {
        Set<Link> links = new LinkedHashSet<>();

        for (Link link : BBSMod.getProvider().getLinksFromPath(Link.assets("")))
        {
            String string = link.toString();

            if ((string.endsWith(".png") || GifFrames.isGif(link)) && !string.contains(":textures/banners/")) links.add(link);
        }

        for (Link link : BBSMod.getProvider().getLinksFromPath(new Link("http", "")))
        {
            if (link.toString().contains(".png") || link.toString().contains(GifFrames.EXTENSION)) links.add(link);
        }

        for (Link link : BBSMod.getProvider().getLinksFromPath(new Link("https", "")))
        {
            if (link.toString().contains(".png") || link.toString().contains(GifFrames.EXTENSION)) links.add(link);
        }

        return new ArrayList<>(links);
    }

    public static void findAllTextures(UIContext context, Link current, Consumer<String> callback)
    {
        List<String> list = new ArrayList<>();

        for (Link link : collectAllTextures())
        {
            list.add(link.toString());
        }

        UIListOverlayPanel panel = new UIListOverlayPanel(UIKeys.TEXTURE_FIND_TITLE, callback);

        panel.list.list.background();
        panel.addValues(list);
        panel.list.list.sort();

        if (current != null)
        {
            panel.setValue(current.toString());
        }

        UIOverlay.addOverlay(context, panel);
    }

    public UITexturePicker(Consumer<Link> callback)
    {
        super();

        this.copyPasteController = new UICopyPasteController(PresetManager.TEXTURES, "_CopyTexture")
            .supplier(this::copyLink)
            .consumer((data, x, y) -> this.pasteLink(this.parseLink(data)))
            .canCopy(() -> this.current != null);

        this.callback = callback;

        this.createNavigator();
        this.createSidebar();
        this.createInfoBar();
        this.createTopBar();

        this.editor = new UIMultiLinkEditor(this);
        this.editor.setVisible(false);
        this.editorBack = new UIIcon(Icons.ARROW_LEFT, (b) -> this.hideEditor());
        this.editorBack.setVisible(false);

        this.layout();

        this.add(this.close, this.search, this.breadcrumb, this.sidebar, this.right, this.editor, this.editorBack);

        this.keys().ignoreFocus();
        this.keys().register(Keys.TEXTURE_PICKER_EDIT, this::togglePixelEditor);
        this.keys().register(Keys.TEXTURE_PICKER_OPEN_FOLDER, this::openFolder);

        this.fill(null);
        this.markContainer().eventPropagataion(EventPropagation.BLOCK);
    }

    private void createTopBar()
    {
        this.search = new UITextbox(1000, (str) -> this.picker.filter(str));
        this.search.placeholder(UIKeys.GENERAL_SEARCH);
        this.close = new UIIcon(Icons.CLOSE, (b) -> this.close());

        this.context((menu) ->
        {
            UISimpleBarContextMenu bar = new UISimpleBarContextMenu();

            UIPresetContextMenu.attach(bar, this.copyPasteController)
                .labels(UIKeys.TEXTURE_EDITOR_CONTEXT_COPY, UIKeys.TEXTURE_EDITOR_CONTEXT_PASTE);
            menu.custom(bar);

            if (this.current != null)
            {
                menu.action(Icons.COPY, UIKeys.TEXTURES_COPY, () -> Window.setClipboard(this.current.toString()));
            }

            File file = BBSMod.getProvider().getFile(this.current);

            if (file != null && file.isFile() && file.getName().endsWith(".png"))
            {
                menu.action(Icons.ADD, UIKeys.TEXTURES_CREATE_MCMETA, () ->
                {
                    FIOUtils.writeTextSilently(new File(file.getAbsolutePath() + ".mcmeta"), "{\"animation\":{\"frametime\":2}}");
                });
            }

            menu.action(Icons.DOWNLOAD, UIKeys.TEXTURES_DOWNLOAD, () -> this.download(""));

            UIFileLinkList.FileLink hover = this.picker.area.isInside(this.getContext())
                ? this.picker.getHoverLink(this.getContext())
                : null;

            if (hover != null && !hover.isParent())
            {
                this.tree.favoriteMenu(menu, hover.link);
            }
            else if (hover == null && this.current != null)
            {
                this.tree.favoriteMenu(menu, this.current);
            }
        });
    }

    private void createInfoBar()
    {
        this.infoBar = new UIElement();

        this.linear = new UIIcon(Icons.FADING, (b) -> this.setTextureFilter(!b.isActive(), this.mipmap.isActive()));
        this.linear.tooltip(UIKeys.TEXTURES_LINEAR, Direction.BOTTOM);
        this.linear.highlight(() -> this.linear.isActive() ? Direction.BOTTOM : null);
        this.mipmap = new UIIcon(Icons.GALLERY, (b) -> this.setTextureFilter(this.linear.isActive(), !b.isActive()));
        this.mipmap.tooltip(UIKeys.TEXTURES_MIPMAP, Direction.BOTTOM);
        this.mipmap.highlight(() -> this.mipmap.isActive() ? Direction.BOTTOM : null);

        this.folder = new UIIcon(Icons.FOLDER, (b) -> this.openFolder());
        this.folder.tooltip(UIKeys.TEXTURE_OPEN_FOLDER, Direction.BOTTOM);

        this.multiToggle = new UIIcon(Icons.MATERIAL, (b) -> this.toggleMulti());
        this.multiToggle.tooltip(UIKeys.TEXTURE_MULTISKIN, Direction.BOTTOM);
        this.multiToggle.highlight(() -> this.multiLink != null ? Direction.BOTTOM : null);

        this.barIcons = UI.row(0, this.linear, this.mipmap, this.folder, this.multiToggle, new UISeparator().margin(GAP, 0));
        this.barIcons.row().resize();
        this.infoBar.add(this.barIcons);
    }

    private void createNavigator()
    {
        this.navigator = new UIElement();
        this.breadcrumb = new UILinkBreadcrumb((link) -> this.picker.setPath(link));
        this.picker = new UIFileLinkList(this::selectLink)
        {
            @Override
            public boolean subMouseClicked(UIContext context)
            {
                FileLink link = this.area.isInside(context) && context.mouseButton == 0 && !this.actions.isActionAtCursor(context) ? this.getHoverLink(context) : null;
                boolean result = super.subMouseClicked(context);

                if (result && link != null && !link.folder && context.isDoubleClick())
                {
                    UITexturePicker.this.togglePixelEditor();
                }

                return result;
            }

            @Override
            public void setPath(Link folder, boolean fastForward)
            {
                super.setPath(folder, fastForward);
                UITexturePicker.this.onFolderChanged();
            }

            @Override
            public void cycleGridSize(int direction)
            {
                super.cycleGridSize(direction);
                lastGridSize = this.getGridSize();
            }

            @Override
            protected void onSelectionMoved()
            {
                /* Auto-pick the newly highlighted entry so arrow navigation commits the texture
                 * without needing Enter. Folders are only highlighted (Enter steps into them); the
                 * pick is non-navigating so it doesn't collapse a flat search result mid-browse. */
                UIFileLinkList.FileLink link = this.getCurrentFirst();

                if (link != null && !link.folder)
                {
                    UITexturePicker.this.selectLink(link.link, false);
                }
            }
        };
        this.picker.actions.hoverOnly().backgroundGradient();
        this.picker.actions.action((entry) -> entry.folder || this.multiLink != null ? null : Icons.EDIT, UIKeys.TEXTURE_KEYS_EDIT, (entry) -> this.togglePixelEditor(entry.link));
        this.picker.actions.action((entry) -> entry.folder && this.getFolder(entry.link) != null ? Icons.FOLDER : null, UIKeys.TEXTURE_OPEN_FOLDER, (entry) -> this.openFolder(entry.link));
        this.picker.actions.action((entry) -> entry.isParent() || this.tree.hasFavorite(entry.link) ? null : Icons.FAVORITE, UIKeys.TEXTURE_FAVORITES_ADD, (entry) -> this.tree.addFavorite(entry.link));
        this.picker.actions.action((entry) -> !entry.isParent() && this.tree.hasFavorite(entry.link) ? Icons.REMOVE : null, UIKeys.TEXTURE_FAVORITES_REMOVE, (entry) -> this.tree.removeFavorite(entry.link));
        this.picker.setGridSize(lastGridSize);
        this.picker.filter((l) ->
        {
            if (l.source.equals("http") || l.source.equals("https"))
            {
                return true;
            }

            String path = l.path;
            int query = path.indexOf('?');

            if (query >= 0)
            {
                path = path.substring(0, query);
            }

            return path.endsWith("/") || path.endsWith(".png") || GifFrames.isGif(path);
        }).cancelScrolling();

        this.url = new UITextbox(10000, (text) -> this.applyUrl(text, this.picker.path.source));
        this.url.delayedInput();
        this.url.placeholder(UIKeys.TEXTURES_DOWNLOAD_URL);
        this.url.h(BAR);
    }

    private void createSidebar()
    {
        this.sidebar = new UIElement();
        this.tree = new UILinkFolderTree((link) ->
        {
            if (this.searchMode != SEARCH_NONE || this.picker.flat || !UILinkFolderTree.sameFolder(this.picker.path, link))
            {
                this.picker.setPath(link, false);
            }
        });
        this.tree.fileCallback = (link) -> this.showLink(link, true);
        this.multiList = new UIFilteredLinkList((list) ->
        {
            this.selectLayer(list.get(0));
            this.showEditor();
        });
        this.multiList.sorting();
        this.multiList.setVisible(false);
        this.multiList.context((menu) ->
        {
            if (this.multiLink == null)
            {
                return;
            }

            UISimpleBarContextMenu bar = new UISimpleBarContextMenu();
            UICrudContextMenu crud = UICrudContextMenu.attach(bar)
                .add(UIKeys.GENERAL_ADD, this::addLayer)
                .remove(UIKeys.GENERAL_REMOVE, this::removeLayer);

            crud.remove.setEnabled(this.multiList.getList().size() > 1);
            menu.custom(bar);
        });
        this.sidebar.add(this.multiList, this.tree);
    }

    private void layout()
    {
        int columnsTop = PAD + BAR + BREADCRUMB + 1;

        this.close.relative(this).x(1F, -PAD).y(PAD).wh(BAR, BAR).anchorX(1F);
        this.search.relative(this).x(PAD).y(PAD).wTo(this.close.area).h(BAR);
        this.breadcrumb.relative(this).x(PAD + 4).y(PAD + BAR).w(1F, -PAD * 2 - 4).h(BREADCRUMB);

        int rightX = PAD + TREE + GAP;
        int rightW = -(PAD * 2 + TREE + GAP);

        this.sidebar.relative(this).x(PAD).y(columnsTop).w(TREE).h(1F, -columnsTop - PAD);
        this.tree.relative(this.sidebar).x(0).y(0).w(1F).h(1F);
        this.multiList.relative(this.sidebar).x(0).y(1F).w(1F).h(MULTI_LIST).anchorY(1F);

        this.infoBar.h(BAR);
        this.barIcons.relative(this.infoBar).x(0).y(0).h(BAR);
        this.picker.full(this.navigator);
        this.navigator.add(this.picker);

        this.right = UI.column(GAP, 0, this.infoBar, this.navigator.expand());
        this.right.relative(this).x(rightX).y(columnsTop).w(1F, rightW).h(1F, -columnsTop - PAD);

        this.editor.full(this.navigator).x(0, 0);
        this.editorBack.relative(this.navigator).x(PAD).y(PAD).wh(BAR, BAR);
    }

    public UITexturePicker withModelPreview(String model)
    {
        return this.withModelPreview(model, null);
    }

    public UITexturePicker withModelPreview(String model, String material)
    {
        this.initialModelPreview = model;
        this.initialModelMaterial = material;

        return this;
    }

    public UITexturePicker cantBeClosed()
    {
        this.close.removeFromParent();
        this.eventPropagataion(EventPropagation.PASS);
        this.search.wTo(this.area, 1F, -PAD);

        this.canBeClosed = false;

        return this;
    }

    private Link parseLink(MapType map)
    {
        return map == null ? null : LinkUtils.create(map.get("link"));
    }

    private MapType copyLink()
    {
        BaseType base = LinkUtils.toData(this.multiLink != null ? this.multiLink : this.current);

        if (base == null)
        {
            return null;
        }

        MapType map = new MapType();

        map.put("link", base);

        return map;
    }

    private void pasteLink(Link location)
    {
        this.setValue(location, true);
    }

    private boolean isUrlSource(Link link)
    {
        return link != null && (link.source.equals("http") || link.source.equals("https"));
    }

    private void applyUrl(String text, String source)
    {
        text = text.trim();

        if (text.isEmpty())
        {
            return;
        }

        if (source == null || source.isEmpty())
        {
            source = "https";
        }

        if (!text.startsWith("http://") && !text.startsWith("https://"))
        {
            text = source + "://" + text.replaceFirst("^/+", "");
        }

        Link link = Link.create(text);

        this.selectLink(link);

        if (link.equals(this.current))
        {
            this.picker.setPath(new Link(link.source, ""), false);
            this.picker.setCurrent(link, true);
        }
    }

    private void download(String inputUrl)
    {
        Link path = this.picker.path;

        if (!Link.isAssets(path))
        {
            return;
        }

        UITextbox textboxFilename = new UITextbox();
        UITextbox textboxUrl = new UITextbox(1000, (t) ->
        {
            String newFilename = StringUtils.fileName(t).replaceAll("[^\\w\\d_\\-.]+", "");

            textboxFilename.setText(newFilename);
        });
        UIConfirmOverlayPanel panel = new UIConfirmOverlayPanel(UIKeys.TEXTURES_DOWNLOAD_TITLE, UIKeys.TEXTURES_DOWNLOAD_DESCRIPTION, (b) ->
        {
            if (b)
            {
                String url = textboxUrl.getText();
                String filename = textboxFilename.getText();
                Link urlLink = path.combine(filename);

                try (InputStream stream = URLSourcePack.downloadImage(Link.create(url)))
                {
                    File file = BBSMod.getProvider().getFile(urlLink);

                    try (OutputStream outputStream = new FileOutputStream(file))
                    {
                        IOUtils.copy(stream, outputStream);
                    }
                }
                catch (Exception e)
                {}
            }
        });

        if (!inputUrl.isEmpty())
        {
            String newFilename = StringUtils.fileName(inputUrl).replaceAll("[^\\w\\d_\\-.]+", "");

            textboxUrl.setText(inputUrl);
            textboxFilename.setText(newFilename);
            textboxFilename.textbox.selectFilename();
        }

        textboxFilename.placeholder(UIKeys.TEXTURES_DOWNLOAD_FILENAME);
        textboxUrl.placeholder(UIKeys.TEXTURES_DOWNLOAD_URL);

        textboxFilename.relative(panel.confirm).y(-5).w(1F).anchorY(1F);
        textboxUrl.relative(textboxFilename).y(-5).w(1F).anchorY(1F);
        panel.confirm.w(1F, -10);
        panel.content.add(textboxFilename, textboxUrl);

        UIContext context = this.getContext();

        UIOverlay.addOverlay(context, panel);
        context.focus(textboxFilename);
    }

    public void close()
    {
        boolean wasVisible = this.hasParent();

        this.editor.close();
        this.removeFromParent();

        if (this.callback != null && wasVisible)
        {
            if (this.multiLink != null)
            {
                this.multiLink.recalculateId();
            }

            this.callback.accept(this.multiLink != null ? this.multiLink : this.current);
        }
    }

    @Override
    public File getImporterPath()
    {
        File target = BBSMod.getProvider().getFile(this.picker.path);

        if (target == null || !target.isDirectory())
        {
            return null;
        }

        return target;
    }

    @Override
    protected void onAdd(UIElement parent)
    {
        super.onAdd(parent);

        WatchDog watchDog = BBSResources.getWatchDog();

        if (watchDog != null)
        {
            watchDog.getProxy().register(this);
        }
    }

    @Override
    protected void onRemove(UIElement parent)
    {
        if (this.pixelEditor != null)
        {
            this.pixelEditor.removeFromParent();
            this.pixelEditor = null;
        }

        super.onRemove(parent);

        WatchDog watchDog = BBSResources.getWatchDog();

        if (watchDog != null)
        {
            watchDog.getProxy().unregister(this);
        }
    }

    @Override
    public void accept(Path path, WatchDogEvent event)
    {
        Link link = BBSMod.getProvider().getLink(path.toFile());

        if (link == null)
        {
            return;
        }

        this.tree.reloadParent(link);

        if (this.picker.flat)
        {
            return;
        }

        if (event == WatchDogEvent.DELETED && UILinkFolderTree.contains(link, this.picker.path))
        {
            this.picker.setPath(link.parent(), false);

            return;
        }

        if (UILinkFolderTree.sameFolder(this.picker.path, link) || UILinkFolderTree.sameFolder(this.picker.path, link.parent()))
        {
            this.picker.reload();
        }
    }

    public void openFolder()
    {
        this.openFolder(this.picker.path);
    }

    private File getFolder(Link link)
    {
        File target = BBSMod.getProvider().getFile(link);

        return target != null && target.isDirectory() ? target : null;
    }

    private void openFolder(Link link)
    {
        File target = this.getFolder(link);

        if (target != null)
        {
            UIUtils.openFolder(target);
        }
    }

    public void togglePixelEditor()
    {
        this.togglePixelEditor(this.current);
    }

    private void togglePixelEditor(Link link)
    {
        if (link == null || this.multiLink != null)
        {
            return;
        }

        if (this.pixelEditor == null)
        {
            this.pixelEditor = new UITexturePainter((l) ->
            {
                this.selectLink(l);
                this.showLink(l);
            });
            this.pixelEditor.full(this);

            /* Attach and resize the painter before populating it so the inner editor host has a
             * valid area when the first document is created. Otherwise the canvas renders blank
             * until the editor is reopened. */
            this.add(this.pixelEditor);
            this.pixelEditor.resize();
            this.pixelEditor.fillTexture(link);

            if (this.initialModelPreview != null && !this.initialModelPreview.isEmpty())
            {
                this.pixelEditor.openModelPreview(this.initialModelPreview, this.initialModelMaterial);
            }
        }
        else
        {
            this.pixelEditor.removeFromParent();
            this.pixelEditor = null;
        }

        boolean browsing = this.pixelEditor == null;

        this.sidebar.setVisible(browsing);
        this.right.setVisible(browsing);
        this.editorBack.setVisible(browsing && this.editor.isVisible());
        this.updateUrlField();
    }

    public void updateFolderButton()
    {
        this.folder.setEnabled(this.getFolder(this.picker.path) != null);
    }

    private Texture getCurrentTexture()
    {
        if (this.current == null)
        {
            return null;
        }

        Texture texture = BBSModClient.getTextures().getTexture(this.current);

        return texture == BBSModClient.getTextures().getError() ? null : texture;
    }

    private void updateTextureButtons()
    {
        Texture texture = this.getCurrentTexture();

        this.linear.setEnabled(texture != null);
        this.mipmap.setEnabled(texture != null);
        this.linear.active(texture != null && texture.isLinear());
        this.mipmap.active(texture != null && texture.isMipmapEnabled());
    }

    private void setTextureFilter(boolean linear, boolean mipmap)
    {
        Texture texture = this.getCurrentTexture();

        if (texture == null)
        {
            return;
        }

        if (texture.getParent() == null)
        {
            texture.bind();
            texture.setFilterMipmap(linear, mipmap);
        }
        else
        {
            for (Texture frame : texture.getParent().textures)
            {
                frame.bind();
                frame.setFilterMipmap(linear, mipmap);
            }
        }

        this.updateTextureButtons();
    }

    private void onFolderChanged()
    {
        /* Browsing a real folder always leaves any recursive/global search behind */
        this.searchMode = SEARCH_NONE;

        if (this.breadcrumb != null)
        {
            this.breadcrumb.setPath(this.picker.path);
        }

        if (this.tree != null)
        {
            this.tree.selectPath(this.picker.path);
        }

        this.applySearchFilter();
        this.updateFolderButton();
        this.updateUrlField();
    }

    private void updateUrlField()
    {
        boolean browsing = this.pixelEditor == null && (this.editor == null || !this.editor.isVisible());
        boolean show = browsing && this.isUrlSource(this.picker.path);
        boolean wasAdded = this.url.hasParent();

        if (show)
        {
            if (!wasAdded)
            {
                this.right.add(this.url);
            }
        }
        else if (wasAdded)
        {
            this.url.removeFromParent();
        }

        if (this.right.hasParent())
        {
            this.right.resize();
        }

        if (show && !wasAdded)
        {
            UIContext context = this.getContext();

            if (context != null)
            {
                context.focus(this.url);
            }
        }
    }

    private void applySearchFilter()
    {
        if (this.search != null)
        {
            this.picker.filter(this.search.getText());
        }
    }

    public void fill(Link link)
    {
        this.setValue(link, false, true);
    }

    private void updateMultiList()
    {
        boolean multi = this.multiLink != null;

        this.multiList.setVisible(multi);

        if (multi)
        {
            this.tree.hTo(this.multiList.area);
        }
        else
        {
            this.tree.h(1F);
        }
    }

    /* Multi-skin layer management */

    private void addLayer()
    {
        if (this.multiLink == null)
        {
            return;
        }

        this.multiList.add(this.currentFiltered.copy());
        this.multiList.setIndex(this.multiList.getList().size() - 1);
        this.selectLayer(this.multiList.getCurrent().get(0));
        this.hideEditor();
    }

    private void removeLayer()
    {
        int index = this.multiList.getIndex();

        if (index >= 0 && this.multiList.getList().size() > 1)
        {
            this.multiList.getList().remove(index);
            this.multiList.update();
            this.multiList.setIndex(index - 1);

            if (this.multiList.getIndex() >= 0)
            {
                this.selectLayer(this.multiList.getCurrent().get(0));
            }
        }
    }

    private void selectLayer(FilteredLink layer)
    {
        this.currentFiltered = layer;
        this.showLink(layer.path);
        this.editor.setLink(layer);
    }

    private void showEditor()
    {
        if (this.multiLink == null)
        {
            return;
        }

        this.editor.setVisible(true);
        this.editor.resetView();
        this.editorBack.setVisible(true);
        this.updateUrlField();
    }

    private void hideEditor()
    {
        this.editor.setVisible(false);
        this.editorBack.setVisible(false);
        this.updateUrlField();
    }

    protected void showLink(Link link)
    {
        this.showLink(link, false);
    }

    protected void showLink(Link link, boolean scroll)
    {
        this.current = link;
        this.updateTextureButtons();

        if (link == null)
        {
            Link root = this.tree == null ? null : this.tree.firstRootLink();

            this.picker.setPath(root, false);
        }
        else
        {
            this.picker.setPath(link.parent());
            this.picker.setCurrent(link, scroll);
        }
    }

    protected void selectLink(Link link)
    {
        this.selectLink(link, true);
    }

    protected void selectLink(Link link, boolean navigate)
    {
        if (link != null && !BBSModClient.getTextures().has(link))
        {
            return;
        }

        this.current = link;
        this.updateTextureButtons();

        if (this.multiLink != null)
        {
            if (link == null && this.multiLink.children.size() == 1)
            {
                this.currentFiltered.path = null;
                this.toggleMulti();

                return;
            }

            this.currentFiltered.path = link;
        }
        else if (this.callback != null)
        {
            this.callback.accept(link);
        }

        if (navigate && this.searchMode != SEARCH_NONE && link != null)
        {
            this.search.setText("");
            this.showLink(link, true);
        }
        else
        {
            this.picker.setCurrent(link);
        }
    }

    /* Search modes: Ctrl+E toggles recursive on/off, Ctrl+F toggles global on/off. Browsing a
     * folder leaves either. */

    private void toggleRecursive()
    {
        this.setSearchMode(this.searchMode == SEARCH_RECURSIVE ? SEARCH_NONE : SEARCH_RECURSIVE);
    }

    private void toggleGlobal()
    {
        this.setSearchMode(this.searchMode == SEARCH_GLOBAL ? SEARCH_NONE : SEARCH_GLOBAL);
    }

    private void setSearchMode(int mode)
    {
        this.searchMode = mode;

        if (mode == SEARCH_RECURSIVE)
        {
            this.picker.setResults(BBSMod.getProvider().getLinksFromPath(this.picker.path, true));
            this.applySearchFilter();
        }
        else if (mode == SEARCH_GLOBAL)
        {
            this.picker.setResults(collectAllTextures());
            this.applySearchFilter();
        }
        else
        {
            this.picker.setPath(this.picker.path);
        }
    }

    protected void toggleMulti()
    {
        if (this.multiLink != null)
        {
            this.setValue(this.multiLink.children.get(0).path, true);
        }
        else if (this.current != null)
        {
            this.setValue(new MultiLink(this.current.toString()), true);
        }
        else
        {
            UIFileLinkList.FileLink link = this.picker.getCurrentFirst();

            if (link != null && !link.folder)
            {
                this.setValue(link.link, true);
            }
        }
    }

    protected void setValue(Link value, boolean notify)
    {
        this.setValue(value, notify, false);
    }

    protected void setValue(Link value, boolean notify, boolean scroll)
    {
        this.hideEditor();

        boolean multi = value instanceof MultiLink;

        if (multi)
        {
            this.multiLink = (MultiLink) ((MultiLink) value).copy();
            this.selectLayer(this.multiLink.children.get(0));

            this.multiList.setList(this.multiLink.children);
            this.multiList.setIndex(this.multiLink.children.isEmpty() ? -1 : 0);
        }
        else
        {
            this.multiLink = null;

            this.multiList.clear();
            this.showLink(value, scroll);
        }

        if (notify)
        {
            if (multi && this.callback != null)
            {
                this.multiLink.recalculateId();
                this.callback.accept(value);
            }
            else
            {
                this.selectLink(value);
            }
        }

        this.updateMultiList();
        this.resize();
        this.updateFolderButton();
    }

    @Override
    public boolean subKeyPressed(UIContext context)
    {
        if (Window.isCtrlPressed() && context.isPressed(BBSInput.KEY_F))
        {
            this.toggleGlobal();

            return true;
        }
        else if (Window.isCtrlPressed() && context.isPressed(BBSInput.KEY_E))
        {
            this.toggleRecursive();

            return true;
        }
        else if (Window.isCtrlPressed() && (context.isPressed(BBSInput.KEY_EQUAL) || context.isPressed(BBSInput.KEY_KP_ADD)))
        {
            this.picker.cycleGridSize(1);

            return true;
        }
        else if (Window.isCtrlPressed() && (context.isPressed(BBSInput.KEY_MINUS) || context.isPressed(BBSInput.KEY_KP_SUBTRACT)))
        {
            this.picker.cycleGridSize(-1);

            return true;
        }
        else if (context.isPressed(BBSInput.KEY_ENTER))
        {
            if (this.url.isVisible() && this.url.isFocused())
            {
                return super.subKeyPressed(context);
            }

            UIFileLinkList.FileLink link = this.picker.getCurrentFirst();

            if (link != null && link.folder)
            {
                this.picker.setPath(link.link, !link.isParent());
            }
            else if (link != null)
            {
                this.selectLink(link.link);
            }

            return true;
        }
        else if (this.tree.isVisible() && this.tree.area.isInside(context) && this.tree.navigateArrows(context))
        {
            return true;
        }
        else if (this.picker.navigateArrows(context))
        {
            return true;
        }
        else if (context.isPressed(BBSInput.KEY_ESCAPE))
        {
            if (this.pixelEditor != null)
            {
                this.togglePixelEditor();
                return true;
            }
            else if (this.editor.isVisible())
            {
                this.hideEditor();
                return true;
            }
            else if (this.canBeClosed)
            {
                this.close();
                return true;
            }
        }
        else if (context.isPressed(Keys.PASTE.getMainKey()) && Window.isCtrlPressed())
        {
            if (this.url.isVisible() && this.url.isFocused())
            {
                return super.subKeyPressed(context);
            }

            this.download(Window.getClipboard());

            return true;
        }

        return super.subKeyPressed(context);
    }

    @Override
    public boolean subTextInput(UIContext context)
    {
        /* Route typing into the search box (focus it first), replacing the old type-to-jump */
        if (!this.search.isFocused())
        {
            context.focus(this.search);

            return this.search.textbox.textInput(context.getInputCharacter());
        }

        return super.subTextInput(context);
    }

    @Override
    public void render(UIContext context)
    {
        this.updateTextureButtons();

        context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), BBSColors.a75());

        if (this.sidebar.canBeSeen())
        {
            context.batcher.box(this.sidebar.area.x, this.sidebar.area.y, this.sidebar.area.ex(), this.sidebar.area.ey(), BBSColors.a50());
        }

        if (this.navigator.canBeSeen())
        {
            context.batcher.box(this.navigator.area.x, this.navigator.area.y, this.navigator.area.ex(), this.navigator.area.ey(), BBSColors.a50());
        }

        if (this.infoBar.canBeSeen())
        {
            context.batcher.box(this.infoBar.area.x, this.infoBar.area.y, this.infoBar.area.ex(), this.infoBar.area.ey(), BBSColors.a25());
        }

        super.render(context);

        if (this.infoBar.canBeSeen())
        {
            this.renderFileInfo(context);
        }

        if (this.navigator.canBeSeen() && this.picker.getList().isEmpty())
        {
            FontRenderer font = context.batcher.getFont();
            String label = UIKeys.TEXTURE_NO_DATA.get();

            context.batcher.text(label, this.picker.area.mx(font.getWidth(label)), this.picker.area.my() - 8);
        }
    }

    private void renderFileInfo(UIContext context)
    {
        Link link = this.current;

        if (link == null)
        {
            return;
        }

        int x = this.barIcons.area.ex() + 2;
        int clipW = Math.max(0, this.infoBar.area.ex() - x);

        context.batcher.clip(x, this.infoBar.area.y, clipW, this.infoBar.area.h, context);

        FontRenderer font = context.batcher.getFont();
        int my = this.infoBar.area.my();

        context.batcher.icon(Icons.FILE, Colors.setA(Colors.WHITE, 0.75F), x, my - 8);
        x += 18;

        String name = StringUtils.fileName(link.path).replace("/", "");
        int query = name.indexOf('?');

        if (query >= 0)
        {
            name = name.substring(0, query);
        }

        if (name.isEmpty())
        {
            name = link.toString();
        }

        int textY = my - font.getHeight() / 2;

        context.batcher.textShadow(name, x, textY, Colors.WHITE);
        x += font.getWidth(name);

        StringBuilder extra = new StringBuilder();

        if (BBSModClient.getTextures().has(link))
        {
            Texture texture = context.render.getTextures().getTexture(link);

            extra.append(" (").append(texture.width).append("x").append(texture.height).append(")");
        }

        if (this.isAnimated(link))
        {
            extra.append(", ").append(UIKeys.TEXTURE_ANIMATED.get());
        }

        if (extra.length() > 0)
        {
            context.batcher.textShadow(extra.toString(), x, textY, Colors.setA(Colors.WHITE, 0.5F));
        }

        context.batcher.unclip(context);
    }

    private boolean isAnimated(Link link)
    {
        if (GifFrames.isGif(link) || BBSModClient.getTextures().animatedTextures.containsKey(link))
        {
            return true;
        }

        File file = BBSMod.getProvider().getFile(new Link(link.source, link.path + ".mcmeta"));

        return file != null && file.isFile();
    }
}
