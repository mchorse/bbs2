package mchorse.bbs_mod.ui.film.clips.modules;

import mchorse.bbs_mod.camera.values.ValueAngle;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.utils.UICameraUtils;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;

public class UIAngleModule extends UISection
{
    public UITrackpad yaw;
    public UITrackpad pitch;
    public UITrackpad roll;
    public UITrackpad fov;

    public ValueAngle angle;

    protected IUIClipsDelegate editor;

    public UIAngleModule(IUIClipsDelegate editor)
    {
        super(UIKeys.CAMERA_PANELS_ANGLE);

        this.editor = editor;

        this.yaw = new UITrackpad((v) -> UIFieldBinding.edit(this.editor, this.angle, (angle) -> angle.yaw = v.floatValue()));
        this.yaw.tooltip(UIKeys.CAMERA_PANELS_YAW);

        this.pitch = new UITrackpad((v) -> UIFieldBinding.edit(this.editor, this.angle, (angle) -> angle.pitch = v.floatValue()));
        this.pitch.tooltip(UIKeys.CAMERA_PANELS_PITCH);

        this.roll = new UITrackpad((v) -> UIFieldBinding.edit(this.editor, this.angle, (angle) -> angle.roll = v.floatValue()));
        this.roll.tooltip(UIKeys.CAMERA_PANELS_ROLL);

        this.fov = new UITrackpad((v) -> UIFieldBinding.edit(this.editor, this.angle, (angle) -> angle.fov = v.floatValue()));
        this.fov.tooltip(UIKeys.CAMERA_PANELS_FOV);

        for (UITrackpad field : new UITrackpad[] {this.yaw, this.pitch, this.roll, this.fov})
        {
            field.context((menu) ->
            {
                if (this.angle != null)
                {
                    UIFieldBinding.actions(menu, this.editor, this.angle);
                }
            });
        }

        this.fields.add(this.yaw, this.pitch, this.roll, this.fov);
    }

    public UIAngleModule contextMenu()
    {
        this.context((menu) -> UICameraUtils.angleContextMenu(menu, this.editor, this.angle));

        return this;
    }

    public void fill(ValueAngle angle)
    {
        this.angle = angle;

        this.yaw.setValue(angle.get().yaw);
        this.pitch.setValue(angle.get().pitch);
        this.roll.setValue(angle.get().roll);
        this.fov.setValue(angle.get().fov);
    }
}
