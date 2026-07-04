package mchorse.bbs_mod.ui.film.clips;

import mchorse.bbs_mod.camera.clips.overwrite.MovementClip;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.clips.widgets.UIBitToggle;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;

/**
 * Movement clip panel
 *
 * Every position/angle component is a separate, independently animatable field
 * (each with its own track), alongside the two movement offsets (distance and
 * dolly) and a bit toggle picking which components the clip overrides (active)
 * versus adds on top of the accumulated camera.
 */
public class UIMovementClip extends UIClip<MovementClip>
{
    public UITrackpad x;
    public UITrackpad y;
    public UITrackpad z;
    public UITrackpad yaw;
    public UITrackpad pitch;
    public UITrackpad roll;
    public UITrackpad fov;

    public UITrackpad distance;
    public UITrackpad dolly;

    public UIBitToggle active;

    public UIMovementClip(MovementClip clip, IUIClipsDelegate editor)
    {
        super(clip, editor);
    }

    @Override
    protected void registerUI()
    {
        super.registerUI();

        this.x = this.field(this.clip.x, UIKeys.GENERAL_X);
        this.y = this.field(this.clip.y, UIKeys.GENERAL_Y);
        this.z = this.field(this.clip.z, UIKeys.GENERAL_Z);
        this.yaw = this.field(this.clip.yaw, UIKeys.CAMERA_PANELS_YAW);
        this.pitch = this.field(this.clip.pitch, UIKeys.CAMERA_PANELS_PITCH);
        this.roll = this.field(this.clip.roll, UIKeys.CAMERA_PANELS_ROLL);
        this.fov = this.field(this.clip.fov, UIKeys.CAMERA_PANELS_FOV);

        /* Both offsets go through the auto-key choke point and expose a track
         * menu, so they can be keyframed like any other property */
        this.distance = new UITrackpad((value) -> UIFieldBinding.set(this.editor, this.clip.distance, value.floatValue()));
        this.distance.tooltip(UIKeys.CAMERA_PANELS_DISTANCE);
        this.dolly = new UITrackpad((value) -> UIFieldBinding.set(this.editor, this.clip.dolly, value.floatValue()));
        this.dolly.tooltip(UIKeys.CAMERA_PANELS_DOLLY);

        UIFieldBinding.menu(this.distance, this.editor, this.clip.distance);
        UIFieldBinding.menu(this.dolly, this.editor, this.clip.dolly);
        UIFieldBinding.sync(this.distance, this.editor, this.clip.distance);
        UIFieldBinding.sync(this.dolly, this.editor, this.clip.dolly);

        /* Per-component override toggle: active components are set absolutely,
         * inactive ones are added on top of the accumulated camera */
        this.active = new UIBitToggle((value) -> this.clip.active.set(value)).all();
    }

    /**
     * An independently animatable trackpad bound to one position/angle component.
     */
    private UITrackpad field(ValueDouble value, IKey label)
    {
        UITrackpad field = new UITrackpad((v) -> UIFieldBinding.set(this.editor, value, v));

        field.tooltip(label);
        UIFieldBinding.menu(field, this.editor, value);
        UIFieldBinding.sync(field, this.editor, value);

        return field;
    }

    @Override
    protected void registerPanels()
    {
        super.registerPanels();

        this.panels.add(this.section(UIKeys.CAMERA_PANELS_MOVEMENT, this.distance, this.dolly));
        this.panels.add(this.section(UIKeys.CAMERA_PANELS_POSITION, this.x, this.y, this.z));
        this.panels.add(this.section(UIKeys.CAMERA_PANELS_ANGLE, this.yaw, this.pitch, this.roll, this.fov));
        this.panels.add(this.active);
    }

    @Override
    public void editClip(Position position)
    {
        /* Route camera drag editing through the auto-key choke point, so an
         * animated component keyframes at the playhead instead of overwriting
         * the static value underneath */
        UIFieldBinding.set(this.editor, this.clip.x, position.point.x);
        UIFieldBinding.set(this.editor, this.clip.y, position.point.y);
        UIFieldBinding.set(this.editor, this.clip.z, position.point.z);
        UIFieldBinding.set(this.editor, this.clip.yaw, (double) position.angle.yaw);
        UIFieldBinding.set(this.editor, this.clip.pitch, (double) position.angle.pitch);
        UIFieldBinding.set(this.editor, this.clip.roll, (double) position.angle.roll);
        UIFieldBinding.set(this.editor, this.clip.fov, (double) position.angle.fov);

        super.editClip(position);
    }

    @Override
    public void fillData()
    {
        super.fillData();

        this.x.setValue(this.clip.x.get());
        this.y.setValue(this.clip.y.get());
        this.z.setValue(this.clip.z.get());
        this.yaw.setValue(this.clip.yaw.get());
        this.pitch.setValue(this.clip.pitch.get());
        this.roll.setValue(this.clip.roll.get());
        this.fov.setValue(this.clip.fov.get());

        this.distance.setValue(this.clip.distance.get());
        this.dolly.setValue(this.clip.dolly.get());
        this.active.setValue(this.clip.active.get());
    }
}
