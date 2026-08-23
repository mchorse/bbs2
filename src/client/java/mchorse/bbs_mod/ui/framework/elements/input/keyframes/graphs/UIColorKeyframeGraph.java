package mchorse.bbs_mod.ui.framework.elements.input.keyframes.graphs;

import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;

public class UIColorKeyframeGraph extends UIComponentKeyframeGraph
{
    private static final String[] LABELS = {"r", "g", "b", "a"};

    public UIColorKeyframeGraph(UIKeyframes keyframes, UIKeyframeSheet sheet)
    {
        super(keyframes, sheet);
    }

    @Override
    protected int componentCount()
    {
        return Color.COMPONENTS;
    }

    @Override
    protected int defaultComponent()
    {
        return 0;
    }

    @Override
    protected String componentLabel(int index)
    {
        return LABELS[index];
    }

    @Override
    protected int componentColor(int index)
    {
        return switch (index)
        {
            case 0 -> Colors.RED;
            case 1 -> Colors.GREEN;
            case 2 -> Colors.BLUE;
            default -> Colors.WHITE;
        };
    }

    @Override
    protected float readComponent(Object value, int index)
    {
        return ((Color) value).getComponent(index);
    }

    @Override
    protected void writeComponent(Object value, int index, float amount)
    {
        ((Color) value).setComponent(index, amount);
    }

    @Override
    protected double emptyMinY()
    {
        return 0D;
    }

    @Override
    protected double emptyMaxY()
    {
        return 1D;
    }
}
