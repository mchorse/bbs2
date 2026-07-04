package mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories;

import mchorse.bbs_mod.camera.data.Angle;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.utils.UIBezierHandles;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.utils.keyframes.Keyframe;

public class UIAngleKeyframeFactory extends UIKeyframeFactory<Angle>
{
    private UITrackpad yaw;
    private UITrackpad pitch;
    private UITrackpad roll;
    private UITrackpad fov;
    private UIBezierHandles handlesYaw;
    private UIBezierHandles handlesPitch;
    private UIBezierHandles handlesRoll;
    private UIBezierHandles handlesFov;

    public UIAngleKeyframeFactory(Keyframe<Angle> keyframe, UIKeyframes editor)
    {
        super(keyframe, editor);

        Angle value = keyframe.getValue();

        this.yaw = new UITrackpad((v) -> this.setValue(this.getValue()));
        this.yaw.block().onlyNumbers();
        this.yaw.degrees();
        this.yaw.tooltip(UIKeys.CAMERA_PANELS_YAW);
        this.yaw.setValue(value.yaw);
        this.pitch = new UITrackpad((v) -> this.setValue(this.getValue()));
        this.pitch.block().onlyNumbers();
        this.pitch.degrees();
        this.pitch.tooltip(UIKeys.CAMERA_PANELS_PITCH);
        this.pitch.setValue(value.pitch);
        this.roll = new UITrackpad((v) -> this.setValue(this.getValue()));
        this.roll.block().onlyNumbers();
        this.roll.degrees();
        this.roll.tooltip(UIKeys.CAMERA_PANELS_ROLL);
        this.roll.setValue(value.roll);
        this.fov = new UITrackpad((v) -> this.setValue(this.getValue()));
        this.fov.block().onlyNumbers();
        this.fov.tooltip(UIKeys.CAMERA_PANELS_FOV);
        this.fov.setValue(value.fov);
        this.handlesYaw = new UIBezierHandles(keyframe, 0);
        this.handlesPitch = new UIBezierHandles(keyframe, 1);
        this.handlesRoll = new UIBezierHandles(keyframe, 2);
        this.handlesFov = new UIBezierHandles(keyframe, 3);

        this.scroll.add(
            UI.row(this.yaw, this.pitch),
            UI.row(this.roll, this.fov),
            this.handlesYaw.createColumn(),
            this.handlesPitch.createColumn(),
            this.handlesRoll.createColumn(),
            this.handlesFov.createColumn()
        );
    }

    @Override
    public void update()
    {
        super.update();

        Angle value = this.keyframe.getValue();

        this.yaw.setValue(value.yaw);
        this.pitch.setValue(value.pitch);
        this.roll.setValue(value.roll);
        this.fov.setValue(value.fov);
        this.handlesYaw.update();
        this.handlesPitch.update();
        this.handlesRoll.update();
        this.handlesFov.update();
    }

    private Angle getValue()
    {
        return new Angle((float) this.yaw.getValue(), (float) this.pitch.getValue(), (float) this.roll.getValue(), (float) this.fov.getValue());
    }
}
