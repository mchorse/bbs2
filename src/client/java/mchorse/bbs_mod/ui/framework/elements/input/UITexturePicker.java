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
import mchorse.bbs_mod.ui.dashboard.panels.UIDashboardPanels;
import mchorse.bbs_mod.ui.dashboard.textures.UITexturePainter;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIFileLinkList;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIFilteredLinkList;
import mchorse.bbs_mod.ui.framework.elements.input.list.UILinkBreadcrumb;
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
import mchorse.bbs_mod.ui.utils.presets.UICopyPasteController;
import mchorse.bbs_mod.ui.utils.presets.UIPresetContextMenu;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.FIOUtils;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.presets.PresetManager;
import mchorse.bbs_mod.utils.resources.FilteredLink;
import mchorse.bbs_mod.utils.resources.LinkUtils;
import mchorse.bbs_mod.utils.resources.MultiLink;
import mchorse.bbs_mod.utils.watchdog.IWatchDogListener;
import mchorse.bbs_mod.utils.watchdog.WatchDog;
import mchorse.bbs_mod.utils.watchdog.WatchDogEvent;
import org.apache.commons.io.IOUtils;
import org.lwjgl.glfw.GLFW;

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

/**
 * Texture picker GUI
 *
 * This bad boy allows picking a texture from a file browser, and also creating multi-skins (see
 * {@link MultiLink}). The layout is a top path bar over two columns: a light left column with the
 * texture preview, the linear/mipmap and multi-skin icon controls and the multi-skin layer list;
 * and a right file navigator with a breadcrumb, a search box and the file list.
 */
public class UITexturePicker extends UIElement implements IImportPathProvider, IUIHelpBlocker, IWatchDogListener
{
    /** Outer padding around and inside the columns. */
    private static final int PAD = UIConstants.SCROLL_PADDING;
    /** Gap between stacked controls. */
    private static final int GAP = UIConstants.MARGIN;
    /** Icon/top-bar control height. */
    private static final int BAR = 20;
    /** Texture preview square size. */
    private static final int PREVIEW = 128;
    /** Left column width: the preview plus its padding on both sides. */
    private static final int COLUMN = PREVIEW + PAD * 2;

    private static final int SEARCH_NONE = 0;
    private static final int SEARCH_RECURSIVE = 1;
    private static final int SEARCH_GLOBAL = 2;

    /* Top bar */
    public UITextbox text;
    public UIIcon pixelEdit;
    public UIIcon folder;
    public UIIcon close;

    /* Left preview column */
    public UIElement preview;
    public UIIcon multiToggle;
    public UIIcon add;
    public UIIcon remove;
    public UIFilteredLinkList multiList;

    /* Right file navigator */
    public UIElement navigator;
    public UILinkBreadcrumb breadcrumb;
    public UITextbox search;
    public UIIcon recursive;
    public UIFileLinkList picker;

    /* Overlays over the navigator */
    public UIMultiLinkEditor editor;
    public UIIcon editorBack;
    public UITexturePainter pixelEditor;

    public Consumer<Link> callback;

    /* The picker edits one texture reference, held here as EITHER a single link or a multi-skin:
     *
     * - single texture: the chosen link lives in {@link #current} and {@link #multiLink} is null.
     * - multi-skin: {@link #multiLink} holds the composite; its layers are FilteredLink children,
     *   {@link #currentFiltered} is the layer being edited, and {@link #current} mirrors that
     *   layer's link.
     *
     * Reflecting a link in the browser (showLink) is kept separate from committing the user's
     * choice (selectLink); setValue loads a whole value and flips the single/multi-skin layout. */
    public MultiLink multiLink;
    public FilteredLink currentFiltered;
    public Link current;

    private String initialModelPreview;
    private boolean canBeClosed = true;
    /** Current file-list search mode: {@link #SEARCH_NONE}, {@link #SEARCH_RECURSIVE} or {@link #SEARCH_GLOBAL}. */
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

    /**
     * Collect every pickable texture across all sources (assets + http + https), used both by the
     * legacy find overlay and (via {@link #toggleGlobal()}) by the picker's inline Ctrl+F search.
     */
    public static List<Link> collectAllTextures()
    {
        Set<Link> links = new LinkedHashSet<>();

        for (Link link : BBSMod.getProvider().getLinksFromPath(Link.assets("")))
        {
            String string = link.toString();

            if (string.endsWith(".png") && !string.contains(":textures/banners/")) links.add(link);
        }

        for (Link link : BBSMod.getProvider().getLinksFromPath(new Link("http", "")))
        {
            if (link.toString().contains(".png")) links.add(link);
        }

        for (Link link : BBSMod.getProvider().getLinksFromPath(new Link("https", "")))
        {
            if (link.toString().contains(".png")) links.add(link);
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

        this.createTopBar();
        this.createPreviewColumn();
        this.createNavigator();

        this.editor = new UIMultiLinkEditor(this);
        this.editor.setVisible(false);
        this.editorBack = new UIIcon(Icons.ARROW_LEFT, (b) -> this.hideEditor());
        this.editorBack.setVisible(false);

        this.layout();

        this.add(this.text, this.preview, this.navigator, this.editor, this.editorBack);

        /* Rebindable shortcuts for the Edit texture / Open folder icons. ignoreFocus so they still
         * fire while the search or path textbox is focused (both are Ctrl combos, so they don't
         * clash with typing); the target methods self-guard when not applicable. */
        this.keys().ignoreFocus();
        this.keys().register(Keys.TEXTURE_PICKER_EDIT, this::togglePixelEditor);
        this.keys().register(Keys.TEXTURE_PICKER_OPEN_FOLDER, this::openFolder);

        this.fill(null);
        this.markContainer().eventPropagataion(EventPropagation.BLOCK);
    }

    private void createTopBar()
    {
        this.text = new UITextbox(1000, (str) -> this.selectLink(str.isEmpty() ? null : LinkUtils.create(str)));
        this.text.delayedInput().context((menu) ->
        {
            menu.custom(new UIPresetContextMenu(this.copyPasteController)
                .labels(UIKeys.TEXTURE_EDITOR_CONTEXT_COPY, UIKeys.TEXTURE_EDITOR_CONTEXT_PASTE));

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
        });

        this.pixelEdit = new UIIcon(Icons.EDIT, (b) -> this.togglePixelEditor());
        this.folder = new UIIcon(Icons.FOLDER, (b) -> this.openFolder());
        this.folder.tooltip(UIKeys.TEXTURE_OPEN_FOLDER, Direction.BOTTOM);
        this.close = new UIIcon(Icons.CLOSE, (b) -> this.close());
    }

    private void createPreviewColumn()
    {
        this.preview = new UIElement();

        this.multiToggle = new UIIcon(Icons.MATERIAL, (b) -> this.toggleMulti());
        this.multiToggle.tooltip(UIKeys.TEXTURE_MULTISKIN, Direction.BOTTOM);

        this.add = new UIIcon(Icons.ADD, (b) -> this.addLayer());
        this.add.tooltip(UIKeys.GENERAL_ADD, Direction.BOTTOM);
        this.remove = new UIIcon(Icons.REMOVE, (b) -> this.removeLayer());
        this.remove.tooltip(UIKeys.GENERAL_REMOVE, Direction.BOTTOM);

        this.multiList = new UIFilteredLinkList((list) ->
        {
            this.selectLayer(list.get(0));
            this.showEditor();
        });
        this.multiList.sorting();
    }

    private void createNavigator()
    {
        this.navigator = new UIElement();

        this.breadcrumb = new UILinkBreadcrumb((link) -> this.picker.setPath(link));

        this.search = new UITextbox(1000, (str) -> this.picker.filter(str));
        this.search.placeholder(UIKeys.GENERAL_SEARCH);

        this.recursive = new UIIcon(Icons.SEARCH, (b) -> this.toggleRecursive());
        this.recursive.tooltip(UIKeys.TEXTURE_FIND_TITLE, Direction.BOTTOM);

        this.picker = new UIFileLinkList(this::selectLink)
        {
            @Override
            public void setPath(Link folder, boolean fastForward)
            {
                super.setPath(folder, fastForward);
                UITexturePicker.this.onFolderChanged();
            }
        };
        this.picker.filter((l) -> l.path.endsWith("/") || l.path.endsWith(".png")).cancelScrollEdge();
    }

    private void layout()
    {
        int columnsTop = PAD + BAR + GAP;

        /* Top bar: path box spanning the width, with the close icon on the right */
        UIElement topIcons = UI.row(0, this.close);

        topIcons.row().preferred(0);
        topIcons.relative(this).x(1F, -PAD).y(PAD).w(BAR).h(BAR).anchorX(1F);
        this.text.relative(this).x(PAD).y(PAD).wTo(topIcons.area).h(BAR);
        this.add(topIcons);

        /* Left preview column */
        this.preview.relative(this).x(PAD).y(columnsTop).w(COLUMN).h(1F, -columnsTop - PAD);

        /* Icon bar sits flush under the preview box (no gap): edit / open-folder / multi-skin on
         * the left, the layer add/remove on the right */
        int barTop = PAD + PREVIEW;
        int listTop = barTop + BAR;

        UIElement leftIcons = UI.row(0, this.pixelEdit, this.folder, this.multiToggle);
        UIElement rightIcons = UI.row(0, this.add, this.remove);

        leftIcons.row().preferred(0);
        rightIcons.row().preferred(0);
        leftIcons.relative(this.preview).x(PAD).y(barTop).w(60).h(BAR);
        rightIcons.relative(this.preview).x(1F, -PAD).y(barTop).w(40).h(BAR).anchorX(1F);
        this.multiList.relative(this.preview).x(PAD).y(listTop).w(1F, -PAD * 2).h(1F, -listTop - PAD);

        this.preview.add(leftIcons, rightIcons, this.multiList);

        /* Right file navigator */
        int navX = PAD + COLUMN + GAP;

        this.navigator.relative(this).x(navX).y(columnsTop).w(1F, -navX - PAD).h(1F, -columnsTop - PAD);

        /* Breadcrumb starts PAD down so it lines up with the top of the preview box opposite it */
        int bcTop = PAD;
        int searchTop = bcTop + 16 + GAP;
        int pickerTop = searchTop + BAR + GAP;

        /* +2 so the breadcrumb text lines up with the file list's icons below it */
        this.breadcrumb.relative(this.navigator).x(4).y(bcTop).w(1F, -4).h(16);
        this.recursive.relative(this.navigator).x(1F).y(searchTop).wh(BAR, BAR).anchorX(1F);
        this.search.relative(this.navigator).x(0).y(searchTop).wTo(this.recursive.area).h(BAR);
        this.picker.relative(this.navigator).x(0).y(pickerTop).w(1F).h(1F, -pickerTop);

        /* recursive must be added before search: search.wTo(recursive.area) needs it resolved first */
        this.navigator.add(this.breadcrumb, this.recursive, this.search, this.picker);

        /* The multi-skin layer editor opens over the navigator, with a back icon top-left */
        this.editor.relative(this.navigator).x(0).y(0).w(1F).h(1F);
        this.editorBack.relative(this.navigator).x(PAD).y(PAD).wh(BAR, BAR);
    }

    public UITexturePicker withModelPreview(String model)
    {
        this.initialModelPreview = model;
        return this;
    }

    public UITexturePicker cantBeClosed()
    {
        this.close.removeFromParent();
        this.eventPropagataion(EventPropagation.PASS);
        this.text.wTo(this.area, 1F, -PAD);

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
        super.onRemove(parent);

        WatchDog watchDog = BBSResources.getWatchDog();

        if (watchDog != null)
        {
            watchDog.getProxy().unregister(this);
        }
    }

    /**
     * Watch dog listener: reload the file list when a file or folder changes directly inside the
     * folder currently shown by the picker. Flat search results (Ctrl+E/Ctrl+F) are explicit
     * snapshots and are left untouched.
     */
    @Override
    public void accept(Path path, WatchDogEvent event)
    {
        if (this.picker.flat)
        {
            return;
        }

        File folder = BBSMod.getProvider().getFile(this.picker.path);

        if (folder == null)
        {
            return;
        }

        File changed = path.toFile();

        if (folder.equals(changed) || folder.equals(changed.getParentFile()))
        {
            this.picker.reload();
        }
    }

    public void openFolder()
    {
        File target = BBSMod.getProvider().getFile(this.picker.path);

        if (target != null && target.isDirectory())
        {
            UIUtils.openFolder(target);
        }
    }

    public void togglePixelEditor()
    {
        if (this.current == null || this.multiLink != null)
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
            this.pixelEditor.fillTexture(this.current);

            if (this.initialModelPreview != null && !this.initialModelPreview.isEmpty())
            {
                this.pixelEditor.openModelPreview(this.initialModelPreview);
            }
        }
        else
        {
            this.pixelEditor.removeFromParent();
            this.pixelEditor = null;
        }

        boolean browsing = this.pixelEditor == null;

        this.preview.setVisible(browsing);
        this.navigator.setVisible(browsing && !this.editor.isVisible());
        this.editorBack.setVisible(browsing && this.editor.isVisible());
    }

    public void updateFolderButton()
    {
        File target = BBSMod.getProvider().getFile(this.picker.path);

        this.folder.setEnabled(target != null && target.isDirectory());
    }

    /**
     * Keep the breadcrumb and the folder button in sync whenever the browsed folder changes.
     */
    private void onFolderChanged()
    {
        /* Browsing a real folder always leaves any recursive/global search behind */
        this.searchMode = SEARCH_NONE;

        if (this.breadcrumb != null)
        {
            this.breadcrumb.setPath(this.picker.path);
        }

        this.applySearchFilter();
        this.updateFolderButton();
    }

    /**
     * Re-apply the search box text to the file list. Rebuilding the list (navigation, reload, or a
     * new search mode) resets its filter, so this keeps the box and the visible list in sync.
     */
    private void applySearchFilter()
    {
        if (this.search != null)
        {
            this.picker.filter(this.search.getText());
        }
    }

    /**
     * Load an initial value (single texture or multi-skin) into the picker WITHOUT firing the
     * callback. The public entry point used when the picker is opened.
     */
    public void fill(Link link)
    {
        this.setValue(link, false, true);
    }

    /* Multi-skin layer management */

    /**
     * Add a new multi-skin layer (a copy of the active one) and drop back to browsing so the user
     * can pick a texture for it.
     */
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

    /**
     * Remove the selected multi-skin layer (the multi-skin must keep at least one layer).
     */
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

    /**
     * Make `layer` the multi-skin layer currently being edited: remember it, show its texture in
     * the browser, and load its filters into the layer editor.
     */
    private void selectLayer(FilteredLink layer)
    {
        this.currentFiltered = layer;
        this.showLink(layer.path);
        this.editor.setLink(layer);
    }

    /**
     * Show the layer filter editor over the file navigator (and its back icon). Selecting a layer
     * in the multi-skin list opens it; the back icon or Escape returns to browsing.
     */
    private void showEditor()
    {
        if (this.multiLink == null)
        {
            return;
        }

        this.editor.setVisible(true);
        this.editor.resetView();
        this.editorBack.setVisible(true);
        this.navigator.setVisible(false);
    }

    private void hideEditor()
    {
        this.editor.setVisible(false);
        this.editorBack.setVisible(false);
        this.navigator.setVisible(this.pixelEditor == null);
    }

    protected void showLink(Link link)
    {
        this.showLink(link, false);
    }

    /**
     * Reflect a link in the browser widgets: fill the path box, open the link's folder in the file
     * list and highlight it, and refresh the linear/mipmap options. Purely visual — it does NOT
     * commit the choice (no callback, no write into a multi-skin layer). Use this to mirror the
     * current value; use {@link #selectLink(Link)} when the user actually picks one.
     */
    protected void showLink(Link link, boolean scroll)
    {
        this.current = link;

        this.text.setText(link == null ? "" : link.toString());
        this.text.textbox.moveCursorToStart();

        this.picker.setPath(link == null ? null : link.parent());
        this.picker.setCurrent(link, scroll);
    }

    protected void selectLink(Link link)
    {
        this.selectLink(link, true);
    }

    /**
     * Commit a link as the user's choice: ignore it if it isn't a loadable texture, then either
     * write it into the active multi-skin layer (when editing a multi-skin) or hand it to the
     * callback (single texture), and mirror it in the browser. The counterpart to
     * {@link #showLink(Link, boolean)}, which shows a link without committing it.
     *
     * <p>{@code navigate} lets a deliberate pick (Enter/click) leave a flat search result by
     * jumping to the texture's real folder; arrow-key auto-pick passes {@code false} so browsing
     * a flat search list isn't collapsed by every step.</p>
     */
    protected void selectLink(Link link, boolean navigate)
    {
        if (link != null && !BBSModClient.getTextures().has(link))
        {
            return;
        }

        this.current = link;

        if (this.multiLink != null)
        {
            /* Clearing the last remaining layer collapses the multi-skin back to a single texture */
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
            /* Picking a search result navigates to the texture's folder (leaving the search),
             * so the breadcrumb and the regular listing reflect where it lives */
            this.search.setText("");
            this.showLink(link, true);
        }
        else
        {
            this.picker.setCurrent(link);
            this.text.setText(link == null ? "" : link.toString());
        }
    }

    /* Search modes: the search icon is highlighted while the list shows a flat result (recursive or
     * global). Ctrl+E toggles recursive on/off, Ctrl+F toggles global on/off; browsing a folder
     * leaves either. */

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

            if (link != null)
            {
                this.setValue(link.link, true);
            }
        }
    }

    protected void setValue(Link value, boolean notify)
    {
        this.setValue(value, notify, false);
    }

    /**
     * Load a whole value into the picker and switch between single-texture and multi-skin modes: a
     * MultiLink fills the layer list and enables the add/remove/multi controls, anything else clears
     * and disables them. When `notify` is set the change is committed — a finished multi-skin goes
     * straight to the callback, while a single texture is routed through {@link #selectLink(Link)}.
     *
     * @param scroll whether to scroll the file list to the shown texture
     */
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

        this.add.setEnabled(multi);
        this.remove.setEnabled(multi);

        this.resize();
        this.updateFolderButton();
    }

    @Override
    public boolean subKeyPressed(UIContext context)
    {
        if (Window.isCtrlPressed() && context.isPressed(GLFW.GLFW_KEY_F))
        {
            this.toggleGlobal();

            return true;
        }
        else if (Window.isCtrlPressed() && context.isPressed(GLFW.GLFW_KEY_E))
        {
            this.toggleRecursive();

            return true;
        }
        else if (Window.isCtrlPressed() && (context.isPressed(GLFW.GLFW_KEY_EQUAL) || context.isPressed(GLFW.GLFW_KEY_KP_ADD)))
        {
            this.picker.cycleGridSize(1);

            return true;
        }
        else if (Window.isCtrlPressed() && (context.isPressed(GLFW.GLFW_KEY_MINUS) || context.isPressed(GLFW.GLFW_KEY_KP_SUBTRACT)))
        {
            this.picker.cycleGridSize(-1);

            return true;
        }
        else if (context.isPressed(GLFW.GLFW_KEY_ENTER))
        {
            UIFileLinkList.FileLink link = this.picker.getCurrentFirst();

            if (link != null && link.folder)
            {
                this.picker.setPath(link.link);
            }
            else if (link != null)
            {
                this.selectLink(link.link);
            }

            return true;
        }
        else if (context.isHeld(GLFW.GLFW_KEY_UP))
        {
            return this.moveCurrent(0, -1, Window.isShiftPressed());
        }
        else if (context.isHeld(GLFW.GLFW_KEY_DOWN))
        {
            return this.moveCurrent(0, 1, Window.isShiftPressed());
        }
        else if (this.picker.isGrid() && context.isHeld(GLFW.GLFW_KEY_LEFT))
        {
            return this.moveCurrent(-1, 0, false);
        }
        else if (this.picker.isGrid() && context.isHeld(GLFW.GLFW_KEY_RIGHT))
        {
            return this.moveCurrent(1, 0, false);
        }
        else if (context.isPressed(GLFW.GLFW_KEY_ESCAPE))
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
            this.download(Window.getClipboard());

            return true;
        }

        return super.subKeyPressed(context);
    }

    /**
     * Move the file-list selection by ({@code dx}, {@code dy}). In grid mode both axes navigate the
     * grid (with cardinal cycling); in list mode only vertical movement applies ({@code top} jumps to
     * the ends). Horizontal movement in list mode is a no-op.
     */
    protected boolean moveCurrent(int dx, int dy, boolean top)
    {
        boolean moved;

        if (this.picker.isGrid())
        {
            moved = this.picker.moveGrid(dx, dy);
        }
        else if (dy != 0)
        {
            moved = this.picker.moveIndex(dy, top);
        }
        else
        {
            return false;
        }

        /* Auto-pick the newly highlighted entry so arrow navigation commits the texture without
         * needing Enter. Folders are only highlighted (Enter steps into them); the pick is
         * non-navigating so it doesn't collapse a flat search result mid-browse. */
        UIFileLinkList.FileLink link = this.picker.getCurrentFirst();

        if (link != null && !link.folder)
        {
            this.selectLink(link.link, false);
        }

        return moved;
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
        context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), BBSColors.a75());

        /* Both columns are raised panels on the base backdrop, for contrast/structure */
        if (this.navigator.isVisible())
        {
            context.batcher.box(this.navigator.area.x, this.navigator.area.y, this.navigator.area.ex(), this.navigator.area.ey(), BBSColors.a50());
        }

        if (this.preview.isVisible())
        {
            context.batcher.box(this.preview.area.x, this.preview.area.y, this.preview.area.ex(), this.preview.area.ey(), BBSColors.a50());
            this.renderPreview(context);

            /* Backdrop for the icon bar, matching UIPropTransform's spaces bar */
            int barX = this.preview.area.x + (this.preview.area.w - PREVIEW) / 2;
            int barY = this.preview.area.y + PAD + PREVIEW;

            context.batcher.box(barX, barY, barX + PREVIEW, barY + BAR, Colors.A50);

            /* Highlight the multi-skin toggle while a multi-skin is being edited */
            if (this.multiLink != null)
            {
                UIDashboardPanels.renderHighlight(context.batcher, this.multiToggle.area, Direction.BOTTOM);
            }
        }

        /* Highlight the search icon while a recursive/global search is active */
        if (this.navigator.isVisible() && this.searchMode != SEARCH_NONE)
        {
            UIDashboardPanels.renderHighlight(context.batcher, this.recursive.area, Direction.BOTTOM);
        }

        super.render(context);

        if (this.navigator.isVisible() && this.picker.getList().isEmpty())
        {
            FontRenderer font = context.batcher.getFont();
            String label = UIKeys.TEXTURE_NO_DATA.get();

            context.batcher.text(label, this.picker.area.mx(font.getWidth(label)), this.picker.area.my() - 8);
        }
    }

    /**
     * Draw the 128x128 preview: a 2px darker border around a darkest inner square, with the current
     * texture (the composite when editing a multi-skin) scaled to fit and centered.
     */
    private void renderPreview(UIContext context)
    {
        int boxX = this.preview.area.x + (this.preview.area.w - PREVIEW) / 2;
        int boxY = this.preview.area.y + PAD;
        int inner = PREVIEW - 4;
        int innerX = boxX + 2;
        int innerY = boxY + 2;

        /* Dimmed checker (white at 0.7) so bright textures don't blend into the backdrop */
        context.batcher.box(boxX, boxY, boxX + PREVIEW, boxY + PREVIEW, BBSColors.a25());
        context.batcher.iconArea(Icons.CHECKBOARD, Colors.setA(Colors.WHITE, 0.7F), innerX, innerY, inner, inner);

        Link link = this.multiLink != null ? this.multiLink : this.current;

        if (link == null)
        {
            return;
        }

        Texture texture = context.render.getTextures().getTexture(link);
        int fw = texture.width;
        int fh = texture.height;

        if (fw > inner || fh > inner)
        {
            if (fw >= fh)
            {
                fh = Math.round(fh / (float) fw * inner);
                fw = inner;
            }
            else
            {
                fw = Math.round(fw / (float) fh * inner);
                fh = inner;
            }
        }

        int tx = boxX + (PREVIEW - fw) / 2;
        int ty = boxY + (PREVIEW - fh) / 2;
        int innerEX = innerX + inner;
        int innerEY = innerY + inner;

        /* Dim only the checker outside the texture's bounds, so its footprint reads clearly */
        if (ty > innerY) context.batcher.box(innerX, innerY, innerEX, ty, Colors.A50);
        if (ty + fh < innerEY) context.batcher.box(innerX, ty + fh, innerEX, innerEY, Colors.A50);
        if (tx > innerX) context.batcher.box(innerX, ty, tx, ty + fh, Colors.A50);
        if (tx + fw < innerEX) context.batcher.box(tx + fw, ty, innerEX, ty + fh, Colors.A50);

        context.batcher.fullTexturedBox(texture, tx, ty, fw, fh);
    }
}
