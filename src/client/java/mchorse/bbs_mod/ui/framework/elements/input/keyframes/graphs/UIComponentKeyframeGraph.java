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

import java.util.List;

/**
 * Curve editor for a compound value: a switch bar picks which component the
 * graph plots and edits. Only that component takes the mouse; the rest of the
 * value is seeded from interpolation so the other curves do not jump.
 */
public abstract class UIComponentKeyframeGraph extends UIKeyframeGraph
{
    private static final int SWITCH_WIDTH = 20;
    private static final int SWITCH_HEIGHT = 20;

    private final Area switchArea = new Area();
    private final Area barArea = new Area();

    private int component;

    public UIComponentKeyframeGraph(UIKeyframes keyframes, UIKeyframeSheet sheet)
    {
        super(keyframes, sheet);

        this.component = MathUtils.clamp(this.defaultComponent(), 0, this.componentCount() - 1);
    }

    protected abstract int componentCount();

    protected abstract int defaultComponent();

    protected abstract String componentLabel(int index);

    protected abstract int componentColor(int index);

    protected abstract float readComponent(Object value, int index);

    protected abstract void writeComponent(Object value, int index, float amount);

    protected double emptyMinY()
    {
        return -10D;
    }

    protected double emptyMaxY()
    {
        return 10D;
    }

    public int getComponent()
    {
        return this.component;
    }

    public void setComponent(int component)
    {
        this.component = MathUtils.clamp(component, 0, this.componentCount() - 1);

        this.fitViewY();
    }

    @Override
    protected double valueY(Object value)
    {
        return this.readComponent(value, this.component) * this.valueScale();
    }

    @Override
    protected Object valueFromY(double y)
    {
        return y / this.valueScale();
    }

    @Override
    protected int handleAxis()
    {
        return this.component;
    }

    @Override
    protected int graphColor()
    {
        return this.componentColor(this.component);
    }

    @Override
    public void copyView(UIKeyframeGraph graph)
    {
        super.copyView(graph);

        if (graph.getClass() == this.getClass() && graph instanceof UIComponentKeyframeGraph other)
        {
            this.component = other.component;
        }
    }

    @Override
    public void resetViewY(UIKeyframeSheet current)
    {
        this.fitViewY();
    }

    public void fitViewY()
    {
        this.yAxis.set(0, 2);

        List<Keyframe> list = this.sheet.channel.getKeyframes();
        double minY = this.emptyMinY();
        double maxY = this.emptyMaxY();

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

            int from = first < 0 ? 0 : Math.max(0, first - 1);
            int to = first < 0 ? list.size() - 1 : Math.min(list.size() - 1, last + 1);

            minY = Double.POSITIVE_INFINITY;
            maxY = Double.NEGATIVE_INFINITY;

            for (int i = from; i <= to; i++)
            {
                double value = this.valueY(list.get(i).getValue());

                minY = Math.min(minY, value);
                maxY = Math.max(maxY, value);
            }

            double[] range = this.loopedYRange();

            if (range != null)
            {
                minY = Math.min(minY, range[0]);
                maxY = Math.max(maxY, range[1]);
            }
        }

        if (Math.abs(maxY - minY) < 0.01F)
        {
            this.yAxis.setShift((minY + maxY) / 2D);
            this.yAxis.anchor(0.5F);
        }
        else
        {
            this.yAxis.viewOffset(minY, maxY, this.keyframes.area.h, 30);
        }
    }

    @Override
    public Keyframe addKeyframe(int mouseX, int mouseY)
    {
        float tick = (float) this.keyframes.fromGraphX(mouseX);

        if (!Window.isShiftPressed())
        {
            tick = Math.round(tick);
        }

        IKeyframeFactory factory = this.sheet.channel.getFactory();
        KeyframeSegment segment = this.sheet.channel.findSegment(tick);
        Object value;

        if (segment != null)
        {
            Object sampled = this.sheet.channel.interpolate(tick);

            value = factory.copy(sampled == null ? segment.createInterpolated() : sampled);
        }
        else if (this.sheet.property != null)
        {
            value = factory.copy(this.sheet.property.get());
        }
        else if (this.sheet.seed != null)
        {
            value = factory.copy(this.sheet.seed.get());
        }
        else
        {
            value = factory.createEmpty();
        }

        this.writeComponent(value, this.component, (float) (this.fromGraphY(mouseY) / this.valueScale()));

        Keyframe keyframe = this.addKeyframe(this.sheet, tick, value);

        if (keyframe != null && segment != null)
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

        IKeyframeFactory factory = selected.getFactory();
        float delta = number.floatValue() - this.readComponent(selected.getValue(), this.component);

        for (UIKeyframeSheet sheet : this.getSheets())
        {
            if (sheet.channel.getFactory() != factory)
            {
                continue;
            }

            for (Keyframe keyframe : sheet.selection.getSelected())
            {
                Object next = factory.copy(keyframe.getValue());

                this.writeComponent(next, this.component, this.readComponent(next, this.component) + delta);
                keyframe.setValue(next, unmergeable);
            }
        }
    }

    private Area getSwitchArea(int index)
    {
        Area area = this.keyframes.graphArea;

        this.switchArea.set(area.x + index * SWITCH_WIDTH, area.y, SWITCH_WIDTH, SWITCH_HEIGHT);

        return this.switchArea;
    }

    private Area getBarArea()
    {
        Area area = this.keyframes.graphArea;

        this.barArea.set(area.x, area.y, this.componentCount() * SWITCH_WIDTH, SWITCH_HEIGHT);

        return this.barArea;
    }

    @Override
    public boolean mouseClicked(UIContext context)
    {
        if (this.getBarArea().isInside(context))
        {
            /* The bar swallows every press so none of them reaches the graph
             * underneath. Only the component cells do anything. */
            if (context.mouseButton == 0)
            {
                for (int i = 0; i < this.componentCount(); i++)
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

        context.batcher.gradientVBox(bar.x, bar.y, bar.ex(), bar.ey(), Colors.setA(BBSColors.a0(), 0.75F), Colors.setA(BBSColors.a0(), 0F));

        for (int i = 0; i < this.componentCount(); i++)
        {
            Area area = this.getSwitchArea(i);
            boolean selected = i == this.component;

            if (selected)
            {
                UIIcon.renderHighlight(context.batcher, area, Direction.TOP, this.componentColor(i));
            }

            String label = this.componentLabel(i);
            int color = selected || area.isInside(context) ? Colors.WHITE : Colors.setA(Colors.WHITE, 0.6F);

            context.batcher.textShadow(label, area.mx(font.getWidth(label)), area.my() - font.getHeight() / 2, color);
        }
    }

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

        this.component = MathUtils.clamp(extra.getInt("component", this.component), 0, this.componentCount() - 1);
    }
}
