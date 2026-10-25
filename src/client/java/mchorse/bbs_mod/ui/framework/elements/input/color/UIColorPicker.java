package mchorse.bbs_mod.ui.framework.elements.input.color;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.framework.elements.utils.EventPropagation;
import mchorse.bbs_mod.ui.framework.tooltips.LabelTooltip;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;
import org.joml.Matrix4f;
import mchorse.bbs_mod.graphics.window.BBSInput;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class UIColorPicker extends UIElement
{
    private static final int DRAG_HSV_PICKER = 1;
    private static final int DRAG_HUE = 2;
    private static final int DRAG_SATURATION = 3;
    private static final int DRAG_VALUE = 4;
    private static final int DRAG_HSV_ALPHA = 5;

    private static final int POPUP_PADDING = 5;
    private static final int INPUT_HEIGHT = 20;
    private static final int PREVIEW_SIZE = 20;
    private static final int HEADER_HEIGHT = 30;
    private static final int HSV_PICKER_SIZE = 165;
    private static final int HSV_SLIDER_WIDTH = 15;
    private static final int HSV_SLIDER_GAP = 8;
    private static final int HSV_PICKER_HEIGHT = 120;
    private static final int HSV_BLOCK_HEIGHT = HSV_PICKER_HEIGHT + POPUP_PADDING + HSV_SLIDER_WIDTH * 3;
    private static final int PALETTE_GAP = 15;

    public static final List<Color> recentColors = new ArrayList<>();

    public Color color = new Color();
    public Consumer<Integer> callback;

    public UITextbox input;
    public UITrackpad hueInput;
    public UITrackpad saturationInput;
    public UITrackpad valueInput;
    public UIColorPalette recent;
    public UIColorPalette favorite;

    public boolean editAlpha;

    public Area picker = new Area();
    public Area hue = new Area();
    public Area saturation = new Area();
    public Area value = new Area();
    public Area alpha = new Area();
    public Area preview = new Area();

    private int dragging = -1;
    private final Color hsv = new Color();
    private final Color tempColor = new Color();
    private final Color tempColor2 = new Color();
    private final LabelTooltip sliderTooltip = new LabelTooltip(IKey.EMPTY, Direction.RIGHT);

    public static void renderAlphaPreviewQuad(Batcher2D batcher, int x1, int y1, int x2, int y2, Color color)
    {
        Matrix4f matrix4f = batcher.getMatrix();
        BufferBuilder builder = batcher.beginColorBatch(PrimitiveTopology.TRIANGLES);

        builder.addVertex(matrix4f, x1, y1, 0F).setColor(color.r, color.g, color.b, 1);
        builder.addVertex(matrix4f, x1, y2, 0F).setColor(color.r, color.g, color.b, 1);
        builder.addVertex(matrix4f, x2, y1, 0F).setColor(color.r, color.g, color.b, 1);
        builder.addVertex(matrix4f, x2, y1, 0F).setColor(color.r, color.g, color.b, color.a);
        builder.addVertex(matrix4f, x1, y2, 0F).setColor(color.r, color.g, color.b, color.a);
        builder.addVertex(matrix4f, x2, y2, 0F).setColor(color.r, color.g, color.b, color.a);

        batcher.flushColorBatch(builder);
    }

    public UIColorPicker(Consumer<Integer> callback)
    {
        super();

        this.callback = callback;

        this.input = new UITextbox(7, this::applyColorFromHexInput)
        {
            @Override
            public void unfocus(UIContext context)
            {
                super.unfocus(context);

                UIColorPicker.this.syncHexInputAfterEdit();
            }
        };
        this.input.context((menu) -> menu.action(Icons.FAVORITE, UIKeys.COLOR_CONTEXT_FAVORITES_ADD, () -> this.addToFavorites(this.color)));

        this.hueInput = new UITrackpad((value) ->
        {
            this.hsv.r = value.floatValue() / 360F;
            this.syncColorFromHsv();
            this.notifyColorChanged();
        }).limit(0, 360).values(1D);
        this.hueInput.tooltip(() -> UIKeys.COLOR_TOOLTIP_HUE.format(Math.round(this.hsv.r * 360F)).get());

        this.saturationInput = new UITrackpad((value) ->
        {
            this.hsv.g = value.floatValue() / 100F;
            this.syncColorFromHsv();
            this.notifyColorChanged();
        }).limit(0, 100).values(1D);
        this.saturationInput.tooltip(() -> UIKeys.COLOR_TOOLTIP_SATURATION.format(Math.round(this.hsv.g * 100F)).get());

        this.valueInput = new UITrackpad((value) ->
        {
            this.hsv.b = value.floatValue() / 100F;
            this.syncColorFromHsv();
            this.notifyColorChanged();
        }).limit(0, 100).values(1D);
        this.valueInput.tooltip(() -> UIKeys.COLOR_TOOLTIP_VALUE.format(Math.round(this.hsv.b * 100F)).get());

        this.recent = new UIColorPalette((color) ->
        {
            this.setColor(color.getARGBColor());
            this.notifyColorChanged();
        }).colors(recentColors);

        this.recent.context((menu) ->
        {
            int index = this.recent.getIndex(this.getContext());

            if (this.recent.hasColor(index))
            {
                menu.action(Icons.FAVORITE, UIKeys.COLOR_CONTEXT_FAVORITES_ADD, () -> this.addToFavorites(this.recent.colors.get(index)));
            }
        });

        this.favorite = new UIColorPalette((color) ->
        {
            this.setColor(color.getARGBColor());
            this.notifyColorChanged();
        }).colors(BBSSettings.favoriteColors.getCurrentColors());

        this.favorite.context((menu) ->
        {
            int index = this.favorite.getIndex(this.getContext());

            if (this.favorite.hasColor(index))
            {
                menu.action(Icons.REMOVE, UIKeys.COLOR_CONTEXT_FAVORITES_REMOVE, () -> this.removeFromFavorites(index));
            }
        });

        this.eventPropagataion(EventPropagation.BLOCK_INSIDE).add(this.input, this.hueInput, this.saturationInput, this.valueInput, this.favorite, this.recent);
    }

    public UIColorPicker editAlpha()
    {
        this.editAlpha = true;
        this.input.textbox.setLength(9);

        return this;
    }

    public void updateField()
    {
        if (this.input.isFocused())
        {
            return;
        }

        this.syncHexInputAfterEdit();
    }

    private void syncHexInputAfterEdit()
    {
        this.input.setText(this.color.stringify(this.editAlpha));
    }

    private void applyColorFromHexInput(String string)
    {
        if (!this.isCompleteHexColorInput(string))
        {
            return;
        }

        this.setValue(Colors.parse(string));
        this.notifyColorChanged();
    }

    private boolean isCompleteHexColorInput(String raw)
    {
        if (raw == null)
        {
            return false;
        }

        String t = raw.trim();

        if (t.startsWith("#"))
        {
            t = t.substring(1);
        }

        return t.length() == 6 || t.length() == 8;
    }

    protected void callback()
    {
        if (this.callback != null)
        {
            this.callback.accept(this.editAlpha ? this.color.getARGBColor() : this.color.getRGBColor());
        }
    }

    public void setColor(int color)
    {
        this.setValue(color);
        this.updateField();
    }

    public void setValue(int color)
    {
        this.color.set(color, this.editAlpha);
        this.syncHsvFromColor();
    }

    public void setup(int x, int y)
    {
        this.xy(x, y);
    }

    private void notifyColorChanged()
    {
        this.updateField();
        this.callback();
    }

    private void syncHsvFromColor()
    {
        Colors.RGBtoHSV(this.hsv, this.color.r, this.color.g, this.color.b);
        this.hsv.a = this.color.a;
        this.syncHsvInputs();
    }

    private void syncColorFromHsv()
    {
        Colors.HSVtoRGB(this.color, this.hsv.r, this.hsv.g, this.hsv.b);
        this.color.a = this.hsv.a;
        this.syncHsvInputs();
    }

    private void syncHsvInputs()
    {
        this.hueInput.setValue(this.hsv.r * 360D);
        this.saturationInput.setValue(this.hsv.g * 100D);
        this.valueInput.setValue(this.hsv.b * 100D);
    }

    /* Managing recent and favorite colors */

    private void addToRecent()
    {
        if (!recentColors.contains(this.color))
        {
            recentColors.add(this.color.copy());
        }
    }

    private void addToFavorites(Color color)
    {
        BBSSettings.favoriteColors.addColor(color);
        this.resize();
    }

    private void removeFromFavorites(int index)
    {
        BBSSettings.favoriteColors.remove(index);
        this.resize();
    }

    private void closePicker()
    {
        this.removeFromParent();
        this.addToRecent();
    }

    /* GuiElement overrides */

    @Override
    public void resize()
    {
        PickerLayout layout = this.createLayout();

        this.w(layout.width);
        this.h(layout.height);

        if (this.resizer != null)
        {
            this.resizer.apply(this.area);
        }

        this.afterResizeApplied();
        this.applyLayout(layout);

        this.input.resize();
        this.hueInput.resize();
        this.saturationInput.resize();
        this.valueInput.resize();
        this.favorite.resize();
        this.recent.resize();

        if (this.resizer != null)
        {
            this.resizer.postApply(this.area);
        }
    }

    private PickerLayout createLayout()
    {
        PickerLayout layout = new PickerLayout();

        layout.width = this.getHsvWidth();
        layout.paletteWidth = layout.width - POPUP_PADDING * 2;
        layout.favoriteHeight = this.favorite.colors.isEmpty() ? 0 : this.favorite.getHeight(layout.paletteWidth);
        layout.recentHeight = this.recent.colors.isEmpty() ? 0 : this.recent.getHeight(layout.paletteWidth);
        layout.contentY = HEADER_HEIGHT;
        layout.inputY = layout.contentY + HSV_BLOCK_HEIGHT + POPUP_PADDING;
        layout.height = layout.inputY + UIConstants.CONTROL_HEIGHT;

        if (layout.favoriteHeight > 0)
        {
            layout.favoriteY = layout.height + PALETTE_GAP;
            layout.height = layout.favoriteY + layout.favoriteHeight;
        }

        if (layout.recentHeight > 0)
        {
            layout.recentY = layout.height + PALETTE_GAP;
            layout.height = layout.recentY + layout.recentHeight;
        }

        layout.height += POPUP_PADDING;

        return layout;
    }

    private void applyLayout(PickerLayout layout)
    {
        int contentX = this.area.x + POPUP_PADDING;
        int contentY = this.area.y + layout.contentY;
        int previewX = this.area.ex() - POPUP_PADDING - PREVIEW_SIZE;

        this.preview.set(previewX, this.area.y + POPUP_PADDING, PREVIEW_SIZE, PREVIEW_SIZE);
        this.input.set(contentX, this.area.y + POPUP_PADDING, layout.paletteWidth - PREVIEW_SIZE - POPUP_PADDING, INPUT_HEIGHT);
        this.layoutHsv(contentX, contentY);

        int inputY = this.area.y + layout.inputY;
        int inputWidth = (layout.paletteWidth - POPUP_PADDING * 2) / 3;

        this.hueInput.set(contentX, inputY, inputWidth, UIConstants.CONTROL_HEIGHT);
        this.saturationInput.set(contentX + inputWidth + POPUP_PADDING, inputY, inputWidth, UIConstants.CONTROL_HEIGHT);
        this.valueInput.set(contentX + (inputWidth + POPUP_PADDING) * 2, inputY, layout.paletteWidth - (inputWidth + POPUP_PADDING) * 2, UIConstants.CONTROL_HEIGHT);

        this.favorite.set(contentX, this.area.y + layout.favoriteY, layout.paletteWidth, layout.favoriteHeight);
        this.recent.set(contentX, this.area.y + layout.recentY, layout.paletteWidth, layout.recentHeight);
    }

    private void layoutHsv(int x, int y)
    {
        int width = this.getHsvPickerWidth();

        this.picker.set(x, y, width, HSV_PICKER_HEIGHT);
        this.hue.set(x, this.picker.ey() + POPUP_PADDING, width, HSV_SLIDER_WIDTH);
        this.saturation.set(x, this.hue.ey(), width, HSV_SLIDER_WIDTH);
        this.value.set(x, this.saturation.ey(), width, HSV_SLIDER_WIDTH);

        if (this.editAlpha)
        {
            this.alpha.set(this.picker.ex() + POPUP_PADDING, y, PREVIEW_SIZE, HSV_BLOCK_HEIGHT);
        }
        else
        {
            this.alpha.set(0, 0, 0, 0);
        }
    }

    private int getHsvWidth()
    {
        return POPUP_PADDING * 2 + this.getHsvPaletteWidth();
    }

    private int getHsvPaletteWidth()
    {
        int cell = this.recent.cellSize;
        int min = HSV_PICKER_SIZE + HSV_SLIDER_GAP + this.getHsvSliderStripWidth();
        int extra = min % cell;

        return extra == 0 ? min : min + cell - extra;
    }

    private int getHsvPickerWidth()
    {
        return this.getHsvPaletteWidth() - (this.editAlpha ? POPUP_PADDING + PREVIEW_SIZE : 0);
    }

    private int getHsvSliderStripWidth()
    {
        return (this.editAlpha ? 4 : 3) * HSV_SLIDER_WIDTH;
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (this.beginDragging(context))
        {
            return true;
        }

        if (!this.area.isInside(context))
        {
            this.closePicker();
        }

        return super.subMouseClicked(context);
    }

    @Override
    public boolean subMouseReleased(UIContext context)
    {
        this.dragging = -1;

        return super.subMouseReleased(context);
    }

    @Override
    protected boolean subKeyPressed(UIContext context)
    {
        if (context.isPressed(BBSInput.KEY_ESCAPE))
        {
            this.closePicker();

            return true;
        }

        return super.subKeyPressed(context);
    }

    @Override
    public void render(UIContext context)
    {
        this.handleDragging(context);

        context.batcher.dropShadow(this.area.x, this.area.y, this.area.ex(), this.area.ey(), 10, BBSColors.panelShadowOpaqueColor(), BBSColors.panelShadowTransparentColor());

        this.area.render(context.batcher, BBSColors.a75());
        this.renderRect(context.batcher, this.preview.x, this.preview.y, this.preview.ex(), this.preview.ey());
        context.batcher.outline(this.preview.x, this.preview.y, this.preview.ex(), this.preview.ey(), Colors.A25);
        this.renderHsv(context);
        this.renderPaletteLabels(context);

        super.render(context);
        this.updateSliderTooltip(context);
    }

    private boolean beginDragging(UIContext context)
    {
        if (this.picker.isInside(context))
        {
            this.dragging = DRAG_HSV_PICKER;

            return true;
        }

        if (this.hue.isInside(context))
        {
            this.dragging = DRAG_HUE;

            return true;
        }

        if (this.saturation.isInside(context))
        {
            this.dragging = DRAG_SATURATION;

            return true;
        }

        if (this.value.isInside(context))
        {
            this.dragging = DRAG_VALUE;

            return true;
        }

        if (this.editAlpha && this.alpha.isInside(context))
        {
            this.dragging = DRAG_HSV_ALPHA;

            return true;
        }

        return false;
    }

    private void handleDragging(UIContext context)
    {
        if (this.dragging < 0)
        {
            return;
        }

        this.handleHsvDragging(context);
    }

    private void handleHsvDragging(UIContext context)
    {
        if (this.dragging == DRAG_HSV_PICKER)
        {
            this.hsv.g = MathUtils.clamp((context.mouseX - this.picker.x) / (float) this.picker.w, 0F, 1F);
            this.hsv.b = 1F - MathUtils.clamp((context.mouseY - this.picker.y) / (float) this.picker.h, 0F, 1F);
        }
        else if (this.dragging == DRAG_HUE)
        {
            this.hsv.r = this.horizontalFactor(context, this.hue);
        }
        else if (this.dragging == DRAG_SATURATION)
        {
            this.hsv.g = this.horizontalFactor(context, this.saturation);
        }
        else if (this.dragging == DRAG_VALUE)
        {
            this.hsv.b = this.horizontalFactor(context, this.value);
        }
        else if (this.dragging == DRAG_HSV_ALPHA && this.editAlpha)
        {
            this.hsv.a = 1F - this.verticalFactor(context, this.alpha);
        }

        this.syncColorFromHsv();
        this.notifyColorChanged();
    }

    private void renderHsv(UIContext context)
    {
        this.renderHsvSquare(context.batcher);
        this.renderHueSlider(context.batcher);
        this.renderSaturationSlider(context.batcher);
        this.renderValueSlider(context.batcher);

        if (this.editAlpha)
        {
            this.renderAlphaSlider(context.batcher);
        }

        context.batcher.outline(this.picker.x, this.picker.y, this.picker.ex(), this.picker.ey(), Colors.A25);
        context.batcher.outline(this.hue.x, this.hue.y, this.value.ex(), this.value.ey(), Colors.A25);

        this.renderSquareMarker(context.batcher, this.picker.x + (int) ((this.picker.w - 1) * this.hsv.g), this.picker.y + (int) ((this.picker.h - 1) * (1F - this.hsv.b)));
        this.renderMarker(context.batcher, this.sliderMarkerX(this.hue, this.hsv.r), this.hue.my());
        this.renderMarker(context.batcher, this.sliderMarkerX(this.saturation, this.hsv.g), this.saturation.my());
        this.renderMarker(context.batcher, this.sliderMarkerX(this.value, this.hsv.b), this.value.my());

        if (this.editAlpha)
        {
            context.batcher.outline(this.alpha.x, this.alpha.y, this.alpha.ex(), this.alpha.ey(), Colors.A25);
            this.renderMarker(context.batcher, this.alpha.mx(), this.sliderMarkerY(this.alpha, 1F - this.hsv.a));
        }
    }

    private void renderPaletteLabels(UIContext context)
    {
        if (!this.favorite.colors.isEmpty())
        {
            context.batcher.text(UIKeys.COLOR_FAVORITE.get(), this.favorite.area.x, this.favorite.area.y - 10, Colors.GRAY);
        }

        if (!this.recent.colors.isEmpty())
        {
            context.batcher.text(UIKeys.COLOR_RECENT.get(), this.recent.area.x, this.recent.area.y - 10, Colors.GRAY);
        }
    }

    private void renderHsvSquare(Batcher2D batcher)
    {
        int hueColor = Colors.HSVtoRGB(this.tempColor, this.hsv.r, 1F, 1F).getARGBColor();

        batcher.gradientHBox(this.picker.x, this.picker.y, this.picker.ex(), this.picker.ey(), Colors.WHITE, hueColor);
        batcher.gradientVBox(this.picker.x, this.picker.y, this.picker.ex(), this.picker.ey(), 0x00000000, Colors.A100);
    }

    private void renderHueSlider(Batcher2D batcher)
    {
        for (int i = 0; i < 6; i++)
        {
            float a = i / 6F;
            float b = (i + 1) / 6F;
            int left = Colors.HSVtoRGB(this.tempColor, a, 1F, 1F).getARGBColor();
            int right = Colors.HSVtoRGB(this.tempColor2, b, 1F, 1F).getARGBColor();

            batcher.gradientHBox(this.hue.x + this.hue.w * a, this.hue.y, this.hue.x + this.hue.w * b, this.hue.ey(), left, right);
        }
    }

    private void renderSaturationSlider(Batcher2D batcher)
    {
        int left = Colors.HSVtoRGB(this.tempColor, this.hsv.r, 0F, 1F).getARGBColor();
        int right = Colors.HSVtoRGB(this.tempColor2, this.hsv.r, 1F, 1F).getARGBColor();

        batcher.gradientHBox(this.saturation.x, this.saturation.y, this.saturation.ex(), this.saturation.ey(), left, right);
    }

    private void renderValueSlider(Batcher2D batcher)
    {
        int left = Colors.HSVtoRGB(this.tempColor, this.hsv.r, this.hsv.g, 0F).getARGBColor();
        int right = Colors.HSVtoRGB(this.tempColor2, this.hsv.r, this.hsv.g, 1F).getARGBColor();

        batcher.gradientHBox(this.value.x, this.value.y, this.value.ex(), this.value.ey(), left, right);
    }

    private void renderAlphaSlider(Batcher2D batcher)
    {
        int opaque = Colors.HSVtoRGB(this.tempColor, this.hsv.r, this.hsv.g, this.hsv.b).getARGBColor();

        this.tempColor2.copy(this.tempColor).a = 0F;

        batcher.iconArea(Icons.CHECKBOARD, this.alpha.x, this.alpha.y, this.alpha.w, this.alpha.h);
        batcher.gradientVBox(this.alpha.x, this.alpha.y, this.alpha.ex(), this.alpha.ey(), opaque, this.tempColor2.getARGBColor());
    }

    public void renderRect(Batcher2D batcher, int x1, int y1, int x2, int y2)
    {
        if (this.editAlpha)
        {
            batcher.iconArea(Icons.CHECKBOARD, x1, y1, x2 - x1, y2 - y1);
            renderAlphaPreviewQuad(batcher, x1, y1, x2, y2, this.color);
        }
        else
        {
            batcher.box(x1, y1, x2, y2, this.color.getARGBColor());
        }
    }

    private void renderMarker(Batcher2D batcher, int x, int y)
    {
        batcher.box(x - 4, y - 4, x + 4, y + 4, Colors.A100);
        batcher.box(x - 3, y - 3, x + 3, y + 3, Colors.WHITE);
        batcher.box(x - 2, y - 2, x + 2, y + 2, Colors.LIGHTEST_GRAY);
    }

    private void renderSquareMarker(Batcher2D batcher, int x, int y)
    {
        batcher.outlineCenter(x, y, 4, Colors.A100);
        batcher.outlineCenter(x, y, 3, Colors.WHITE);
    }

    private int sliderMarkerX(Area slider, float factor)
    {
        return slider.x + (int) ((slider.w - 1) * factor);
    }

    private int sliderMarkerY(Area slider, float factor)
    {
        return slider.y + (int) ((slider.h - 1) * factor);
    }

    private float horizontalFactor(UIContext context, Area slider)
    {
        return MathUtils.clamp((context.mouseX - slider.x) / (float) slider.w, 0F, 1F);
    }

    private float verticalFactor(UIContext context, Area slider)
    {
        return MathUtils.clamp((context.mouseY - slider.y) / (float) slider.h, 0F, 1F);
    }

    private void updateSliderTooltip(UIContext context)
    {
        Area slider = this.getDraggedHsvSlider();

        if (slider == null)
        {
            return;
        }

        this.sliderTooltip.label = this.getDraggedSliderLabel();
        context.tooltip.set(context, this);
        context.tooltip.area.set(context.globalX(slider.x), context.globalY(slider.y), slider.w, slider.h);
    }

    private Area getDraggedHsvSlider()
    {
        if (this.dragging == DRAG_HUE)
        {
            return this.hue;
        }

        if (this.dragging == DRAG_SATURATION)
        {
            return this.saturation;
        }

        if (this.dragging == DRAG_VALUE)
        {
            return this.value;
        }

        if (this.dragging == DRAG_HSV_ALPHA)
        {
            return this.alpha;
        }

        return null;
    }

    private IKey getDraggedSliderLabel()
    {
        if (this.dragging == DRAG_HUE)
        {
            return UIKeys.COLOR_TOOLTIP_HUE.format(Math.round(this.hsv.r * 360F));
        }

        if (this.dragging == DRAG_SATURATION)
        {
            return UIKeys.COLOR_TOOLTIP_SATURATION.format(Math.round(this.hsv.g * 100F));
        }

        if (this.dragging == DRAG_VALUE)
        {
            return UIKeys.COLOR_TOOLTIP_VALUE.format(Math.round(this.hsv.b * 100F));
        }

        if (this.dragging == DRAG_HSV_ALPHA)
        {
            return UIKeys.COLOR_TOOLTIP_ALPHA.format(Math.round(this.hsv.a * 100F));
        }

        return IKey.EMPTY;
    }

    @Override
    public void renderTooltip(UIContext context, Area area)
    {
        if (this.getDraggedHsvSlider() != null)
        {
            this.sliderTooltip.renderTooltip(context);

            return;
        }

        super.renderTooltip(context, area);
    }

    private static class PickerLayout
    {
        public int width;
        public int height;
        public int paletteWidth;
        public int contentY;
        public int inputY;
        public int favoriteY;
        public int recentY;
        public int recentHeight;
        public int favoriteHeight;
    }
}
