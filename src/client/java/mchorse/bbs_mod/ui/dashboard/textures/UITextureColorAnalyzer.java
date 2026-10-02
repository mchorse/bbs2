package mchorse.bbs_mod.ui.dashboard.textures;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.texture.TextureFilter;
import mchorse.bbs_mod.graphics.texture.TextureWrap;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.textures.data.ColorAnalysis;
import mchorse.bbs_mod.ui.dashboard.textures.data.ColorAnalysis.Order;
import mchorse.bbs_mod.ui.dashboard.textures.data.ColorAnalysis.Swatch;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.resources.Pixels;
import org.joml.Vector2i;
import mchorse.bbs_mod.graphics.window.BBSInput;

import java.util.BitSet;

public class UITextureColorAnalyzer extends UIElement
{
    private static final IKey[] ORDER_LABELS = {UIKeys.TEXTURES_ANALYZER_PROXIMITY, UIKeys.TEXTURES_ANALYZER_HUE, UIKeys.TEXTURES_ANALYZER_LIGHTNESS, UIKeys.TEXTURES_ANALYZER_SATURATION};

    private final UITexturePainter painter;
    private final UIScrollView controls;
    private final UITextureColorPalette palette;
    private final UITrackpad swatchSize;
    private final UITrackpad darkness;
    private final UIIcon order;
    private final UIIcon copyAll;
    private final UILabel status;
    private UITextureEditor editor;
    private ColorAnalysis analysis;
    private Texture mask;
    private BitSet maskColors;

    public UITextureColorAnalyzer(UITexturePainter painter)
    {
        this.painter = painter;
        this.controls = new UIScrollView();
        this.controls.scroll.cancelScrolling();
        this.controls.relative(this).x(4).y(4).w(1F, -8);
        this.palette = new UITextureColorPalette(this::updateLabels, this::editPalette, this::pickColor);
        this.palette.relative(this).x(4).w(1F, -8);

        this.status = UI.label(IKey.EMPTY, UIConstants.CONTROL_HEIGHT).labelAnchor(0, 0.5F);
        this.order = new UIIcon(Icons.FILTER, (UIIcon button) -> this.pickOrder());
        this.copyAll = new UIIcon(Icons.COPY, (UIIcon button) ->
        {
            if (this.analysis != null && !this.analysis.colors.isEmpty())
            {
                Window.setClipboard(this.analysis.copyHex());
                this.getContext().notifySuccess(UIKeys.TEXTURES_ANALYZER_COPIED);
            }
        });

        UIIcon refresh = new UIIcon(Icons.REFRESH, (UIIcon button) -> this.refresh());

        this.order.wh(UIConstants.CONTROL_HEIGHT, UIConstants.CONTROL_HEIGHT).tooltip(UIKeys.TEXTURES_ANALYZER_ORDER.format(ORDER_LABELS[0]));
        this.copyAll.wh(UIConstants.CONTROL_HEIGHT, UIConstants.CONTROL_HEIGHT).tooltip(UIKeys.TEXTURES_ANALYZER_COPY_ALL);
        refresh.wh(UIConstants.CONTROL_HEIGHT, UIConstants.CONTROL_HEIGHT).tooltip(UIKeys.TEXTURES_ANALYZER_REFRESH);

        UIElement header = UI.row(0, this.status, this.order, this.copyAll, refresh);

        header.relative(this.controls).w(1F).h(UIConstants.CONTROL_HEIGHT);

        this.swatchSize = new UITrackpad((Double value) -> this.palette.setSwatchSize(value.intValue()));
        this.swatchSize.integer().limit(1, 100).increment(2).setValue(30);
        this.darkness = new UITrackpad();
        this.darkness.integer().limit(0, 100).setValue(75);

        UIElement fields = UI.row(this.field(Icons.GALLERY, UIKeys.TEXTURES_ANALYZER_SIZE, this.swatchSize), this.field(Icons.LIGHT, UIKeys.TEXTURES_ANALYZER_DARKNESS, this.darkness));

        fields.relative(this.controls).y(UIConstants.CONTROL_HEIGHT + 4).w(1F);
        this.controls.add(header, fields);
        this.add(this.controls, this.palette);

        this.keys().register(Keys.UNDO, () -> this.editor.undo()).inside().active(() -> this.editor != null && this.editor.isEditing()).category(UIKeys.TEXTURES_KEYS_CATEGORY);
        this.keys().register(Keys.REDO, () -> this.editor.redo()).inside().active(() -> this.editor != null && this.editor.isEditing()).category(UIKeys.TEXTURES_KEYS_CATEGORY);
    }

    private UIElement field(Icon icon, IKey tooltip, UITrackpad input)
    {
        UIIcon indicator = new UIIcon(icon, null);

        indicator.wh(UIConstants.CONTROL_HEIGHT, UIConstants.CONTROL_HEIGHT).tooltip(tooltip);
        input.h(UIConstants.CONTROL_HEIGHT).tooltip(tooltip);

        return UI.row(0, indicator, input);
    }

    @Override
    protected void afterResizeApplied()
    {
        int contentHeight = 2 * UIConstants.CONTROL_HEIGHT + 4;
        int controlsHeight = MathUtils.clamp(this.area.h / 2, 2 * UIConstants.CONTROL_HEIGHT, contentHeight);

        this.controls.h(controlsHeight);
        this.controls.scroll.scrollSize = contentHeight;
        this.palette.y(controlsHeight + 8).h(1F, -controlsHeight - 12);
    }

    public void setEditor(UITextureEditor editor)
    {
        ColorAnalysis analysis = editor == null || editor.getDocument() == null ? null : editor.getDocument().colorAnalysis;

        if (this.editor == editor && this.analysis == analysis)
        {
            return;
        }

        this.releaseMask();

        if (this.editor != null)
        {
            this.editor.analyzerSelectionCallback(null);
        }

        if (this.analysis != null)
        {
            this.analysis.invalidate();
        }

        this.editor = editor;
        this.analysis = analysis;
        this.palette.setAnalysis(this.analysis);

        if (this.analysis != null)
        {
            this.editor.analyzerSelectionCallback(this::selectColorAt);
            this.order.tooltip(UIKeys.TEXTURES_ANALYZER_ORDER.format(ORDER_LABELS[this.analysis.order.ordinal()]));
            this.refresh();
        }
    }

    private void selectColorAt(Vector2i pixel)
    {
        if (this.editor == null || this.analysis == null || pixel.x < 0 || pixel.y < 0 || pixel.x >= this.editor.getWidth() || pixel.y >= this.editor.getHeight())
        {
            return;
        }

        int rgb;

        if (this.analysis.stale)
        {
            Color color = this.editor.getMergedColor(pixel.x, pixel.y);

            if (color == null || Colors.getA(color.getARGBColor()) < 250 / 255F)
            {
                return;
            }

            rgb = color.getRGBColor();
        }
        else
        {
            int index = this.analysis.cells[pixel.y * this.analysis.width + pixel.x];

            if (index < 0)
            {
                return;
            }

            rgb = this.analysis.colors.get(index).rgb;
        }

        if (this.analysis.findRow(rgb) != null)
        {
            this.analysis.selected.add(rgb);
            this.analysis.anchor = rgb;
            this.updateLabels();
        }
    }

    public void sourceChanged(UITextureEditor editor)
    {
        ColorAnalysis analysis = editor.getDocument() == null ? null : editor.getDocument().colorAnalysis;

        if (analysis != null)
        {
            analysis.invalidate();
        }

        if (this.editor == editor)
        {
            if (this.analysis != analysis)
            {
                this.setEditor(editor);

                return;
            }

            editor.setAnalyzerOverlay(null, 0);
            this.updateLabels();
        }
    }

    public void paletteChanged(UITextureEditor editor)
    {
        if (this.editor == editor)
        {
            this.releaseMask();
            this.palette.rebuild();
            this.order.tooltip(UIKeys.TEXTURES_ANALYZER_ORDER.format(ORDER_LABELS[this.analysis.order.ordinal()]));
        }
    }

    private void editPalette(Runnable mutation)
    {
        if (this.editor != null)
        {
            this.editor.recordPaletteChange(mutation);
        }
    }

    private void pickColor(int rgb)
    {
        this.painter.finishModelStroke();

        if (this.editor != null)
        {
            this.editor.finishStroke();
        }

        this.painter.primary.setColor(Colors.opaque(rgb));
    }

    public void forget(UITextureEditor editor)
    {
        if (this.editor == editor)
        {
            this.setEditor(null);
        }
    }

    public void cleanUp()
    {
        this.setEditor(null);
    }

    private void refresh()
    {
        if (this.editor == null || this.analysis == null)
        {
            return;
        }

        this.painter.finishModelStroke();
        this.editor.finishStroke();
        this.releaseMask();

        Pixels pixels = this.editor.flattenLayers();

        if (pixels == null)
        {
            return;
        }

        try
        {
            this.editor.recordPaletteChange(() ->
            {
                this.analysis.analyze(pixels.width, pixels.height, (index) -> pixels.getColor(index).getARGBColor());
            });
        }
        finally
        {
            pixels.delete();
        }

        this.palette.rebuild();
    }

    private void pickOrder()
    {
        if (this.analysis == null)
        {
            return;
        }

        ContextMenuManager menu = new ContextMenuManager();

        for (Order order : Order.values())
        {
            menu.action(Icons.FILTER, ORDER_LABELS[order.ordinal()], this.analysis.order == order, () ->
            {
                this.editPalette(() ->
                {
                    this.analysis.order = order;
                    this.analysis.sortRows();
                });
            });
        }

        this.getContext().replaceContextMenu(menu.create());
    }

    private void updateLabels()
    {
        if (this.analysis == null)
        {
            this.status.label = IKey.EMPTY;
            this.status.tooltip(IKey.EMPTY);
            this.copyAll.setEnabled(false);

            return;
        }

        this.palette.addRow.tooltip(this.analysis.selected.isEmpty() ? UIKeys.TEXTURES_ANALYZER_ADD_ROW : UIKeys.TEXTURES_ANALYZER_NEW_ROW.format(this.analysis.selected.size()));
        IKey status = this.analysis.stale ? UIKeys.TEXTURES_ANALYZER_STALE : UIKeys.TEXTURES_ANALYZER_COLORS.format(this.analysis.colors.size());

        this.status.label = status;
        this.status.tooltip(status);
        this.copyAll.setEnabled(!this.analysis.colors.isEmpty());
    }

    public void updateSpotlight(UIContext context)
    {
        if (this.editor == null || this.analysis == null)
        {
            return;
        }

        if (this.analysis.stale || this.palette.isDragging())
        {
            this.editor.setAnalyzerOverlay(null, 0);

            return;
        }

        Integer hover = context.hasContextMenu() ? null : this.palette.getHoveredColor(context);
        boolean selection = hover == null ? this.analysis.selected.size() >= 2 : this.analysis.selected.contains(hover);
        BitSet active = new BitSet(this.analysis.colors.size());

        for (int i = 0; i < this.analysis.colors.size(); i++)
        {
            Swatch color = this.analysis.colors.get(i);

            if (selection ? this.analysis.selected.contains(color.rgb) : hover != null && hover == color.rgb)
            {
                active.set(i);
            }
        }

        if (active.isEmpty())
        {
            this.editor.setAnalyzerOverlay(null, 0);

            return;
        }

        if (!active.equals(this.maskColors))
        {
            Pixels pixels = Pixels.fromSize(this.analysis.width, this.analysis.height);

            try
            {
                Color color = Color.rgb(0x08090d);

                for (int i = 0; i < this.analysis.cells.length; i++)
                {
                    short cell = this.analysis.cells[i];

                    color.a = cell >= 0 && active.get(cell) ? 0F : 1F;
                    pixels.setColor(i, color);
                }

                pixels.rewindBuffer();

                if (this.mask == null)
                {
                    this.mask = new Texture();
                    this.mask.setFilter(TextureFilter.NEAREST);
                    this.mask.setWrap(TextureWrap.CLAMP_TO_EDGE);
                }

                this.mask.bind();
                this.mask.updateTexture(pixels);
                this.mask.unbind();
                this.maskColors = active;
            }
            finally
            {
                pixels.delete();
            }
        }

        this.editor.setAnalyzerOverlay(this.mask, (float) this.darkness.getValue() / 100F);
    }

    private void releaseMask()
    {
        if (this.editor != null)
        {
            this.editor.setAnalyzerOverlay(null, 0);
        }

        if (this.mask != null)
        {
            this.mask.delete();
            this.mask = null;
        }

        this.maskColors = null;
    }

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        return this.area.isInside(context) || super.subMouseClicked(context);
    }

    @Override
    protected boolean subKeyPressed(UIContext context)
    {
        if (context.isPressed(BBSInput.KEY_ESCAPE) && this.analysis != null && (!this.analysis.selected.isEmpty() || this.palette.isDragging()))
        {
            this.analysis.selected.clear();
            this.analysis.anchor = null;
            this.palette.cancelDrag();
            this.updateLabels();

            return true;
        }

        return super.subKeyPressed(context);
    }

    @Override
    public void render(UIContext context)
    {
        boolean lightInputs = BBSColors.lightInputs;

        BBSColors.lightInputs = false;

        try
        {
            this.area.render(context.batcher, BBSColors.a75());
            super.render(context);
        }
        finally
        {
            BBSColors.lightInputs = lightInputs;
        }
    }
}
