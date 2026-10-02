package mchorse.bbs_mod.ui.dashboard.textures;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.textures.data.ColorAnalysis;
import mchorse.bbs_mod.ui.dashboard.textures.data.ColorAnalysis.Row;
import mchorse.bbs_mod.ui.dashboard.textures.data.ColorAnalysis.Swatch;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.IUIElement;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.graphics.window.BBSInput;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

public class UITextureColorPalette extends UIScrollView
{
    private static final int ROW_HEADER_HEIGHT = 20;

    public final UIIcon addRow;
    private final Runnable changed;
    private final Consumer<Runnable> edit;
    private final IntConsumer pickColor;
    private final List<PaletteRow> rows = new ArrayList<>();
    private ColorAnalysis analysis;
    private int swatchSize = 30;
    private ColorCell pressed;
    private Integer lastClicked;

    private int pressX;
    private int pressY;
    private boolean dragging;
    private boolean selectOnRelease;

    public UITextureColorPalette(Runnable changed, Consumer<Runnable> edit, IntConsumer pickColor)
    {
        this.changed = changed;
        this.edit = edit;
        this.pickColor = pickColor;

        this.scroll.cancelScrolling();
        this.addRow = new UIIcon(Icons.ADD, (UIIcon button) ->
        {
            if (this.analysis != null)
            {
                this.edit.accept(this.analysis::addRow);
            }
        });
        this.addRow.relative(this).w(1F).h(UIConstants.CONTROL_HEIGHT).tooltip(UIKeys.TEXTURES_ANALYZER_ADD_ROW);
    }

    public void setAnalysis(ColorAnalysis analysis)
    {
        this.analysis = analysis;
        this.lastClicked = null;

        this.scroll.setScroll(0);
        this.rebuild();
    }

    public void setSwatchSize(int size)
    {
        this.swatchSize = size;
        this.resize();
    }

    public void rebuild()
    {
        this.cancelDrag();
        this.removeAll();
        this.rows.clear();

        if (this.analysis != null)
        {
            for (Row row : this.analysis.rows)
            {
                PaletteRow element = new PaletteRow(row);

                element.relative(this);
                this.rows.add(element);
                this.add(element);
            }
        }

        this.addRow.setEnabled(this.analysis != null);
        this.add(this.addRow);
        this.resize();
        this.changed.run();
    }

    @Override
    protected void afterResizeApplied()
    {
        int width = Math.max(1, this.area.w);
        int y = 0;

        for (PaletteRow row : this.rows)
        {
            row.xy(0, y).w(width);
            row.resize();

            int height = ROW_HEADER_HEIGHT + row.swatches.area.h;

            row.h(height);
            y += height + 4;
        }

        this.addRow.y(y);
        this.scroll.scrollSize = y + UIConstants.CONTROL_HEIGHT;
    }

    public boolean isDragging()
    {
        return this.dragging;
    }

    public void cancelDrag()
    {
        this.pressed = null;
        this.dragging = false;
        this.selectOnRelease = false;
    }

    public Integer getHoveredColor(UIContext context)
    {
        if (!this.area.isInside(context))
        {
            return null;
        }

        this.apply(context);
        Integer color = null;

        for (PaletteRow row : this.rows)
        {
            for (ColorCell cell : row.cells)
            {
                if (cell.contains(context))
                {
                    color = cell.color.rgb;
                }
            }
        }

        this.unapply(context);

        return color;
    }

    private void press(ColorCell cell, UIContext context)
    {
        if (Window.isAltPressed())
        {
            this.cancelDrag();
            this.lastClicked = null;
            this.pickColor.accept(cell.color.rgb);

            return;
        }

        this.pressed = cell;
        this.pressX = context.mouseX();
        this.pressY = context.mouseY();
        this.dragging = false;
        this.selectOnRelease = !Window.isCtrlPressed() && !Window.isShiftPressed() && this.analysis.selected.contains(cell.color.rgb);

        if (!this.selectOnRelease)
        {
            this.analysis.select(cell.color.rgb, Window.isCtrlPressed(), Window.isShiftPressed());
        }

        if (context.isDoubleClick() && this.lastClicked != null && this.lastClicked == cell.color.rgb)
        {
            Window.setClipboard(cell.color.hex());
            context.notifySuccess(UIKeys.TEXTURES_ANALYZER_COPIED);
        }

        this.lastClicked = cell.color.rgb;
        this.changed.run();
    }

    private Drop findDrop(UIContext context)
    {
        for (PaletteRow row : this.rows)
        {
            if (!row.area.isInside(context) || context.mouseY < row.area.y + ROW_HEADER_HEIGHT)
            {
                continue;
            }

            int index = 0;
            int x = row.area.x;
            int y = row.area.y + ROW_HEADER_HEIGHT;

            for (ColorCell cell : row.cells)
            {
                if (this.analysis.selected.contains(cell.color.rgb))
                {
                    continue;
                }

                if (cell.area.y > context.mouseY || context.mouseY < cell.area.ey() && context.mouseX < cell.area.mx())
                {
                    return new Drop(row.row, index, Math.max(row.area.x, cell.area.x - 1), cell.area.y);
                }

                index++;
                x = MathUtils.clamp(cell.area.ex() - 1, row.area.x, Math.max(row.area.x, row.area.ex() - 2));
                y = cell.area.y;
            }

            return new Drop(row.row, index, x, y);
        }

        return null;
    }

    @Override
    protected IUIElement childrenMouseReleased(UIContext context)
    {
        if (this.pressed == null || context.mouseButton != 0)
        {
            return super.childrenMouseReleased(context);
        }

        boolean inside = this.area.isInside(context);

        this.apply(context);

        Drop drop = this.dragging && inside ? this.findDrop(context) : null;
        boolean select = !this.dragging && this.selectOnRelease && inside && this.pressed.contains(context);
        int rgb = this.pressed.color.rgb;

        this.unapply(context);
        this.cancelDrag();

        if (drop != null)
        {
            this.edit.accept(() -> this.analysis.moveSelection(drop.row, drop.index));
        }
        else if (select)
        {
            this.analysis.select(rgb, false, false);
            this.changed.run();
        }

        return this;
    }

    @Override
    public void render(UIContext context)
    {
        if (this.pressed != null && !this.dragging)
        {
            int dx = context.mouseX() - this.pressX;
            int dy = context.mouseY() - this.pressY;

            if (dx * dx + dy * dy >= 16)
            {
                this.dragging = true;

                if (!this.analysis.selected.contains(this.pressed.color.rgb))
                {
                    this.analysis.select(this.pressed.color.rgb, false, false);
                    this.changed.run();
                }
            }
        }

        super.render(context);

        if (this.dragging)
        {
            context.tooltip.set(context, null);
            context.requestCursor(BBSInput.HAND_CURSOR);
        }
    }

    @Override
    protected void postRender(UIContext context)
    {
        if (this.dragging && context.getViewport().isInside(context))
        {
            Drop drop = this.findDrop(context);

            if (drop != null)
            {
                context.batcher.box(drop.x, drop.y, drop.x + 2, drop.y + this.swatchSize, 0xff6ea8fe);
            }
        }
    }

    private class PaletteRow extends UIElement
    {
        private final Row row;
        private final List<ColorCell> cells = new ArrayList<>();
        private final UIElement swatches;

        private PaletteRow(Row row)
        {
            this.row = row;

            UIIcon sort = new UIIcon(Icons.FILTER, (UIIcon button) ->
            {
                UITextureColorPalette.this.edit.accept(() -> UITextureColorPalette.this.analysis.order.sort(row.colors));
            });
            UIIcon select = new UIIcon(Icons.OUTLINE, (UIIcon button) ->
            {
                UITextureColorPalette.this.analysis.selectRow(row);
                UITextureColorPalette.this.changed.run();
            });
            UIIcon remove = new UIIcon(Icons.REMOVE, (UIIcon button) ->
            {
                UITextureColorPalette.this.edit.accept(() -> UITextureColorPalette.this.analysis.deleteRow(row));
            });
            UIIcon info = new UIIcon(Icons.HELP, null);
            UILabel count = UI.label(UIKeys.TEXTURES_ANALYZER_COLORS.format(row.colors.size()), ROW_HEADER_HEIGHT).labelAnchor(0, 0.5F);

            sort.wh(20, ROW_HEADER_HEIGHT).tooltip(UIKeys.TEXTURES_ANALYZER_SORT_ROW);
            select.wh(20, ROW_HEADER_HEIGHT).tooltip(UIKeys.TEXTURES_ANALYZER_SELECT_ROW);
            remove.wh(20, ROW_HEADER_HEIGHT).tooltip(UIKeys.TEXTURES_ANALYZER_DELETE_ROW);
            remove.setEnabled(UITextureColorPalette.this.analysis.rows.size() > 1);
            info.wh(20, ROW_HEADER_HEIGHT).tooltip(new ColorAnalysisTooltip(row, null));

            UIElement header = UI.row(0, sort, select, remove, info, count);

            header.relative(this).w(1F).h(ROW_HEADER_HEIGHT);
            this.swatches = new UIElement();
            this.swatches.relative(this).y(ROW_HEADER_HEIGHT).w(1F);
            this.swatches.grid(0).width(UITextureColorPalette.this.swatchSize);
            this.add(header, this.swatches);

            for (Swatch color : row.colors)
            {
                ColorCell cell = new ColorCell(row, color);

                this.cells.add(cell);
                this.swatches.add(cell);
            }
        }

        @Override
        protected void afterResizeApplied()
        {
            this.swatches.h(UITextureColorPalette.this.swatchSize);
            this.swatches.grid(0).width(UITextureColorPalette.this.swatchSize);
        }

        @Override
        public void render(UIContext context)
        {
            this.area.render(context.batcher, BBSColors.a25());

            if (this.cells.isEmpty())
            {
                FontRenderer font = context.batcher.getFont();
                String empty = font.limitToWidth(UIKeys.TEXTURES_ANALYZER_EMPTY_ROW.get(), Math.max(0, this.area.w));

                context.batcher.text(empty, this.area.x, this.area.y + ROW_HEADER_HEIGHT + (UITextureColorPalette.this.swatchSize - font.getHeight()) / 2, Colors.LIGHTER_GRAY);
            }

            super.render(context);
        }
    }

    private class ColorCell extends UIElement
    {
        private final Swatch color;

        private ColorCell(Row row, Swatch color)
        {
            this.color = color;
            this.tooltip(new ColorAnalysisTooltip(row, color));
        }

        private boolean contains(UIContext context)
        {
            return context.mouseX >= this.area.x && context.mouseX < this.area.ex()
                && context.mouseY >= this.area.y && context.mouseY < this.area.ey();
        }

        @Override
        protected boolean subMouseClicked(UIContext context)
        {
            if (context.mouseButton == 0 && this.contains(context))
            {
                UITextureColorPalette.this.press(this, context);

                return true;
            }

            return super.subMouseClicked(context);
        }

        @Override
        public void render(UIContext context)
        {
            boolean selected = UITextureColorPalette.this.analysis.selected.contains(this.color.rgb);
            boolean dragging = UITextureColorPalette.this.dragging && selected;
            int color = Colors.setA(this.color.rgb, dragging ? 1F / 3F : 1F);

            this.area.render(context.batcher, color);

            if (selected)
            {
                context.batcher.outline(this.area.x, this.area.y, this.area.ex(), this.area.ey(), 0xff6ea8fe, 2);
            }

            if (this.contains(context))
            {
                context.requestCursor(BBSInput.HAND_CURSOR);
                context.tooltip.set(context, this);
            }

            super.render(context);
        }
    }

    private static class Drop
    {
        private final Row row;
        private final int index;
        private final int x;
        private final int y;

        private Drop(Row row, int index, int x, int y)
        {
            this.row = row;
            this.index = index;
            this.x = x;
            this.y = y;
        }
    }
}
