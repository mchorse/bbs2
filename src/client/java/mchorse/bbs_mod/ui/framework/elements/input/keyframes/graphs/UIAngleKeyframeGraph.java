package mchorse.bbs_mod.ui.framework.elements.input.keyframes.graphs;

import mchorse.bbs_mod.camera.data.Angle;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;

public class UIAngleKeyframeGraph extends UIComponentKeyframeGraph
{
    public UIAngleKeyframeGraph(UIKeyframes keyframes, UIKeyframeSheet sheet)
    {
        super(keyframes, sheet);
    }

    @Override
    protected int getComponentCount()
    {
        return 4;
    }

    @Override
    protected float getComponent(Object value, int axis)
    {
        Angle angle = (Angle) value;

        if (axis == 0) return angle.yaw;
        if (axis == 1) return angle.pitch;
        if (axis == 2) return angle.roll;

        return angle.fov;
    }

    @Override
    protected void setComponent(Object value, int axis, float component)
    {
        Angle angle = (Angle) value;

        if (axis == 0) angle.yaw = component;
        else if (axis == 1) angle.pitch = component;
        else if (axis == 2) angle.roll = component;
        else angle.fov = component;
    }

    @Override
    protected void copyComponents(Object target, Object source)
    {
        if (source instanceof Angle angle)
        {
            ((Angle) target).set(angle);
        }
    }

    @Override
    protected Object createUniform(float value)
    {
        return new Angle(value, value, value, value);
    }
}
