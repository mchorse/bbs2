package mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories;

import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.utils.UIBezierHandles;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.Keyframe;

public class UIPointKeyframeFactory extends UIKeyframeFactory<Point>
{
    private UITrackpad x;
    private UITrackpad y;
    private UITrackpad z;
    private UIBezierHandles handlesX;
    private UIBezierHandles handlesY;
    private UIBezierHandles handlesZ;

    public UIPointKeyframeFactory(Keyframe<Point> keyframe, UIKeyframes editor)
    {
        super(keyframe, editor);

        Point value = keyframe.getValue();

        this.x = new UITrackpad((v) -> this.setValue(this.getValue()));
        this.x.block().onlyNumbers();
        this.x.tooltip(UIKeys.GENERAL_X);
        this.x.textbox.setColor(Colors.RED);
        this.x.setValue(value.x);
        this.y = new UITrackpad((v) -> this.setValue(this.getValue()));
        this.y.block().onlyNumbers();
        this.y.tooltip(UIKeys.GENERAL_Y);
        this.y.textbox.setColor(Colors.GREEN);
        this.y.setValue(value.y);
        this.z = new UITrackpad((v) -> this.setValue(this.getValue()));
        this.z.block().onlyNumbers();
        this.z.tooltip(UIKeys.GENERAL_Z);
        this.z.textbox.setColor(Colors.BLUE);
        this.z.setValue(value.z);
        this.handlesX = new UIBezierHandles(keyframe, 0);
        this.handlesY = new UIBezierHandles(keyframe, 1);
        this.handlesZ = new UIBezierHandles(keyframe, 2);

        this.scroll.add(UI.row(this.x, this.y), this.z, this.handlesX.createColumn(), this.handlesY.createColumn(), this.handlesZ.createColumn());
    }

    @Override
    public void update()
    {
        super.update();

        Point value = this.keyframe.getValue();

        this.x.setValue(value.x);
        this.y.setValue(value.y);
        this.z.setValue(value.z);
        this.handlesX.update();
        this.handlesY.update();
        this.handlesZ.update();
    }

    private Point getValue()
    {
        return new Point(this.x.getValue(), this.y.getValue(), this.z.getValue());
    }
}
