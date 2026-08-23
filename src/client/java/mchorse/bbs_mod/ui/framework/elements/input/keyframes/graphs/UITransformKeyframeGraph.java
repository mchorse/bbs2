package mchorse.bbs_mod.ui.framework.elements.input.keyframes.graphs;

import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.pose.Transform;

public class UITransformKeyframeGraph extends UIComponentKeyframeGraph
{
    private static final String[] LABELS = {"tx", "ty", "tz", "sx", "sy", "sz", "rx", "ry", "rz"};

    /** Index of the first rotation component (rx), the point where the values turn into angles. */
    private static final int ROTATION = 6;

    private static final double DEGREES_PER_RADIAN = 180D / Math.PI;

    public UITransformKeyframeGraph(UIKeyframes keyframes, UIKeyframeSheet sheet)
    {
        super(keyframes, sheet);
    }

    @Override
    protected int componentCount()
    {
        return Transform.COMPONENTS;
    }

    @Override
    protected int defaultComponent()
    {
        return ROTATION;
    }

    @Override
    protected String componentLabel(int index)
    {
        return LABELS[index];
    }

    @Override
    protected int componentColor(int index)
    {
        return switch (index % 3)
        {
            case 0 -> Colors.RED;
            case 1 -> Colors.GREEN;
            default -> Colors.BLUE;
        };
    }

    @Override
    protected float readComponent(Object value, int index)
    {
        return ((Transform) value).getComponent(index);
    }

    @Override
    protected void writeComponent(Object value, int index, float amount)
    {
        ((Transform) value).setComponent(index, amount);
    }

    /**
     * Rotation is stored in radians, which reads as noise on a graph (a quarter
     * turn is 1.57), so the three rotation components are plotted, labeled and
     * edited in degrees. Translation and scale are plotted as they are stored.
     */
    @Override
    protected double valueScale()
    {
        return this.getComponent() >= ROTATION ? DEGREES_PER_RADIAN : 1D;
    }
}
