package mchorse.bbs_mod.ui.framework.elements.input.keyframes.graphs;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.Scale;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeSegment;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;
import mchorse.bbs_mod.utils.pose.Transform;

import java.util.List;

/**
 * Graph view for transform keyframe channels (the transform and pose transform
 * factories): the keyframes hold nine scalar components (translate, scale and
 * rotate x/y/z), and one of them is plotted and edited at a time, picked
 * through a switch strip at the top of the editor. Everything else — dragging,
 * per-component bezier handles, Ctrl+click keyframe creation — comes from the
 * base graph through its value and handle-axis hooks; a created keyframe takes
 * the mouse's value only for the current component while the other eight
 * interpolate at the inserted tick.
 */
public class UITransformKeyframeGraph extends UIKeyframeGraph
{
    private static final String[] LABELS = {"tx", "ty", "tz", "sx", "sy", "sz", "rx", "ry", "rz"};

    /** Index of the first rotation component (rx), the point where the values turn into angles. */
    private static final int ROTATION = 6;

    private static final double DEGREES_PER_RADIAN = 180D / Math.PI;

    private static final int SWITCH_WIDTH = 20;
    private static final int SWITCH_HEIGHT = 20;

    private final Area switchArea = new Area();
    private final Area barArea = new Area();

    /* Rotation X (6), the most posed component, is the default */
    private int component = 6;

    public UITransformKeyframeGraph(UIKeyframes keyframes, UIKeyframeSheet sheet)
    {
        super(keyframes, sheet);
    }

    public int getComponent()
    {
        return this.component;
    }

    public void setComponent(int component)
    {
        this.component = MathUtils.clamp(component, 0, Transform.COMPONENTS - 1);

        this.fitViewY();
    }

    private float getComponent(Object value)
    {
        return ((Transform) value).getComponent(this.component);
    }

    /* Value/handle access hooks */

    @Override
    protected double valueY(Object value)
    {
        return this.getComponent(value) * this.valueScale();
    }

    @Override
    protected Object valueFromY(double y)
    {
        return y / this.valueScale();
    }

    /**
     * Rotation is stored in radians, which reads as noise on a graph (a quarter
     * turn is 1.57), so the three rotation components are plotted, labeled and
     * edited in degrees. Translation and scale are plotted as they are stored.
     */
    @Override
    protected double valueScale()
    {
        return this.component >= ROTATION ? DEGREES_PER_RADIAN : 1D;
    }

    @Override
    protected int handleAxis()
    {
        return this.component;
    }

    @Override
    protected int graphColor()
    {
        return this.getComponentColor(this.component);
    }

    /* View fitting */

    @Override
    public void copyView(UIKeyframeGraph graph)
    {
        super.copyView(graph);

        if (graph instanceof UITransformKeyframeGraph transform)
        {
            this.component = transform.component;
        }
    }

    @Override
    public void resetViewY(UIKeyframeSheet current)
    {
        this.fitViewY();
    }

    /**
     * Fit the vertical view to the current component's values, like the plain
     * graph's reset view, but only over the keyframes inside the visible tick
     * range — plus the first one's left neighbor and the last one's right
     * neighbor, which shape the visible curve too.
     */
    public void fitViewY()
    {
        this.yAxis.set(0, 2);

        List<Keyframe> list = this.sheet.channel.getKeyframes();
        double minY = -10;
        double maxY = 10;

        if (!list.isEmpty())
        {
            Scale xAxis = this.keyframes.getXAxis();
            double minTick = xAxis.getMinValue();
            double maxTick = xAxis.getMaxValue();
            int first = -1;
            int last = -1;

            for (int i = 0; i < list.size(); i++)
            {
                float tick = list.get(i).getTick();

                if (tick >= minTick && tick <= maxTick)
                {
                    if (first < 0)
                    {
                        first = i;
                    }

                    last = i;
                }
            }

            /* No keyframe on screen: fall back to fitting the whole channel */
            int from = first < 0 ? 0 : Math.max(0, first - 1);
            int to = first < 0 ? list.size() - 1 : Math.min(list.size() - 1, last + 1);

            minY = Double.POSITIVE_INFINITY;
            maxY = Double.NEGATIVE_INFINITY;

            for (int i = from; i <= to; i++)
            {
                /* The axis lives in plotted units, so fit it against those */
                double value = this.valueY(list.get(i).getValue());

                minY = Math.min(minY, value);
                maxY = Math.max(maxY, value);
            }
        }

        if (Math.abs(maxY - minY) < 0.01F)
        {
            /* Centerize */
            this.yAxis.setShift((minY + maxY) / 2D);
            this.yAxis.anchor(0.5F);
        }
        else
        {
            /* Spread apart vertically */
            this.yAxis.viewOffset(minY, maxY, this.keyframes.area.h, 30);
        }
    }

    /* Keyframe management */

    @Override
    public Keyframe addKeyframe(int mouseX, int mouseY)
    {
        float tick = (float) this.keyframes.fromGraphX(mouseX);

        if (!Window.isShiftPressed())
        {
            tick = Math.round(tick);
        }

        IKeyframeFactory factory = this.sheet.channel.getFactory();
        /* findSegment already returns a fully set-up segment */
        KeyframeSegment segment = this.sheet.channel.findSegment(tick);
        Transform value;

        if (segment != null)
        {
            value = (Transform) factory.copy(segment.createInterpolated());
        }
        else if (this.sheet.property != null)
        {
            value = (Transform) factory.copy(this.sheet.property.get());
        }
        else if (this.sheet.seed != null)
        {
            value = (Transform) this.sheet.seed.get();
        }
        else
        {
            value = (Transform) factory.createEmpty();
        }

        /* Only the current component takes the mouse's value; the other eight
         * keep the seeded (interpolated) values so the curves don't jump */
        value.setComponent(this.component, (float) (this.fromGraphY(mouseY) / this.valueScale()));

        Keyframe keyframe = this.addKeyframe(this.sheet, tick, value);

        if (segment != null)
        {
            keyframe.copyOverExtra(segment.a);
        }

        return keyframe;
    }

    @Override
    public void setValue(Object value, boolean unmergeable)
    {
        if (!(value instanceof Number number))
        {
            super.setValue(value, unmergeable);

            return;
        }

        Keyframe selected = this.getSelected();

        if (selected == null)
        {
            return;
        }

        /* The number is the drag's target for the anchor keyframe's component;
         * every selected keyframe shifts by the anchor's delta, the way the
         * numeric sheets apply value drags */
        IKeyframeFactory factory = selected.getFactory();
        float delta = number.floatValue() - this.getComponent(selected.getValue());

        for (UIKeyframeSheet sheet : this.getSheets())
        {
            if (sheet.channel.getFactory() != factory)
            {
                continue;
            }

            for (Keyframe keyframe : sheet.selection.getSelected())
            {
                Transform transform = (Transform) factory.copy(keyframe.getValue());

                transform.setComponent(this.component, transform.getComponent(this.component) + delta);
                keyframe.setValue(transform, unmergeable);
            }
        }
    }

    /* Component switches */

    private Area getSwitchArea(int index)
    {
        Area area = this.keyframes.graphArea;

        this.switchArea.set(area.x + index * SWITCH_WIDTH, area.y, SWITCH_WIDTH, SWITCH_HEIGHT);

        return this.switchArea;
    }

    /** The whole strip: its backdrop, and the zone that keeps presses off the graph. */
    private Area getBarArea()
    {
        Area area = this.keyframes.graphArea;

        this.barArea.set(area.x, area.y, Transform.COMPONENTS * SWITCH_WIDTH, SWITCH_HEIGHT);

        return this.barArea;
    }

    @Override
    public boolean mouseClicked(UIContext context)
    {
        if (this.getBarArea().isInside(context))
        {
            /* The bar is solid: it swallows every press so none of them reaches the
             * graph underneath (keyframe picking, Ctrl inserts, scrubbing, the context
             * menu). Inside it, only the component cells do anything. */
            if (context.mouseButton == 0)
            {
                for (int i = 0; i < Transform.COMPONENTS; i++)
                {
                    if (this.getSwitchArea(i).isInside(context))
                    {
                        this.setComponent(i);
                        UIUtils.playClick();

                        break;
                    }
                }
            }

            return true;
        }

        return super.mouseClicked(context);
    }

    @Override
    public void render(UIContext context)
    {
        super.render(context);

        this.renderSwitches(context);
    }

    private void renderSwitches(UIContext context)
    {
        FontRenderer font = context.batcher.getFont();
        Area bar = this.getBarArea();

        /* The ruler band's own backdrop, so the bar reads as a solid part of it rather
         * than as text floating over the curve, with the unselected components' A50
         * gradient over it — the selected one's highlight then paints over its cell */
        context.batcher.gradientVBox(bar.x, bar.y, bar.ex(), bar.ey(), Colors.setA(BBSColors.a0(), 0.75F), Colors.setA(BBSColors.a0(), 0F));

        for (int i = 0; i < Transform.COMPONENTS; i++)
        {
            Area area = this.getSwitchArea(i);
            boolean selected = i == this.component;

            if (selected)
            {
                UIIcon.renderHighlight(context.batcher, area, Direction.TOP, this.getComponentColor(i));
            }

            String label = LABELS[i];
            int color = selected || area.isInside(context) ? Colors.WHITE : Colors.setA(Colors.WHITE, 0.6F);

            context.batcher.textShadow(label, area.mx(font.getWidth(label)), area.my() - font.getHeight() / 2, color);
        }
    }

    private int getComponentColor(int component)
    {
        return switch (component % 3)
        {
            case 0 -> Colors.RED;
            case 1 -> Colors.GREEN;
            default -> Colors.BLUE;
        };
    }

    /* State recovery */

    @Override
    public void saveState(MapType extra)
    {
        super.saveState(extra);

        extra.putInt("component", this.component);
    }

    @Override
    public void restoreState(MapType extra)
    {
        super.restoreState(extra);

        /* States saved by another view have no component; keep the current one */
        this.component = MathUtils.clamp(extra.getInt("component", this.component), 0, Transform.COMPONENTS - 1);
    }
}
