package mchorse.bbs_mod.ui.film.clips;

import mchorse.bbs_mod.camera.clips.overwrite.MovementClip;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.clips.modules.UIAngleModule;
import mchorse.bbs_mod.ui.film.clips.modules.UIPointModule;
import mchorse.bbs_mod.ui.film.clips.widgets.UIBitToggle;
import mchorse.bbs_mod.ui.film.utils.UICameraUtils;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;

/**
 * Movement clip panel
 *
 * Point and angle modules for the camera position, the two animatable movement
 * offsets (distance and dolly), and a bit toggle picking which components the
 * clip overrides (active) versus adds on top of the accumulated camera.
 */
public class UIMovementClip extends UIClip<MovementClip>
{
    public UIPointModule point;
    public UIAngleModule angle;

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

        this.point = new UIPointModule(this.editor);
        this.angle = new UIAngleModule(this.editor);

        /* Both offsets go through the auto-key choke point and expose a track
         * menu, so they can be keyframed like any other property */
        this.distance = new UITrackpad((value) -> UIFieldBinding.set(this.editor, this.clip.distance, value.floatValue()));
        this.distance.tooltip(UIKeys.CAMERA_PANELS_DISTANCE);
        this.dolly = new UITrackpad((value) -> UIFieldBinding.set(this.editor, this.clip.dolly, value.floatValue()));
        this.dolly.tooltip(UIKeys.CAMERA_PANELS_DOLLY);

        UIFieldBinding.menu(this.distance, this.editor, this.clip.distance);
        UIFieldBinding.menu(this.dolly, this.editor, this.clip.dolly);

        /* Per-component override toggle: active components are set absolutely,
         * inactive ones are added on top of the accumulated camera */
        this.active = new UIBitToggle((value) -> this.clip.active.set(value)).all();
    }

    @Override
    protected void registerPanels()
    {
        super.registerPanels();

        this.panels.add(this.section(UIKeys.CAMERA_PANELS_MOVEMENT, this.distance, this.dolly));
        this.panels.add(this.point, this.angle, this.active);
        this.panels.context((menu) -> UICameraUtils.positionContextMenu(menu, this.editor, this.clip.position));
    }

    @Override
    public void editClip(Position position)
    {
        /* Route camera drag editing through the auto-key choke point, so an
         * animated position keyframes at the playhead instead of overwriting
         * the static value underneath */
        UIFieldBinding.edit(this.editor, this.clip.position.getPoint(), (point) -> point.set(position.point));
        UIFieldBinding.edit(this.editor, this.clip.position.getAngle(), (angle) -> angle.set(position.angle));

        super.editClip(position);
    }

    @Override
    public void fillData()
    {
        super.fillData();

        this.point.fill(clip.position.getPoint());
        this.angle.fill(clip.position.getAngle());

        this.distance.setValue(this.clip.distance.get());
        this.dolly.setValue(this.clip.dolly.get());
        this.active.setValue(this.clip.active.get());
    }
}
