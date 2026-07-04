package mchorse.bbs_mod.ui.framework.elements.input.keyframes.graphs;

import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import org.joml.Vector3f;

public class UIVector3KeyframeGraph extends UIComponentKeyframeGraph
{
    public UIVector3KeyframeGraph(UIKeyframes keyframes, UIKeyframeSheet sheet)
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
        Vector3f v = (Vector3f) value;

        if (axis == 0) return v.x;
        if (axis == 1) return v.y;

        return v.z;
    }

    @Override
    protected void setComponent(Object value, int axis, float component)
    {
        Vector3f v = (Vector3f) value;

        if (axis == 0) v.x = component;
        else if (axis == 1) v.y = component;
        else v.z = component;
    }

    @Override
    protected void copyComponents(Object target, Object source)
    {
        if (source instanceof Vector3f v)
        {
            ((Vector3f) target).set(v);
        }
    }

    @Override
    protected Object createUniform(float value)
    {
        return new Vector3f(value, value, value);
    }
}
