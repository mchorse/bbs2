package mchorse.bbs_mod.ui.framework.elements.input.keyframes.preview;

import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.tooltips.styles.TooltipStyle;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Registry of keyframe value preview renderers, keyed by keyframe factory, plus
 * the tooltip card they render into. Keyframe editors preview the hovered
 * keyframe's value through {@link #renderPreview(UIContext, Keyframe, Area)};
 * factories without a registered renderer simply show no preview.
 */
public class KeyframePreviewRenderers
{
    public static final Map<IKeyframeFactory, IKeyframePreviewRenderer> RENDERERS = new HashMap<>();

    /** Number format of the previews: up to 3 decimal places, trailing zeros trimmed, dot separator. */
    private static final DecimalFormat FORMAT = createFormat();

    private static DecimalFormat createFormat()
    {
        DecimalFormat format = new DecimalFormat("#.###");

        format.setRoundingMode(RoundingMode.HALF_EVEN);
        format.setGroupingUsed(false);
        format.setDecimalFormatSymbols(new DecimalFormatSymbols(Locale.ENGLISH));

        return format;
    }

    public static String formatNumber(double value)
    {
        return FORMAT.format(value);
    }

    public static boolean has(IKeyframeFactory factory)
    {
        return RENDERERS.containsKey(factory);
    }

    /**
     * Render the keyframe's value preview as a tooltip card anchored to the given
     * screen-space area (the keyframe's point). Placement mirrors the label
     * tooltips: above the anchor, flipped below it when that would overlap, and
     * clamped to the screen.
     */
    public static void renderPreview(UIContext context, Keyframe keyframe, Area anchor)
    {
        IKeyframePreviewRenderer renderer = RENDERERS.get(keyframe.getFactory());
        Object value = keyframe.getValue();

        if (renderer == null || value == null)
        {
            return;
        }

        int w = renderer.getWidth(context, value);
        int h = renderer.getHeight(context, value);

        if (w <= 0 || h <= 0)
        {
            return;
        }

        Direction direction = Direction.TOP;

        calculate(context, w, h, direction, anchor, Area.SHARED);

        if (Area.SHARED.intersects(anchor))
        {
            calculate(context, w, h, direction.opposite(), anchor, Area.SHARED);
        }

        TooltipStyle style = TooltipStyle.get();

        Area.SHARED.offset(3);
        style.renderBackground(context, Area.SHARED);
        Area.SHARED.offset(-3);

        renderer.render(context, value, Area.SHARED.x, Area.SHARED.y);
    }

    private static void calculate(UIContext context, int w, int h, Direction dir, Area anchor, Area target)
    {
        int x = anchor.x(dir.anchorX) - (int) (w * (1 - dir.anchorX)) + 6 * dir.factorX;
        int y = anchor.y(dir.anchorY) - (int) (h * (1 - dir.anchorY)) + 6 * dir.factorY;

        x = MathUtils.clamp(x, 3, context.menu.width - w - 3);
        y = MathUtils.clamp(y, 3, context.menu.height - h - 3);

        target.set(x, y, w, h);
    }

    static
    {
        TransformKeyframePreviewRenderer transform = new TransformKeyframePreviewRenderer();

        RENDERERS.put(KeyframeFactories.COLOR, new ColorKeyframePreviewRenderer());
        RENDERERS.put(KeyframeFactories.TRANSFORM, transform);
        RENDERERS.put(KeyframeFactories.POSE_TRANSFORM, transform);
        RENDERERS.put(KeyframeFactories.ANCHOR, new AnchorKeyframePreviewRenderer());
        RENDERERS.put(KeyframeFactories.BOOLEAN, new BooleanKeyframePreviewRenderer());
        RENDERERS.put(KeyframeFactories.STRING, new StringKeyframePreviewRenderer());
        RENDERERS.put(KeyframeFactories.FLOAT, new NumberKeyframePreviewRenderer("F"));
        RENDERERS.put(KeyframeFactories.DOUBLE, new NumberKeyframePreviewRenderer("D"));
        RENDERERS.put(KeyframeFactories.INTEGER, new NumberKeyframePreviewRenderer(""));
        RENDERERS.put(KeyframeFactories.LONG, new NumberKeyframePreviewRenderer("L"));
        RENDERERS.put(KeyframeFactories.LINK, new LinkKeyframePreviewRenderer());
        RENDERERS.put(KeyframeFactories.BLOCK_STATE, new BlockStateKeyframePreviewRenderer());
        RENDERERS.put(KeyframeFactories.ITEM_STACK, new ItemStackKeyframePreviewRenderer());
        RENDERERS.put(KeyframeFactories.PARTICLE_SETTINGS, new ParticleSettingsKeyframePreviewRenderer());
    }
}
