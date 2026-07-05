package mchorse.bbs_mod.ui.film.clips;

import mchorse.bbs_mod.camera.clips.overwrite.MovementClip;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.clips.widgets.UIValueGroup;
import mchorse.bbs_mod.ui.film.utils.UICameraUtils;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggleIcons;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;

/**
 * Movement clip panel
 *
 * Every position/angle component is a separate, independently animatable field
 * (each with its own track), alongside the two movement offsets (distance and
 * dolly) and a bit toggle picking which components the clip overrides (active)
 * versus adds on top of the accumulated camera. The position and angle components
 * are grouped into {@link UIValueGroup} sections, so the insert-frame key keys the
 * whole group at once (X/Y/Z together, yaw/pitch/roll/fov together).
 */
public class UIMovementClip extends UIClip<MovementClip>
{
    public UIValueGroup position;
    public UIValueGroup angle;

    public UITrackpad distance;
    public UITrackpad dolly;

    public UIToggleIcons active;

    public UIMovementClip(MovementClip clip, IUIClipsDelegate editor)
    {
        super(clip, editor);
    }

    @Override
    protected void registerUI()
    {
        super.registerUI();

        this.position = new UIValueGroup(UIKeys.CAMERA_PANELS_POSITION, this.editor,
            new ValueDouble[] {this.clip.x, this.clip.y, this.clip.z},
            new IKey[] {UIKeys.GENERAL_X, UIKeys.GENERAL_Y, UIKeys.GENERAL_Z});
        this.angle = new UIValueGroup(UIKeys.CAMERA_PANELS_ANGLE, this.editor,
            new ValueDouble[] {this.clip.yaw, this.clip.pitch, this.clip.roll, this.clip.fov},
            new IKey[] {UIKeys.CAMERA_PANELS_YAW, UIKeys.CAMERA_PANELS_PITCH, UIKeys.CAMERA_PANELS_ROLL, UIKeys.CAMERA_PANELS_FOV});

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

        /* Per-component override toggle: an active component is set absolutely; a disabled one adds
         * its value on top of the camera accumulated from lower clips (an offset modifier), or passes
         * the underlying camera through unchanged when this is the base clip. See MovementClip. */
        this.active = UICameraUtils.createActiveMask((icons) -> this.clip.active.set(icons.getValue()));
    }

    @Override
    protected void registerPanels()
    {
        super.registerPanels();

        this.panels.add(this.section(UIKeys.CAMERA_PANELS_MOVEMENT, this.distance, this.dolly));
        this.panels.add(this.position);
        this.panels.add(this.angle);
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

        this.position.fillData();
        this.angle.fillData();

        this.distance.setValue(this.clip.distance.get());
        this.dolly.setValue(this.clip.dolly.get());
        this.active.setValue(this.clip.active.get());
    }
}
