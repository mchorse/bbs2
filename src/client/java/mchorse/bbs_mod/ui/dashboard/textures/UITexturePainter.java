package mchorse.bbs_mod.ui.dashboard.textures;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.textures.data.Document;
import mchorse.bbs_mod.ui.dashboard.textures.layers.UILayersPanel;
import mchorse.bbs_mod.ui.dashboard.textures.tools.ITextureTool;
import mchorse.bbs_mod.ui.dashboard.textures.tools.TextureToolOptions;
import mchorse.bbs_mod.ui.dashboard.textures.tools.TextureTools;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.IUIElement;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.UISeparator;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.context.UISearchListContextMenu;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.input.UITexturePicker;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.ScrollDirection;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.resources.Pixels;
import org.joml.Vector2i;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class UITexturePainter extends UIElement
{
    private static final int ICON_BAR_HEIGHT = 20;
    private static final int OPTIONS_BAR_HEIGHT = 24;
    private static final int OPTIONS_CONTROL_HEIGHT = 20;
    private static final int DEFAULT_LAYERS_WIDTH = 160;

    private List<UITextureEditor> editors = new ArrayList<>();
    private int currentIndex = -1;
    public final TextureTools tools;
    public UITrackpad brightness;

    public UIColor primary;
    public UIColor secondary;
    private UIElement colorPickersRow;

    public UIIcon saveIcon;
    public UIIcon resizeIcon;
    public UIIcon extractIcon;
    public UIIcon analyzeIcon;

    private UIElement iconBar;
    private UIScrollView toolBar;
    private UIElement editorHost;
    private UIScrollView options;

    private UIElement layersHost;
    private UILayersPanel layersPanel;

    private UIIcon modelPreviewIcon;
    private UIIcon modelPickerIcon;
    
    private UIModelPreviewPanel modelPreviewPanel;
    private UITextureColorAnalyzer colorAnalyzer;
    private UIElement currentSideView;

    private TextureToolOptions toolOptions;
    private UISeparator toolOptionsSeparator;
    private UIElement brightnessOption;
    private UIIcon alphaLockToggle;

    private UITextureTabs tabs;
    private UIElement content;
    private final Consumer<Link> saveCallback;

    public UITexturePainter(Consumer<Link> saveCallback)
    {
        this.saveCallback = saveCallback;
        this.tools = new TextureTools(this);

        this.tabs = new UITextureTabs(this);
        this.tabs.relative(this).w(1F).h(UITextureTabs.TABS_HEIGHT_PX);

        this.content = new UIElement();
        this.content.relative(this.tabs).y(1F).w(1F).hTo(this.area, 1F);

        this.buildIconBar();
        this.buildOptions();
        this.buildLayers();
        this.buildEditorHost();
        this.modelPreviewPanel = new UIModelPreviewPanel(this);
        this.modelPreviewPanel.relative(this.editorHost).x(0.5F).wTo(this.editorHost.area, 1F).h(1F);
        this.modelPreviewPanel.partsPanel.expand();
        this.modelPreviewPanel.partsPanel.setVisible(false);
        this.layersHost.add(this.modelPreviewPanel.partsPanel);
        this.colorAnalyzer = new UITextureColorAnalyzer(this);
        this.colorAnalyzer.relative(this.editorHost).x(0.5F).wTo(this.editorHost.area, 1F).h(1F);

        this.content.add(new UIRenderable(this::renderPanelBackground), this.iconBar, this.options, this.layersHost, this.editorHost);
        this.add(this.tabs, this.content);

        this.syncTabs();
        this.showCurrentEditor();
        this.refreshToolUi();
        this.registerShortcuts();
    }

    private void buildIconBar()
    {
        this.iconBar = new UIElement();
        this.iconBar.relative(this.content).w(1F).h(ICON_BAR_HEIGHT);

        this.toolBar = new UIScrollView(ScrollDirection.HORIZONTAL);
        this.toolBar.scroll.cancelScrolling().noScrollbar();
        this.toolBar.scroll.scrollSpeed = 5;
        this.toolBar.relative(this.iconBar).w(1F).h(ICON_BAR_HEIGHT).column(0).scroll().height(ICON_BAR_HEIGHT);

        this.saveIcon = new UIIcon(() ->
        {
            UITextureEditor ed = this.getCurrentEditor();

            return ed != null && ed.isDirty() ? Icons.SAVE : Icons.SAVED;
        }, (b) -> this.withEditor((ed) ->
        {
            if (Window.isShiftPressed())
            {
                ed.saveCurrentTexture();
            }
            else
            {
                ed.openSaveOverlay();
            }
        }));
        this.saveIcon.tooltip(UIKeys.GENERAL_SAVE, Direction.BOTTOM);

        this.resizeIcon = new UIIcon(Icons.FULLSCREEN, (b) -> this.withEditor(UITextureEditor::openResizeOverlay));
        this.resizeIcon.tooltip(UIKeys.TEXTURES_RESIZE, Direction.BOTTOM);
        this.extractIcon = new UIIcon(Icons.UPLOAD, (b) -> this.withEditor(UITextureEditor::openExtractOverlay));
        this.extractIcon.tooltip(UIKeys.TEXTURES_EXTRACT_FRAMES_TITLE, Direction.BOTTOM);
        this.analyzeIcon = new UIIcon(Icons.GALLERY, (b) -> this.toggleColorAnalyzer());
        this.analyzeIcon.tooltip(UIKeys.TEXTURES_ANALYZER_TITLE, Direction.BOTTOM);
        this.analyzeIcon.highlight(() -> this.isAnalyzerView() ? Direction.BOTTOM : null);

        this.modelPreviewIcon = new UIIcon(Icons.POSE, (b) -> this.toggleModelPreview());

        this.modelPreviewIcon.tooltip(UIKeys.TEXTURES_PREVIEW_MODEL, Direction.BOTTOM);
        this.modelPreviewIcon.highlight(() -> this.isModelView() ? Direction.BOTTOM : null);
        this.modelPickerIcon = new UIIcon(Icons.MORE, (b) -> this.openModelPreview());
        this.modelPickerIcon.tooltip(UIKeys.FORMS_EDITOR_MODEL_PICK_MODEL, Direction.BOTTOM);
        this.modelPickerIcon.setVisible(false);

        this.toolBar.add(this.saveIcon, this.resizeIcon, this.extractIcon, this.analyzeIcon, new UISeparator().margin(UIConstants.MARGIN, 0));

        for (ITextureTool tool : this.tools.getTools())
        {
            this.toolBar.add(this.createToolIcon(tool));
        }

        this.toolBar.add(new UISeparator().margin(UIConstants.MARGIN, 0), this.modelPreviewIcon, this.modelPickerIcon);
        this.iconBar.add(this.toolBar);
    }

    private UIIcon createToolIcon(ITextureTool tool)
    {
        UIIcon button = new UIIcon(tool.getIcon(), (b) -> this.tools.select(tool));

        button.highlight(() -> this.tools.getActive() == tool ? Direction.BOTTOM : null);
        button.tooltip(tool.getLabel(), Direction.BOTTOM);

        return button;
    }

    private void buildOptions()
    {
        this.options = new UIScrollView(ScrollDirection.HORIZONTAL);
        this.options.scroll.cancelScrolling().noScrollbar();
        this.options.relative(this.iconBar).y(1F).w(1F).h(OPTIONS_BAR_HEIGHT).column(0).scroll().padding(2).height(OPTIONS_CONTROL_HEIGHT);

        this.primary = new UIColor((c) -> {}).noLabel();
        this.primary.direction(Direction.BOTTOM).wh(OPTIONS_CONTROL_HEIGHT, OPTIONS_CONTROL_HEIGHT).maxH(OPTIONS_CONTROL_HEIGHT);
        this.primary.setColor(Colors.A100);
        this.primary.tooltip(UIKeys.TEXTURES_COLOR_PRIMARY);
        this.secondary = new UIColor((c) -> {}).noLabel();
        this.secondary.direction(Direction.BOTTOM).wh(OPTIONS_CONTROL_HEIGHT, OPTIONS_CONTROL_HEIGHT).maxH(OPTIONS_CONTROL_HEIGHT);
        this.secondary.setColor(Colors.WHITE);
        this.secondary.tooltip(UIKeys.TEXTURES_COLOR_SECONDARY);
        this.colorPickersRow = UI.row(0, this.primary, this.secondary);
        this.colorPickersRow.row().resize().height(OPTIONS_CONTROL_HEIGHT);

        this.alphaLockToggle = new UIIcon(Icons.LOCKED, (b) -> b.active(!b.isActive()));
        this.alphaLockToggle.wh(OPTIONS_CONTROL_HEIGHT, OPTIONS_CONTROL_HEIGHT).maxH(OPTIONS_CONTROL_HEIGHT);
        this.alphaLockToggle.tooltip(UIKeys.TEXTURES_ALPHA_LOCK, Direction.BOTTOM);
        this.alphaLockToggle.highlight(() -> this.alphaLockToggle.isActive() ? Direction.BOTTOM : null);
        this.alphaLockToggle.keys().register(Keys.PIXEL_ALPHA_LOCK, this.alphaLockToggle::clickItself).strict().category(UIKeys.TEXTURES_KEYS_CATEGORY);

        this.brightness = new UITrackpad();
        this.brightness.limit(0, 1).setValue(0.7);
        this.brightnessOption = TextureToolOptions.createTrackpad(Icons.SUN, UIKeys.TEXTURES_VIEWER_BRIGHTNESS, this.brightness);

        this.toolOptions = new TextureToolOptions();
        this.toolOptionsSeparator = new UISeparator();
        this.toolOptionsSeparator.margin(UIConstants.MARGIN, 0);

        this.options.add(this.colorPickersRow, this.alphaLockToggle, new UISeparator().margin(UIConstants.MARGIN, 0), this.toolOptions.trackpads, this.toolOptionsSeparator, this.toolOptions.toggles);
    }

    private void buildLayers()
    {
        this.layersHost = new UIElement();
        this.layersHost.relative(this.options).y(1F).w(DEFAULT_LAYERS_WIDTH).hTo(this.content.area, 1F);
        this.layersHost.column(UIConstants.MARGIN).vertical().stretch().padding(UIConstants.MARGIN);

        this.layersPanel = new UILayersPanel(this);
        this.layersPanel.expand();
        this.layersHost.add(this.layersPanel);
    }

    private void buildEditorHost()
    {
        this.editorHost = new UIElement();
        this.editorHost.relative(this.layersHost).x(1F).h(1F).wTo(this.content.area, 1F, -UIConstants.MARGIN);
    }

    private void registerShortcuts()
    {
        IKey category = UIKeys.TEXTURES_KEYS_CATEGORY;

        this.keys().register(Keys.SAVE, this.saveIcon::clickItself).inside().category(category);
        this.keys().register(Keys.PIXEL_SWAP, this::swapColors).inside().category(category);

        for (ITextureTool tool : this.tools.getTools())
        {
            if (tool.getKey() != null)
            {
                this.keys().register(tool.getKey(), () -> this.tools.select(tool)).inside().strict().category(category);
            }
        }

        this.keys().register(Keys.PIXEL_BRUSH_DEC, () -> this.tools.brush.adjustSize(-1)).inside().category(category);
        this.keys().register(Keys.PIXEL_BRUSH_INC, () -> this.tools.brush.adjustSize(1)).inside().category(category);
        this.keys().register(Keys.PIXEL_MODEL_SHOW_ALL, this.modelPreviewPanel.parts::showAll).inside().strict().active(this::isModelView).category(category);
        this.keys().register(Keys.CYCLE_PANELS, this::cycleTabs).inside().category(category);
    }

    private void renderPanelBackground(UIContext context)
    {
        this.content.area.render(context.batcher, BBSColors.a50());
        this.iconBar.area.render(context.batcher, BBSColors.a75());
        this.options.area.render(context.batcher, BBSColors.a25());
        this.layersPanel.area.render(context.batcher, BBSColors.a25());
    }

    public void openModelPreview()
    {
        this.finishModelStroke();

        UISearchListContextMenu<String> menu = UISearchListContextMenu.strings(UIKeys.FORMS_EDITOR_MODEL_MODELS, false, BBSModClient.getModels().getAvailableKeys(), this::openModelPreview);

        menu.set(this.modelPreviewPanel.getModelId());
        this.getContext().replaceContextMenu(menu);
    }

    public void openModelPreview(String model)
    {
        this.openModelPreview(model, null);
    }

    public void openModelPreview(String model, String material)
    {
        this.finishModelStroke();
        this.modelPreviewPanel.setModel(model, material);
        this.setSideView(this.modelPreviewPanel);
    }

    private void toggleModelPreview()
    {
        if (this.isModelView())
        {
            this.closeModelPreview();
        }
        else if (this.modelPreviewPanel.hasModel())
        {
            this.setSideView(this.modelPreviewPanel);
        }
        else
        {
            this.openModelPreview();
        }
    }

    public void closeModelPreview()
    {
        if (this.isModelView())
        {
            this.setSideView(null);
        }
    }

    public boolean isModelView()
    {
        return this.currentSideView == this.modelPreviewPanel;
    }

    public boolean hasCubicModel()
    {
        ModelInstance model = this.modelPreviewPanel.getModel();

        return model != null && model.model instanceof Model;
    }

    private boolean isAnalyzerView()
    {
        return this.currentSideView == this.colorAnalyzer;
    }

    private void setSideView(UIElement sideView)
    {
        this.finishModelStroke();
        this.withEditor(UITextureEditor::finishStroke);

        boolean changed = this.currentSideView != sideView;

        if (this.isAnalyzerView() && changed)
        {
            this.colorAnalyzer.setEditor(null);
        }

        this.currentSideView = sideView;

        boolean modelView = this.isModelView();

        this.modelPickerIcon.setVisible(modelView);
        this.modelPreviewPanel.partsPanel.setVisible(modelView);

        this.showCurrentEditor();
        this.refreshToolUi();

        if (changed)
        {
            this.modelPreviewPanel.renderer.reset();
            this.withEditor(UITextureEditor::resetView);
        }
    }

    public void toggleColorAnalyzer()
    {
        if (this.getCurrentEditor() == null)
        {
            return;
        }

        this.setSideView(this.isAnalyzerView() ? null : this.colorAnalyzer);
    }

    public void finishModelStroke()
    {
        if (this.modelPreviewPanel != null)
        {
            this.modelPreviewPanel.renderer.finishStroke();
            this.modelPreviewPanel.renderer.invalidate();
        }
    }

    @Override
    protected IUIElement childrenMouseClicked(UIContext context)
    {
        if (this.editorHost.area.isInside(context))
        {
            context.unfocus();
        }

        return super.childrenMouseClicked(context);
    }

    @Override
    protected void onRemove(UIElement parent)
    {
        this.finishModelStroke();
        this.modelPreviewPanel.cleanUp();
        this.colorAnalyzer.cleanUp();

        for (UITextureEditor editor : this.editors)
        {
            editor.deleteTexture();
        }

        super.onRemove(parent);
    }

    private void withEditor(Consumer<UITextureEditor> action)
    {
        UITextureEditor editor = this.getCurrentEditor();

        if (editor != null)
        {
            action.accept(editor);
        }
    }

    public boolean isMirrorEnabled()
    {
        return this.tools.brush.isMirror();
    }

    public void refreshToolUi()
    {
        this.toolOptions.clear();
        this.toolOptions.trackpad(this.brightnessOption);
        this.tools.getSelected().addOptions(this.toolOptions);
        this.toolOptionsSeparator.setVisible(this.toolOptions.hasToggles());

        this.toolBar.resize();
        this.options.resize();
    }

    private void cycleTabs()
    {
        if (editors.size() <= 1)
        {
            return;
        }

        this.switchTab(MathUtils.cycler(currentIndex + (Window.isShiftPressed() ? -1 : 1), editors));

        UIUtils.playClick();
    }

    public int getTabCount()
    {
        return editors.size();
    }

    public int getCurrentTabIndex()
    {
        return currentIndex;
    }

    public IKey getTabLabel(int index)
    {
        return IKey.constant(StringUtils.fileName(editors.get(index).getTexture().path));
    }

    public IKey getTabTooltip(int index)
    {
        return IKey.constant(editors.get(index).getTexture().path);
    }

    public Icon getTabIcon(int index)
    {
        return Icons.MATERIAL;
    }

    public boolean canCloseTab(int index)
    {
        return editors.size() > 1 && index >= 0 && index < editors.size();
    }

    public void switchTab(int index)
    {
        if (index < 0 || index >= editors.size() || currentIndex == index)
        {
            return;
        }

        this.finishModelStroke();
        this.withEditor(UITextureEditor::finishStroke);
        currentIndex = index;
        this.showCurrentEditor();
        this.syncTabs();
        
        if (this.layersPanel != null)
        {
            this.layersPanel.setEditor(this.getCurrentEditor());
        }
    }

    private UITextureEditor createEditor(Document document)
    {
        UITextureEditor editor = new UITextureEditor().saveCallback(this.saveCallback);
        editor.changedCallback(() -> this.colorAnalyzer.sourceChanged(editor));
        editor.paletteChangedCallback(() -> this.colorAnalyzer.paletteChanged(editor));
        editor.renameCallback((newLink) -> this.renameDocument(editor, newLink));
        editor.backgroundSupplier(() -> (float) this.brightness.getValue());
        editor.alphaLockSupplier(() -> this.alphaLockToggle.isActive());
        editor.tools(this.tools);
        editor.layersChangedCallback(() ->
        {
            if (this.layersPanel != null && this.getCurrentEditor() == editor)
            {
                this.layersPanel.updateLayers();
            }
        });
        editor.setDocument(document);
        editor.beforeDocumentChange(this::finishModelStroke);
        editor.full(this.editorHost);
        return editor;
    }

    /**
     * After a Save As changed {@code editor}'s document link, close any pre-existing tab that
     * already referenced the new link (its contents are discarded since the file on disk was just
     * overwritten) and refresh the tab strip.
     */
    private void renameDocument(UITextureEditor editor, Link newLink)
    {
        int editorIndex = -1;
        int duplicateIndex = -1;

        for (int i = 0; i < editors.size(); i++)
        {
            UITextureEditor other = editors.get(i);

            if (other == editor)
            {
                editorIndex = i;
            }
            else if (newLink.equals(other.getTexture()))
            {
                duplicateIndex = i;
            }
        }

        if (editorIndex < 0)
        {
            return;
        }

        if (duplicateIndex >= 0)
        {
            this.removeTab(duplicateIndex);
        }

        this.finishTabMutation();
    }

    private void showCurrentEditor()
    {
        if (editors.isEmpty())
        {
            return;
        }

        this.editorHost.removeAll();

        UITextureEditor toShow = editors.get(currentIndex);

        toShow.removeFromParent();
        this.editorHost.prepend(toShow);
        toShow.full(this.editorHost).w(this.currentSideView != null ? 0.5F : 1F);
        toShow.externalHover(this.isModelView() ? this.modelPreviewPanel.renderer::getHoverPixel : null);

        if (this.currentSideView != null)
        {
            this.editorHost.add(this.currentSideView);
        }

        if (this.isAnalyzerView())
        {
            this.colorAnalyzer.setEditor(toShow);
        }

        this.resize();
    }

    public UITextureEditor getCurrentEditor()
    {
        return editors.isEmpty() || currentIndex < 0 || currentIndex >= editors.size()
            ? null
            : editors.get(currentIndex);
    }

    private void addTabFromPath(String path)
    {
        this.openOrAddDocument(Link.create(path), true);
    }

    public void closeTab(int index)
    {
        if (!this.canCloseTab(index))
        {
            return;
        }

        this.removeTab(index);
        this.finishTabMutation();
    }

    public void closeOtherTabs(int index)
    {
        if (index < 0 || index >= editors.size() || editors.size() <= 1)
        {
            return;
        }

        for (int i = editors.size() - 1; i >= 0; i--)
        {
            if (i != index)
            {
                this.removeTab(i);
            }
        }

        this.finishTabMutation();
    }

    public void closeTabsLeft(int index)
    {
        if (index <= 0 || index >= editors.size())
        {
            return;
        }

        for (int i = index - 1; i >= 0; i--)
        {
            this.removeTab(i);
        }

        this.finishTabMutation();
    }

    public void closeTabsRight(int index)
    {
        if (index < 0 || index >= editors.size() - 1)
        {
            return;
        }

        for (int i = editors.size() - 1; i > index; i--)
        {
            this.removeTab(i);
        }

        this.finishTabMutation();
    }

    public void openNewTab()
    {
        UITextureEditor current = this.getCurrentEditor();
        Link currentLink = current != null ? current.getTexture() : null;

        UITexturePicker.findAllTextures(this.getContext(), currentLink, this::addTabFromPath);
    }

    private void removeTab(int index)
    {
        if (index < 0 || index >= editors.size())
        {
            return;
        }

        this.finishModelStroke();
        UITextureEditor editor = editors.remove(index);

        this.colorAnalyzer.forget(editor);
        editor.removeFromParent();
        editor.deleteTexture();

        if (editors.isEmpty())
        {
            currentIndex = -1;
        }
        else if (index < currentIndex)
        {
            currentIndex -= 1;
        }
        else if (currentIndex >= editors.size())
        {
            currentIndex = editors.size() - 1;
        }
    }

    private void finishTabMutation()
    {
        if (currentIndex >= 0 && currentIndex < editors.size())
        {
            this.showCurrentEditor();
        }

        this.syncTabs();
        
        if (this.layersPanel != null)
        {
            this.layersPanel.setEditor(this.getCurrentEditor());
        }
    }

    private void syncTabs()
    {
        if (this.tabs != null)
        {
            this.tabs.sync();
        }
    }

    private void swapColors()
    {
        int swap = this.primary.picker.color.getARGBColor();

        this.primary.setColor(this.secondary.picker.color.getARGBColor());
        this.secondary.setColor(swap);
    }

    public void fillTexture(Link current)
    {
        if (current != null)
        {
            this.openOrAddDocument(current, true);
        }
    }

    /**
     * Switches to an existing tab for {@code link} if one is open, otherwise loads the texture and
     * adds a new tab. When {@code setEditing} is {@code true} the resulting editor is marked as editing.
     */
    private void openOrAddDocument(Link link, boolean setEditing)
    {
        String path = link.toString();

        for (int i = 0; i < editors.size(); i++)
        {
            if (editors.get(i).getTexture().toString().equals(path))
            {
                this.switchTab(i);

                if (setEditing && !this.getCurrentEditor().isEditing())
                {
                    this.getCurrentEditor().setEditing(true);
                }

                return;
            }
        }

        Document document = this.loadDocument(link);

        if (document == null)
        {
            return;
        }

        UITextureEditor editor = this.createEditor(document);

        editors.add(editor);
        this.switchTab(editors.size() - 1);

        if (setEditing)
        {
            editor.setEditing(true);
        }
    }

    /**
     * Loads the editable document for {@code link}: deserializes the {@code NAME_INCLUDING_EXTENSION.dat}
     * sidecar next to the texture when present, otherwise builds a fresh single-layer document from
     * the texture's pixels.
     */
    private Document loadDocument(Link link)
    {
        File datFile = Document.datFile(BBSMod.getAssetsPath(link.path));

        if (datFile.isFile())
        {
            Document document = Document.read(link, datFile);

            if (document != null)
            {
                return document;
            }
        }

        Texture texture = BBSModClient.getTextures().getTexture(link);
        Pixels pixels = Texture.pixelsFromTexture(texture);

        return pixels == null ? null : Document.fromPixels(link, pixels);
    }

    @Override
    public void render(UIContext context)
    {
        this.tools.updateAltEyedropper();

        if (this.isAnalyzerView())
        {
            this.colorAnalyzer.updateSpotlight(context);
        }

        BBSColors.lightInputs = true;

        try
        {
            super.render(context);
        }
        finally
        {
            BBSColors.lightInputs = false;
        }

        UITextureEditor editor = this.getCurrentEditor();

        if (editor == null || editor.getPixels() == null)
        {
            return;
        }

        boolean modelHover = this.isModelView() && this.modelPreviewPanel.renderer.area.isInside(context);
        Area hoverArea = modelHover ? this.modelPreviewPanel.renderer.area : editor.area;
        Vector2i hover = modelHover ? this.modelPreviewPanel.renderer.getHoverPixel() : editor.getHoverPixel(context.mouseX, context.mouseY);

        if (hoverArea.isInside(context) && hover != null)
        {
            this.renderHoverInfo(context, editor, hover, hoverArea);
        }
    }

    private void renderHoverInfo(UIContext context, UITextureEditor editor, Vector2i hover, Area area)
    {
        Pixels pixels = editor.getPixels();
        int tw = pixels.width;
        int th = pixels.height;
        int px = tw <= 0 ? 0 : MathUtils.clamp(hover.x, 0, tw - 1);
        int py = th <= 0 ? 0 : MathUtils.clamp(hover.y, 0, th - 1);
        /* Read the merged colour across all layers at the cursor (document space). */
        Color color = editor.getMergedColor(hover.x, hover.y);

        int r = 0;
        int g = 0;
        int b = 0;
        int a = 0;

        if (color != null)
        {
            r = (int) Math.floor(color.r * 255);
            g = (int) Math.floor(color.g * 255);
            b = (int) Math.floor(color.b * 255);
            a = (int) Math.floor(color.a * 255);
        }

        String[] lines = {
            tw + "x" + th + " (" + px + ", " + py + ")",
            "\u00A7cR\u00A7aG\u00A79B\u00A7rA (" + r + ", " + g + ", " + b + ", " + a + ")",
        };

        FontRenderer font = context.batcher.getFont();
        int margin = 10;
        int ty = area.y + margin;

        for (String line : lines)
        {
            context.batcher.textShadow(line, area.ex() - margin - font.getWidth(line), ty);

            ty += font.getHeight() + 2;
        }
    }
}
