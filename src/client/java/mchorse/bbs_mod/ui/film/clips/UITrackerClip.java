package mchorse.bbs_mod.ui.film.clips;

import mchorse.bbs_mod.camera.clips.modifiers.TrackerClip;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.utils.UICameraUtils;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggleIcons;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.AnchorPickers;

public class UITrackerClip extends UIClip<TrackerClip>
{
    public UIButton selector;
    public UIButton group;

    public UITrackpad offsetX;
    public UITrackpad offsetY;
    public UITrackpad offsetZ;
    public UITrackpad angleX;
    public UITrackpad angleY;
    public UITrackpad angleZ;
    public UITrackpad fov;
    public UIToggle lookAt;
    public UIToggle relative;
    public UIToggleIcons active;

    public UITrackerClip(TrackerClip clip, IUIClipsDelegate editor)
    {
        super(clip, editor);
    }

    public void registerUI()
    {
        super.registerUI();

        this.selector = new UIButton(UIKeys.CAMERA_PANELS_TARGET_TITLE, (b) ->
        {
            UIFilmPanel panel = this.getParent(UIFilmPanel.class);

            if (panel != null)
            {
                AnchorPickers.displayActors(this.getContext(), panel.getController().getEntities(), this.clip.selector.get(), (i) -> this.clip.selector.set(i));
            }
        });
        this.selector.tooltip(UIKeys.CAMERA_PANELS_TARGET_TOOLTIP);
        this.group = new UIButton(UIKeys.GENERIC_KEYFRAMES_ANCHOR_PICK_ATTACHMENT, (b) ->
        {
            AnchorPickers.displayAttachments(this.getParent(UIFilmPanel.class), this.clip.selector.get(), this.clip.group.get(), (attachment) -> this.clip.group.set(attachment));
        });

        UITrackpad[] offset = UIFieldBinding.pointFields(this.editor, this.clip.offset);

        this.offsetX = offset[0];
        this.offsetY = offset[1];
        this.offsetZ = offset[2];

        UITrackpad[] angle = UIFieldBinding.pointFields(this.editor, this.clip.angle);

        this.angleX = angle[0];
        this.angleY = angle[1];
        this.angleZ = angle[2];

        this.fov = new UITrackpad((v) -> this.clip.fov.set(v.floatValue()));
        this.fov.tooltip(UIKeys.CAMERA_PANELS_FOV);
        this.lookAt = new UIToggle(UIKeys.CAMERA_PANELS_LOOK_AT, b -> this.clip.lookAt.set(b.getValue()));
        this.relative = new UIToggle(UIKeys.CAMERA_PANELS_RELATIVE, b -> this.clip.relative.set(b.getValue()));
        this.active = UICameraUtils.createActiveMask((icons) -> this.clip.active.set(icons.getValue()));
    }

    @Override
    protected void registerPanels()
    {
        super.registerPanels();

        this.panels.add(this.section(UIKeys.CAMERA_PANELS_TARGET, this.selector, this.group));

        this.panels.add(this.section(UIKeys.CAMERA_PANELS_OFFSET, this.offsetX, this.offsetY, this.offsetZ));
        this.panels.add(this.section(UIKeys.CAMERA_PANELS_ANGLE, this.angleX, this.angleY, this.angleZ));
        this.panels.add(this.fov);
        this.panels.add(this.lookAt);
        this.panels.add(this.relative);
        this.panels.add(this.active);
    }

    @Override
    public void fillData()
    {
        super.fillData();

        Point offset = this.clip.offset.get();

        this.offsetX.setValue((float) offset.x);
        this.offsetY.setValue((float) offset.y);
        this.offsetZ.setValue((float) offset.z);

        Point angle = this.clip.angle.get();

        this.angleX.setValue((float) angle.x);
        this.angleY.setValue((float) angle.y);
        this.angleZ.setValue((float) angle.z);

        this.fov.setValue(this.clip.fov.get());
        this.lookAt.setValue(this.clip.lookAt.get());
        this.relative.setValue(this.clip.relative.get());
        this.active.setValue(this.clip.active.get());
    }
}
