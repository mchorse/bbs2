package mchorse.bbs_mod.ui.dashboard.textures.tools;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.textures.UIPixelsEditor;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.keys.KeyCombo;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.interps.Lerps;
import org.joml.Vector2i;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Paints an HSV ramp from the primary to the secondary color along a dragged line.
 */
public class GradientTool implements ITextureTool
{
    public final UITrackpad variance;
    public final UITrackpad distribution;

    private final TextureTools tools;
    private final UIElement varianceOption;
    private final UIElement distributionOption;
    private final Color from = new Color();
    private final Color to = new Color();
    private final Color color = new Color();
    private final Random random = new Random();

    private Vector2i start;
    private long seed;

    public GradientTool(TextureTools tools)
    {
        this.tools = tools;

        this.variance = new UITrackpad((v) -> {});
        this.variance.integer().limit(0, 100, true).setValue(0);
        this.varianceOption = TextureToolOptions.createTrackpad(Icons.SPRAY, UIKeys.TEXTURES_GRADIENT_VARIANCE, this.variance);
        this.distribution = new UITrackpad((v) -> {});
        this.distribution.limit(-1, 1).values(0.05, 0.01, 0.2).setValue(0);
        this.distributionOption = TextureToolOptions.createTrackpad(Icons.CURVES, UIKeys.TEXTURES_GRADIENT_DISTRIBUTION, this.distribution);
    }

    @Override
    public Icon getIcon()
    {
        return Icons.PAINT_ROLLER;
    }

    @Override
    public IKey getLabel()
    {
        return UIKeys.TEXTURES_TOOLS_GRADIENT;
    }

    @Override
    public KeyCombo getKey()
    {
        return Keys.PIXEL_TOOL_GRADIENT;
    }

    @Override
    public void addOptions(TextureToolOptions options)
    {
        options.trackpad(this.varianceOption, this.distributionOption);
    }

    @Override
    public void begin(UIPixelsEditor editor, Vector2i pixel)
    {
        this.start = pixel;
        this.setup();
    }

    @Override
    public void end(UIPixelsEditor editor, Vector2i pixel)
    {
        if (this.start != null)
        {
            this.paint(editor, this.start, pixel);
            this.start = null;
        }
    }

    @Override
    public void renderPreview(UIPixelsEditor editor, UIContext context, Vector2i hover)
    {
        if (this.start == null)
        {
            return;
        }

        List<Vector2i> line = this.getLine(this.start, hover);
        int last = Math.max(line.size() - 1, 1);

        context.batcher.clip(editor.area, context);

        for (int i = 0; i < line.size(); i++)
        {
            Vector2i pixel = line.get(i);

            if (pixel.x < 0 || pixel.y < 0 || pixel.x >= editor.getWidth() || pixel.y >= editor.getHeight())
            {
                continue;
            }

            int x1 = (int) Math.round(editor.toScreenX(pixel.x));
            int y1 = (int) Math.round(editor.toScreenY(pixel.y));
            int x2 = (int) Math.round(editor.toScreenX(pixel.x + 1));
            int y2 = (int) Math.round(editor.toScreenY(pixel.y + 1));

            context.batcher.box(x1, y1, x2, y2, this.getColor(i, last).getARGBColor());
        }

        context.batcher.unclip(context);
    }

    private void setup()
    {
        Color primary = this.tools.getPrimaryColor();
        Color secondary = this.tools.getSecondaryColor();

        Colors.RGBtoHSV(this.from, primary.r, primary.g, primary.b);
        Colors.RGBtoHSV(this.to, secondary.r, secondary.g, secondary.b);

        /* Gray has no hue and black has no saturation either, so borrow them from
         * the other end, otherwise the ramp passes through unrelated colors */
        this.borrowUndefinedHSV(this.from, this.to);
        this.borrowUndefinedHSV(this.to, this.from);

        float hueDelta = this.to.r - this.from.r;

        if (hueDelta > 0.5F)
        {
            hueDelta -= 1F;
        }
        else if (hueDelta < -0.5F)
        {
            hueDelta += 1F;
        }

        this.to.r = this.from.r + hueDelta;
        this.seed = ThreadLocalRandom.current().nextLong();
    }

    private void borrowUndefinedHSV(Color target, Color source)
    {
        if (target.b <= 0F)
        {
            target.r = source.r;
            target.g = source.g;
        }
        else if (target.g <= 0F)
        {
            target.r = source.r;
        }
    }

    private Color getColor(int index, int last)
    {
        float t = this.distribute(index / (float) last);
        float h = Lerps.lerp(this.from.r, this.to.r, t);
        float s = Lerps.lerp(this.from.g, this.to.g, t);
        float v = Lerps.lerp(this.from.b, this.to.b, t);
        float variance = MathUtils.clamp((float) this.variance.getValue() / 100F, 0F, 1F) / 2F / last;

        if (variance > 0F && index > 0 && index < last)
        {
            /* Seeded per pixel index, so the preview matches the painted result */
            this.random.setSeed(this.seed + index * 0x9E3779B97F4A7C15L);

            h += this.randomShift(this.to.r - this.from.r, variance);
            s = MathUtils.clamp(s + this.randomShift(this.to.g - this.from.g, variance), 0F, 1F);
            v = MathUtils.clamp(v + this.randomShift(this.to.b - this.from.b, variance), 0F, 1F);
        }

        Colors.HSVtoRGB(this.color, h - (float) Math.floor(h), s, v);

        return this.color;
    }

    private float distribute(float t)
    {
        float distribution = MathUtils.clamp((float) this.distribution.getValue(), -1F, 1F);

        if (distribution == 0F)
        {
            return t;
        }

        float u = t * 2F - 1F;
        float curved = (float) Math.pow(Math.abs(u), Math.pow(4D, distribution));

        return (Math.signum(u) * curved + 1F) / 2F;
    }

    private float randomShift(float delta, float variance)
    {
        return (this.random.nextFloat() * 2F - 1F) * Math.abs(delta) * variance;
    }

    private List<Vector2i> getLine(Vector2i start, Vector2i end)
    {
        List<Vector2i> line = new ArrayList<>();
        int steps = Math.max(Math.abs(end.x - start.x), Math.abs(end.y - start.y));

        for (int i = 0; i <= steps; i++)
        {
            double t = steps == 0 ? 0D : i / (double) steps;

            line.add(new Vector2i((int) Math.round(Lerps.lerp(start.x, end.x, t)), (int) Math.round(Lerps.lerp(start.y, end.y, t))));
        }

        return line;
    }

    private void paint(UIPixelsEditor editor, Vector2i start, Vector2i end)
    {
        if (!editor.beginStroke(false))
        {
            return;
        }

        List<Vector2i> line = this.getLine(start, end);
        int last = Math.max(line.size() - 1, 1);

        for (int i = 0; i < line.size(); i++)
        {
            Vector2i pixel = line.get(i);

            editor.setStrokeColor(this.getColor(i, last));
            editor.paintPixel(pixel.x, pixel.y, 1F);
        }

        editor.finishStroke();
    }
}
