package mchorse.bbs_mod.ui.framework.elements.input.keyframes.graphs;

import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;

public class UIPointKeyframeGraph extends UIComponentKeyframeGraph
{
    public UIPointKeyframeGraph(UIKeyframes keyframes, UIKeyframeSheet sheet)
    {
        super(keyframes, sheet);
    }

    @Override
    protected int getComponentCount()
    {
        return 3;
    }

    @Override
    protected float getComponent(Object value, int axis)
    {
        Point point = (Point) value;

        if (axis == 0) return (float) point.x;
        if (axis == 1) return (float) point.y;

        return (float) point.z;
    }

    @Override
    protected void setComponent(Object value, int axis, float component)
    {
        Point point = (Point) value;

        if (axis == 0) point.x = component;
        else if (axis == 1) point.y = component;
        else point.z = component;
    }

    @Override
    protected void copyComponents(Object target, Object source)
    {
        if (source instanceof Point point)
        {
            ((Point) target).set(point);
        }
    }

    @Override
    protected Object createUniform(float value)
    {
        return new Point(value, value, value);
    }
}
