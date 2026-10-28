package mchorse.bbs_mod.ui.dashboard.textures.tools;

import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.textures.UIPixelsEditor;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import org.joml.Vector2i;

/**
 * Brush footprint and settings shared by the brush, the eraser and the selection brush.
 */
public class TextureBrush
{
    public static final int MAX_SIZE = 1024;

    private static final double[] SAMPLE_OFFSETS = {0.25D, 0.75D};

    public final UITrackpad size;
    public final UITrackpad softness;
    public final UIElement sizeOption;
    public final UIElement softnessOption;
    public final UIIcon shapeToggle;
    public final UIIcon buildUpToggle;
    public final UIIcon mirrorToggle;

    private TextureStrokeShape shape = TextureStrokeShape.SQUARE;
    private boolean buildUp;
    private boolean mirror;

    public TextureBrush(TextureTools tools)
    {
        this.size = new UITrackpad((v) -> {});
        this.size.integer().limit(1, MAX_SIZE, true).setValue(1);
        this.softness = new UITrackpad((v) -> {});
        this.softness.integer().limit(0, 100, true).setValue(0);

        this.sizeOption = TextureToolOptions.createTrackpad(Icons.SCALE, UIKeys.TEXTURES_BRUSH_SIZE, this.size);
        this.softnessOption = TextureToolOptions.createTrackpad(Icons.FADING, UIKeys.TEXTURES_BRUSH_SOFTNESS, this.softness);

        this.shapeToggle = TextureToolOptions.createToggle(Icons.CIRCLE, UIKeys.TEXTURES_BRUSH_SHAPE_CIRCLE, () -> this.shape == TextureStrokeShape.CIRCLE, (b) ->
        {
            this.shape = this.shape == TextureStrokeShape.CIRCLE ? TextureStrokeShape.SQUARE : TextureStrokeShape.CIRCLE;
        });
        this.buildUpToggle = TextureToolOptions.createToggle(Icons.GALLERY, UIKeys.TEXTURES_BRUSH_ACCUMULATIVE, () -> this.buildUp, (b) -> this.buildUp = !this.buildUp);
        this.mirrorToggle = TextureToolOptions.createToggle(Icons.X, UIKeys.TEXTURES_MODEL_MIRROR, () -> this.mirror, (b) ->
        {
            tools.getPainter().finishModelStroke();
            this.mirror = !this.mirror;
        });
        this.mirrorToggle.keys().register(Keys.PIXEL_MIRROR, this.mirrorToggle::clickItself).strict().category(UIKeys.TEXTURES_KEYS_CATEGORY);
    }

    public int getSize()
    {
        return MathUtils.clamp((int) this.size.getValue(), 1, MAX_SIZE);
    }

    public void adjustSize(int delta)
    {
        this.size.setValue(MathUtils.clamp(this.getSize() + delta, 1, MAX_SIZE));
    }

    public float getSoftness()
    {
        return MathUtils.clamp((float) this.softness.getValue() / 100F, 0F, 1F);
    }

    public TextureStrokeShape getShape()
    {
        return this.shape;
    }

    public boolean isBuildUp()
    {
        return this.buildUp;
    }

    public boolean isMirror()
    {
        return this.mirror;
    }

    public void updateSizeTooltip(boolean modelView)
    {
        this.sizeOption.tooltip(modelView ? UIKeys.TEXTURES_MODEL_BRUSH_SIZE : UIKeys.TEXTURES_BRUSH_SIZE, Direction.BOTTOM);
    }

    public int getLeft()
    {
        return (this.getSize() - 1) / 2;
    }

    public int getRight()
    {
        return this.getSize() / 2;
    }

    public boolean isInside(int dx, int dy)
    {
        int left = this.getLeft();
        int right = this.getRight();

        return dx >= -left && dy >= -left && dx <= right && dy <= right && (this.shape != TextureStrokeShape.CIRCLE || this.isCircleCell(dx, dy, left));
    }

    public float getStrengthAt(int x, int y, int centerX, int centerY)
    {
        return this.getStrength(x - centerX, y - centerY);
    }

    public float getStrength(int dx, int dy)
    {
        int left = this.getLeft();
        int right = this.getRight();

        if (dx < -left || dy < -left || dx > right || dy > right)
        {
            return 0F;
        }

        int size = this.getSize();
        double center = (size - 1) / 2D;
        double radius = size / 2D;
        float softness = this.getSoftness();

        if (softness <= 0F)
        {
            return this.shape == TextureStrokeShape.CIRCLE && !this.isCircleCell(dx, dy, left) ? 0F : 1F;
        }

        if (this.shape == TextureStrokeShape.CIRCLE)
        {
            double strength = 0D;

            for (double sampleY : SAMPLE_OFFSETS)
            {
                for (double sampleX : SAMPLE_OFFSETS)
                {
                    double x = dx + left - center + sampleX - 0.5D;
                    double y = dy + left - center + sampleY - 0.5D;

                    strength += this.sampleStrength(x, y, radius, softness);
                }
            }

            return (float) (strength / (SAMPLE_OFFSETS.length * SAMPLE_OFFSETS.length));
        }

        return (float) this.sampleStrength(dx + left - center, dy + left - center, radius, softness);
    }

    private boolean isCircleCell(int dx, int dy, int left)
    {
        int size = this.getSize();
        double center = (size - 1) / 2D;
        double radius = size / 2D;
        double x = dx + left - center;
        double y = dy + left - center;

        return x * x + y * y <= radius * radius;
    }

    private double sampleStrength(double x, double y, double radius, float softness)
    {
        double distance = this.shape == TextureStrokeShape.CIRCLE
            ? Math.sqrt(x * x + y * y)
            : Math.max(Math.abs(x), Math.abs(y));

        if (distance >= radius)
        {
            return 0D;
        }

        double innerRadius = Math.max(0D, radius * (1D - softness));

        if (distance <= innerRadius)
        {
            return 1D;
        }

        double fade = Math.max(radius - innerRadius, 0.0001D);
        double t = MathUtils.clamp((distance - innerRadius) / fade, 0D, 1D);

        return this.normalizedGaussianFalloff(t);
    }

    private double normalizedGaussianFalloff(double value)
    {
        double t = MathUtils.clamp(value, 0D, 1D);
        double sigma = 0.42D;
        double edge = Math.exp(-1D / (2D * sigma * sigma));
        double current = Math.exp(-(t * t) / (2D * sigma * sigma));

        return MathUtils.clamp((current - edge) / (1D - edge), 0D, 1D);
    }

    public void renderOutline(UIPixelsEditor editor, UIContext context, Vector2i pixel)
    {
        int left = this.getLeft();
        int right = this.getRight();
        double minX = editor.toScreenX(pixel.x - left);
        double minY = editor.toScreenY(pixel.y - left);
        double maxX = editor.toScreenX(pixel.x + right + 1);
        double maxY = editor.toScreenY(pixel.y + right + 1);

        if (this.shape == TextureStrokeShape.SQUARE)
        {
            context.batcher.outline((int) Math.round(minX), (int) Math.round(minY), (int) Math.round(maxX), (int) Math.round(maxY), Colors.A50);

            return;
        }

        this.renderCircleOutline(context, minX, minY, maxX, maxY);
    }

    private void renderCircleOutline(UIContext context, double minX, double minY, double maxX, double maxY)
    {
        double cx = (minX + maxX) / 2D;
        double cy = (minY + maxY) / 2D;
        double rx = Math.abs(maxX - minX) / 2D;
        double ry = Math.abs(maxY - minY) / 2D;
        int segments = MathUtils.clamp((int) Math.ceil(Math.max(rx, ry) * 6D), 24, 256);

        int px = (int) Math.round(cx + rx);
        int py = (int) Math.round(cy);

        for (int i = 1; i <= segments; i++)
        {
            double angle = Math.PI * 2D * i / segments;
            int x = (int) Math.round(cx + Math.cos(angle) * rx);
            int y = (int) Math.round(cy + Math.sin(angle) * ry);

            this.renderPixelLine(context, px, py, x, y);

            px = x;
            py = y;
        }
    }

    private void renderPixelLine(UIContext context, int x0, int y0, int x1, int y1)
    {
        int dx = x1 - x0;
        int dy = y1 - y0;
        int steps = Math.max(Math.abs(dx), Math.abs(dy));

        if (steps <= 0)
        {
            context.batcher.box(x0, y0, x0 + 1, y0 + 1, Colors.A50);

            return;
        }

        for (int i = 0; i <= steps; i++)
        {
            int x = (int) Math.round(x0 + dx * (i / (double) steps));
            int y = (int) Math.round(y0 + dy * (i / (double) steps));

            context.batcher.box(x, y, x + 1, y + 1, Colors.A50);
        }
    }
}
