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
    private static final int MAX_BRUSH_SIZE = 1024;

    private List<UITextureEditor> editors = new ArrayList<>();
    private int currentIndex = -1;
    public UITrackpad brightness;
    public UITrackpad brushSize;
    public UITrackpad brushSoftness;
    public UITrackpad brushAlpha;

    public UIColor primary;
    public UIColor secondary;
    private UIElement colorPickersRow;

    public UIIcon saveIcon;
    public UIIcon resizeIcon;
    public UIIcon extractIcon;
    public UIIcon analyzeIcon;

    private TexturePaintTool activeTool = TexturePaintTool.BRUSH;
    private TextureStrokeShape activeStrokeShape = TextureStrokeShape.SQUARE;
    private ModelFillMode activeFillMode = ModelFillMode.CONNECTED_COLORS;
    private TextureSelectionMode activeSelectionMode = TextureSelectionMode.RECTANGLE;
    private boolean brushBuildUp;

    /**
     * Non-null while Alt is held to temporarily use the eyedropper; stores the tool to restore on Alt release.
     * Null means Alt-eyedropper is not active.
     */
    private TexturePaintTool toolBeforeAltPipette;

    /**
     * Non-null while the right mouse button drives the temporary eraser; stores the tool to restore
     * when the stroke ends. Null means the right-mouse-button eraser is not active.
     */
    private TexturePaintTool toolBeforeSecondaryEraser;

    private UIElement iconBar;
    private UIScrollView toolBar;
    private UIElement editorHost;
    private UIScrollView options;

    private UIElement layersHost;
    private UILayersPanel layersPanel;

    private UIIcon toolIconBrush;
    private UIIcon toolIconEraser;
    private UIIcon toolIconMove;
    private UIIcon toolIconFill;
    private UIIcon toolIconGradient;
    private UIIcon toolIconPipette;
    private UIIcon toolIconSelection;
    private UIIcon modelPreviewIcon;
    private UIIcon modelPickerIcon;
    
    private UIModelPreviewPanel modelPreviewPanel;
    private UITextureColorAnalyzer colorAnalyzer;
    private UIElement currentSideView;

    private UIElement trackpadOptions;
    private UISeparator toolOptionsSeparator;
    private UIElement brightnessOption;
    private UIElement brushSizeOption;
    private UIElement brushSoftnessOption;
    private UIElement brushAlphaOption;
    private UIIcon roundBrushToggle;
    private UIIcon brushBuildUpToggle;
    private UIIcon mirrorToggle;
    private UIIcon alphaLockToggle;
    private UIElement eraserOpacityOption;
    private UITrackpad eraserOpacity;
    private UIElement gradientVarianceOption;
    private UITrackpad gradientVariance;
    private UIElement gradientDistributionOption;
    private UITrackpad gradientDistribution;
    private UIIcon fillMode;
    private UIIcon selectionMode;

    private UITextureTabs tabs;
    private UIElement content;
    private final Consumer<Link> saveCallback;

    public UITexturePainter(Consumer<Link> saveCallback)
    {
        this.saveCallback = saveCallback;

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

        this.toolIconBrush = this.createToolIcon(Icons.BRUSH, UIKeys.TEXTURES_TOOLS_BRUSH, TexturePaintTool.BRUSH);
        this.toolIconEraser = this.createToolIcon(Icons.ERASER, UIKeys.TEXTURES_TOOLS_ERASER, TexturePaintTool.ERASER);
        this.toolIconMove = this.createToolIcon(Icons.ALL_DIRECTIONS, UIKeys.TEXTURES_TOOLS_MOVE, TexturePaintTool.MOVE);
        this.toolIconFill = this.createToolIcon(Icons.BUCKET, UIKeys.TEXTURES_TOOLS_FILL, TexturePaintTool.FILL);
        this.toolIconGradient = this.createToolIcon(Icons.PAINT_ROLLER, UIKeys.TEXTURES_TOOLS_GRADIENT, TexturePaintTool.GRADIENT);
        this.toolIconPipette = this.createToolIcon(Icons.EYEDROPPER, UIKeys.TEXTURES_TOOLS_EYEDROPPER, TexturePaintTool.PIPETTE);
        this.toolIconSelection = this.createToolIcon(Icons.OUTLINE, UIKeys.TEXTURES_TOOLS_SELECTION, TexturePaintTool.SELECTION);
        this.modelPreviewIcon = new UIIcon(Icons.POSE, (b) -> this.toggleModelPreview());

        this.modelPreviewIcon.tooltip(UIKeys.TEXTURES_PREVIEW_MODEL, Direction.BOTTOM);
        this.modelPreviewIcon.highlight(() -> this.isModelView() ? Direction.BOTTOM : null);
        this.modelPickerIcon = new UIIcon(Icons.MORE, (b) -> this.openModelPreview());
        this.modelPickerIcon.tooltip(UIKeys.FORMS_EDITOR_MODEL_PICK_MODEL, Direction.BOTTOM);
        this.modelPickerIcon.setVisible(false);

        this.toolBar.add(this.saveIcon, this.resizeIcon, this.extractIcon, this.analyzeIcon, new UISeparator().margin(UIConstants.MARGIN, 0), this.toolIconBrush, this.toolIconEraser, this.toolIconMove, this.toolIconFill, this.toolIconGradient, this.toolIconPipette, this.toolIconSelection, new UISeparator().margin(UIConstants.MARGIN, 0), this.modelPreviewIcon, this.modelPickerIcon);
        this.iconBar.add(this.toolBar);
    }

    private UIIcon createToolIcon(Icon icon, IKey tooltip, TexturePaintTool tool)
    {
        UIIcon button = new UIIcon(icon, (b) -> this.userSelectTool(tool));

        button.highlight(() -> this.activeTool == tool ? Direction.BOTTOM : null);

        if (tooltip != null)
        {
            button.tooltip(tooltip, Direction.BOTTOM);
        }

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
        this.brightnessOption = this.createTrackpadOption(Icons.SUN, UIKeys.TEXTURES_VIEWER_BRIGHTNESS, this.brightness);

        this.brushSize = new UITrackpad((v) -> this.setBrushSize(v.intValue()));
        this.brushSize.integer().limit(1, MAX_BRUSH_SIZE, true).setValue(1);
        this.brushSoftness = new UITrackpad((v) -> {});
        this.brushSoftness.integer().limit(0, 100, true).setValue(0);
        this.brushAlpha = new UITrackpad((v) -> {});
        this.brushAlpha.integer().limit(0, 100, true).setValue(100);

        this.brushSizeOption = this.createTrackpadOption(Icons.SCALE, UIKeys.TEXTURES_BRUSH_SIZE, this.brushSize);
        this.brushSoftnessOption = this.createTrackpadOption(Icons.FADING, UIKeys.TEXTURES_BRUSH_SOFTNESS, this.brushSoftness);
        this.brushAlphaOption = this.createTrackpadOption(Icons.CHECKBOARD, UIKeys.TEXTURES_BRUSH_ALPHA, this.brushAlpha);
        this.roundBrushToggle = new UIIcon(Icons.CIRCLE, (b) -> this.setRoundBrushEnabled(this.activeStrokeShape != TextureStrokeShape.CIRCLE));
        this.roundBrushToggle.wh(OPTIONS_CONTROL_HEIGHT, OPTIONS_CONTROL_HEIGHT).maxH(OPTIONS_CONTROL_HEIGHT);
        this.roundBrushToggle.tooltip(UIKeys.TEXTURES_BRUSH_SHAPE_CIRCLE, Direction.BOTTOM);
        this.roundBrushToggle.highlight(() -> this.activeStrokeShape == TextureStrokeShape.CIRCLE ? Direction.BOTTOM : null);
        this.brushBuildUpToggle = new UIIcon(Icons.GALLERY, (b) -> this.brushBuildUp = !this.brushBuildUp);
        this.brushBuildUpToggle.wh(OPTIONS_CONTROL_HEIGHT, OPTIONS_CONTROL_HEIGHT).maxH(OPTIONS_CONTROL_HEIGHT);
        this.brushBuildUpToggle.tooltip(UIKeys.TEXTURES_BRUSH_ACCUMULATIVE, Direction.BOTTOM);
        this.brushBuildUpToggle.highlight(() -> this.brushBuildUp ? Direction.BOTTOM : null);

        this.mirrorToggle = new UIIcon(Icons.X, (b) ->
        {
            this.finishModelStroke();
            b.active(!b.isActive());
        });
        this.mirrorToggle.wh(OPTIONS_CONTROL_HEIGHT, OPTIONS_CONTROL_HEIGHT).maxH(OPTIONS_CONTROL_HEIGHT);
        this.mirrorToggle.tooltip(UIKeys.TEXTURES_MODEL_MIRROR, Direction.BOTTOM);
        this.mirrorToggle.highlight(() -> this.mirrorToggle.isActive() ? Direction.BOTTOM : null);
        this.mirrorToggle.keys().register(Keys.PIXEL_MIRROR, this.mirrorToggle::clickItself).strict().category(UIKeys.TEXTURES_KEYS_CATEGORY);

        this.eraserOpacity = new UITrackpad((v) -> {});
        this.eraserOpacity.limit(0, 100).setValue(100);
        this.eraserOpacityOption = this.createTrackpadOption(Icons.DROP, UIKeys.TEXTURES_ERASER_OPACITY, this.eraserOpacity);

        this.gradientVariance = new UITrackpad((v) -> {});
        this.gradientVariance.integer().limit(0, 100, true).setValue(0);
        this.gradientVarianceOption = this.createTrackpadOption(Icons.SPRAY, UIKeys.TEXTURES_GRADIENT_VARIANCE, this.gradientVariance);
        this.gradientDistribution = new UITrackpad((v) -> {});
        this.gradientDistribution.limit(-1, 1).values(0.05, 0.01, 0.2).setValue(0);
        this.gradientDistributionOption = this.createTrackpadOption(Icons.CURVES, UIKeys.TEXTURES_GRADIENT_DISTRIBUTION, this.gradientDistribution);

        this.fillMode = new UIIcon(this::getModelFillModeIcon, (b) -> this.openFillModeMenu());
        this.fillMode.wh(OPTIONS_CONTROL_HEIGHT, OPTIONS_CONTROL_HEIGHT).maxH(OPTIONS_CONTROL_HEIGHT);
        this.fillMode.tooltip(UIKeys.TEXTURES_FILL_MODE, Direction.BOTTOM);

        this.selectionMode = new UIIcon(this::getSelectionModeIcon, (b) -> this.openSelectionModeMenu());
        this.selectionMode.wh(OPTIONS_CONTROL_HEIGHT, OPTIONS_CONTROL_HEIGHT).maxH(OPTIONS_CONTROL_HEIGHT);
        this.selectionMode.tooltip(UIKeys.TEXTURES_SELECTION_MODE, Direction.BOTTOM);

        this.trackpadOptions = UI.row(UIConstants.SCROLL_PADDING);
        this.trackpadOptions.row().resize().height(OPTIONS_CONTROL_HEIGHT);
        this.toolOptionsSeparator = new UISeparator();
        this.toolOptionsSeparator.margin(UIConstants.MARGIN, 0);

        this.options.add(this.colorPickersRow, this.alphaLockToggle, new UISeparator().margin(UIConstants.MARGIN, 0), this.trackpadOptions, this.toolOptionsSeparator, this.roundBrushToggle, this.brushBuildUpToggle, this.mirrorToggle, this.fillMode, this.selectionMode);
    }

    private UIElement createTrackpadOption(Icon icon, IKey tooltip, UITrackpad trackpad)
    {
        UIElement option = new UIElement();

        option.wh(OPTIONS_CONTROL_HEIGHT + 60, OPTIONS_CONTROL_HEIGHT);
        option.tooltip(tooltip, Direction.BOTTOM);

        trackpad.relative(option).x(OPTIONS_CONTROL_HEIGHT).y(0.5F).anchorY(0.5F).wh(60, UIConstants.CONTROL_HEIGHT).maxW(60).maxH(UIConstants.CONTROL_HEIGHT);

        UIIcon label = new UIIcon(icon, null);

        label.relative(option).wh(OPTIONS_CONTROL_HEIGHT, OPTIONS_CONTROL_HEIGHT).maxH(OPTIONS_CONTROL_HEIGHT);
        label.hoverColor(label.activeColor);

        option.add(label, trackpad);

        return option;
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
        this.keys().register(Keys.PIXEL_TOOL_BRUSH, () -> this.userSelectTool(TexturePaintTool.BRUSH)).inside().category(category);
        this.keys().register(Keys.PIXEL_TOOL_ERASER, () -> this.userSelectTool(TexturePaintTool.ERASER)).inside().category(category);
        this.keys().register(Keys.PIXEL_TOOL_MOVE, () -> this.userSelectTool(TexturePaintTool.MOVE)).inside().category(category);
        this.keys().register(Keys.PIXEL_TOOL_FILL, () -> this.userSelectTool(TexturePaintTool.FILL)).inside().strict().category(category);
        this.keys().register(Keys.PIXEL_TOOL_GRADIENT, () -> this.userSelectTool(TexturePaintTool.GRADIENT)).inside().category(category);
        this.keys().register(Keys.PIXEL_TOOL_SELECTION, () -> this.userSelectTool(TexturePaintTool.SELECTION)).inside().category(category);
        this.keys().register(Keys.PIXEL_BRUSH_DEC, () -> this.adjustBrushSize(-1)).inside().category(category);
        this.keys().register(Keys.PIXEL_BRUSH_INC, () -> this.adjustBrushSize(1)).inside().category(category);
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

    private boolean isModelView()
    {
        return this.currentSideView == this.modelPreviewPanel;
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

    private void adjustBrushSize(int delta)
    {
        int n = MathUtils.clamp((int) this.brushSize.getValue() + delta, 1, MAX_BRUSH_SIZE);

        if (n == (int) this.brushSize.getValue())
        {
            return;
        }

        this.brushSize.setValue(n);
        this.setBrushSize(n);
    }

    /**
     * Current pixel tool for the texture editor (single source of truth for UI and canvas input).
     */
    public TexturePaintTool getActiveTexturePaintTool()
    {
        return this.activeTool;
    }

    public TextureStrokeShape getActiveTextureStrokeShape()
    {
        return this.activeStrokeShape;
    }

    public ModelFillMode getModelFillMode()
    {
        return this.activeFillMode;
    }

    private Icon getModelFillModeIcon()
    {
        return switch (this.activeFillMode)
        {
            case ELEMENT -> Icons.BLOCK;
            case FACE -> Icons.SQUARE;
            case CONNECTED_COLORS -> Icons.MATERIAL;
        };
    }

    private void openFillModeMenu()
    {
        this.getContext().replaceContextMenu((menu) ->
        {
            menu.action(Icons.BLOCK, UIKeys.TEXTURES_FILL_MODE_ELEMENT, this.activeFillMode == ModelFillMode.ELEMENT, () -> this.setModelFillMode(ModelFillMode.ELEMENT));
            menu.action(Icons.SQUARE, UIKeys.TEXTURES_FILL_MODE_FACE, this.activeFillMode == ModelFillMode.FACE, () -> this.setModelFillMode(ModelFillMode.FACE));
            menu.action(Icons.MATERIAL, UIKeys.TEXTURES_FILL_MODE_CONNECTED_COLORS, this.activeFillMode == ModelFillMode.CONNECTED_COLORS, () -> this.setModelFillMode(ModelFillMode.CONNECTED_COLORS));
        });
    }

    private void setModelFillMode(ModelFillMode mode)
    {
        this.finishModelStroke();
        this.activeFillMode = mode;
    }

    private Icon getSelectionModeIcon()
    {
        return switch (this.activeSelectionMode)
        {
            case RECTANGLE -> Icons.OUTLINE;
            case BRUSH -> Icons.BRUSH;
            case COLOR -> Icons.COLOR;
            case WAND -> Icons.MATERIAL;
        };
    }

    private void openSelectionModeMenu()
    {
        this.getContext().replaceContextMenu((menu) ->
        {
            menu.action(Icons.OUTLINE, UIKeys.TEXTURES_SELECTION_MODE_RECTANGLE, this.activeSelectionMode == TextureSelectionMode.RECTANGLE, () -> this.setSelectionMode(TextureSelectionMode.RECTANGLE));
            menu.action(Icons.BRUSH, UIKeys.TEXTURES_SELECTION_MODE_BRUSH, this.activeSelectionMode == TextureSelectionMode.BRUSH, () -> this.setSelectionMode(TextureSelectionMode.BRUSH));
            menu.action(Icons.COLOR, UIKeys.TEXTURES_SELECTION_MODE_COLOR, this.activeSelectionMode == TextureSelectionMode.COLOR, () -> this.setSelectionMode(TextureSelectionMode.COLOR));
            menu.action(Icons.MATERIAL, UIKeys.TEXTURES_SELECTION_MODE_WAND, this.activeSelectionMode == TextureSelectionMode.WAND, () -> this.setSelectionMode(TextureSelectionMode.WAND));
        });
    }

    private void setSelectionMode(TextureSelectionMode mode)
    {
        this.activeSelectionMode = mode;
        this.refreshToolUi();
    }

    public boolean isBrushBuildUpEnabled()
    {
        return this.brushBuildUp;
    }

    public boolean isMirrorEnabled()
    {
        return this.mirrorToggle.isActive();
    }

    private void setActiveTool(TexturePaintTool tool)
    {
        if (this.activeTool == tool)
        {
            return;
        }

        this.activeTool = tool;
        this.refreshToolUi();
    }

    /**
     * Tool change from UI or keyboard shortcuts; also cancels any active temporary mode (Alt-eyedropper or
     * right-mouse-button eraser) so releasing the modifier afterwards does not unexpectedly restore the
     * old tool.
     */
    private void userSelectTool(TexturePaintTool tool)
    {
        this.finishModelStroke();
        this.toolBeforeAltPipette = null;
        this.toolBeforeSecondaryEraser = null;
        this.setActiveTool(tool);
    }

    private void setRoundBrushEnabled(boolean value)
    {
        this.activeStrokeShape = value ? TextureStrokeShape.CIRCLE : TextureStrokeShape.SQUARE;
    }

    private void updateAltPipetteHold()
    {
        boolean alt = Window.isAltPressed();

        if (alt && this.toolBeforeAltPipette == null && this.toolBeforeSecondaryEraser == null && this.activeTool != TexturePaintTool.PIPETTE)
        {
            this.finishModelStroke();
            this.toolBeforeAltPipette = this.activeTool;
            this.setActiveTool(TexturePaintTool.PIPETTE);
        }
        else if (!alt && this.toolBeforeAltPipette != null)
        {
            this.setActiveTool(this.toolBeforeAltPipette);
            this.toolBeforeAltPipette = null;
        }
    }

    /**
     * Engages ({@code engage == true}) or disengages the right-mouse-button eraser. While engaged the
     * active tool is temporarily switched to the eraser; on release the previously selected tool (the
     * brush) is restored. Driven by {@link UIPixelsEditor}'s canvas input, mirroring the Alt-eyedropper
     * temporary mode in {@link #updateAltPipetteHold()}.
     */
    private void setSecondaryEraser(boolean engage)
    {
        if (engage)
        {
            if (this.toolBeforeSecondaryEraser == null)
            {
                this.toolBeforeSecondaryEraser = this.activeTool;
                this.setActiveTool(TexturePaintTool.ERASER);
            }
        }
        else if (this.toolBeforeSecondaryEraser != null)
        {
            this.setActiveTool(this.toolBeforeSecondaryEraser);
            this.toolBeforeSecondaryEraser = null;
        }
    }

    void refreshToolUi()
    {
        boolean modelView = this.isModelView();

        this.brushSizeOption.tooltip(modelView ? UIKeys.TEXTURES_MODEL_BRUSH_SIZE : UIKeys.TEXTURES_BRUSH_SIZE, Direction.BOTTOM);
        boolean strokeTool = this.activeTool == TexturePaintTool.BRUSH || this.activeTool == TexturePaintTool.ERASER;
        boolean eraserTool = this.activeTool == TexturePaintTool.ERASER;
        boolean selectionTool = this.activeTool == TexturePaintTool.SELECTION;
        boolean selectionBrush = selectionTool && this.activeSelectionMode == TextureSelectionMode.BRUSH;
        ModelInstance model = this.modelPreviewPanel.getModel();

        this.trackpadOptions.removeAll();
        this.trackpadOptions.add(this.brightnessOption);

        if (strokeTool)
        {
            this.trackpadOptions.add(this.brushSizeOption, this.brushSoftnessOption);
        }
        else if (selectionBrush)
        {
            this.trackpadOptions.add(this.brushSizeOption);
        }

        if (this.activeTool == TexturePaintTool.BRUSH)
        {
            this.trackpadOptions.add(this.brushAlphaOption);
        }

        if (eraserTool)
        {
            this.trackpadOptions.add(this.eraserOpacityOption);
        }

        if (this.activeTool == TexturePaintTool.GRADIENT)
        {
            this.trackpadOptions.add(this.gradientVarianceOption, this.gradientDistributionOption);
        }

        this.roundBrushToggle.setVisible(strokeTool || selectionBrush);
        this.brushBuildUpToggle.setVisible(strokeTool);
        this.mirrorToggle.setVisible(modelView && strokeTool && model != null && model.model instanceof Model);
        this.fillMode.setVisible(modelView && this.activeTool == TexturePaintTool.FILL && model != null && model.model instanceof Model);
        this.selectionMode.setVisible(selectionTool);
        this.toolOptionsSeparator.setVisible(strokeTool || selectionTool || this.fillMode.isVisible());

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
        editor.colorSupplier(() -> this.primary.picker.color);
        editor.secondaryColorSupplier(() -> this.secondary.picker.color);
        editor.pickColorConsumer((color) -> this.primary.setColor(color.getARGBColor()));
        editor.backgroundSupplier(() -> (float) this.brightness.getValue());
        editor.toolSupplier(this::getActiveTexturePaintTool);
        editor.strokeShapeSupplier(this::getActiveTextureStrokeShape);
        editor.selectionModeSupplier(() -> this.activeSelectionMode);
        editor.strokeBuildUpSupplier(this::isBrushBuildUpEnabled);
        editor.alphaLockSupplier(() -> this.alphaLockToggle.isActive());
        editor.brushSoftnessSupplier(() -> (float) this.brushSoftness.getValue() / 100.0F);
        editor.brushAlphaSupplier(() -> (float) this.brushAlpha.getValue() / 100.0F);
        editor.eraserOpacitySupplier(() -> (float) this.eraserOpacity.getValue() / 100.0F);
        editor.gradientVarianceSupplier(() -> (float) this.gradientVariance.getValue() / 100.0F);
        editor.gradientDistributionSupplier(() -> (float) this.gradientDistribution.getValue());
        editor.secondaryEraserToggle(this::setSecondaryEraser);
        editor.layersChangedCallback(() ->
        {
            if (this.layersPanel != null && this.getCurrentEditor() == editor)
            {
                this.layersPanel.updateLayers();
            }
        });
        editor.setBrushSize((int) this.brushSize.getValue());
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
        toShow.setBrushSize((int) this.brushSize.getValue());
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

    private void setBrushSize(int size)
    {
        UITextureEditor editor = this.getCurrentEditor();
        if (editor != null)
        {
            editor.setBrushSize(size);
        }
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
        this.updateAltPipetteHold();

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
