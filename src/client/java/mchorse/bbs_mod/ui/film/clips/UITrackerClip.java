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
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.UIAnchorKeyframeFactory;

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
                UIAnchorKeyframeFactory.displayActors(this.getContext(), panel.getController().getEntities(), this.clip.selector.get(), (i) -> this.clip.selector.set(i));
            }
        });
        this.selector.tooltip(UIKeys.CAMERA_PANELS_TARGET_TOOLTIP);
        this.group = new UIButton(UIKeys.GENERIC_KEYFRAMES_ANCHOR_PICK_ATTACHMENT, (b) ->
        {
            UIAnchorKeyframeFactory.displayAttachments(this.getParent(UIFilmPanel.class), this.clip.selector.get(), this.clip.group.get(), (attachment) -> this.clip.group.set(attachment));
        });

        this.offsetX = new UITrackpad((v) -> UIFieldBinding.edit(this.editor, this.clip.offset, (p) -> p.x = v));
        this.offsetX.tooltip(UIKeys.GENERAL_X);
        this.offsetY = new UITrackpad((v) -> UIFieldBinding.edit(this.editor, this.clip.offset, (p) -> p.y = v));
        this.offsetY.tooltip(UIKeys.GENERAL_Y);
        this.offsetZ = new UITrackpad((v) -> UIFieldBinding.edit(this.editor, this.clip.offset, (p) -> p.z = v));
        this.offsetZ.tooltip(UIKeys.GENERAL_Z);

        this.angleX = new UITrackpad((v) -> UIFieldBinding.edit(this.editor, this.clip.angle, (p) -> p.x = v));
        this.angleX.tooltip(UIKeys.GENERAL_X);
        this.angleY = new UITrackpad((v) -> UIFieldBinding.edit(this.editor, this.clip.angle, (p) -> p.y = v));
        this.angleY.tooltip(UIKeys.GENERAL_Y);
        this.angleZ = new UITrackpad((v) -> UIFieldBinding.edit(this.editor, this.clip.angle, (p) -> p.z = v));
        this.angleZ.tooltip(UIKeys.GENERAL_Z);

        for (UITrackpad field : new UITrackpad[] {this.offsetX, this.offsetY, this.offsetZ})
        {
            UIFieldBinding.menu(field, this.editor, this.clip.offset);
        }

        for (UITrackpad field : new UITrackpad[] {this.angleX, this.angleY, this.angleZ})
        {
            UIFieldBinding.menu(field, this.editor, this.clip.angle);
        }

        UIFieldBinding.sync(this.offsetX, this.editor, () -> this.clip.offset, (p) -> p.x);
        UIFieldBinding.sync(this.offsetY, this.editor, () -> this.clip.offset, (p) -> p.y);
        UIFieldBinding.sync(this.offsetZ, this.editor, () -> this.clip.offset, (p) -> p.z);
        UIFieldBinding.sync(this.angleX, this.editor, () -> this.clip.angle, (p) -> p.x);
        UIFieldBinding.sync(this.angleY, this.editor, () -> this.clip.angle, (p) -> p.y);
        UIFieldBinding.sync(this.angleZ, this.editor, () -> this.clip.angle, (p) -> p.z);

        this.fov = new UITrackpad((v) -> this.clip.fov.set(v.floatValue()));
        this.fov.tooltip(UIKeys.CAMERA_PANELS_FOV);
        this.lookAt = new UIToggle(UIKeys.CAMERA_PANELS_LOOK_AT, b -> this.clip.lookAt.set(b.getValue()));
        this.relative = new UIToggle(UIKeys.CAMERA_PANELS_RELATIVE, b -> this.clip.relative.set(b.getValue()));
        this.active = UICameraUtils.createActiveMask((icons) -> this.clip.active.set(icons.getValue()));
    }

    private UIFilmPanel getPanel()
    {
        return this.getContext().menu.getRoot().getChildren(UIFilmPanel.class).get(0);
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
