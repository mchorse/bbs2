package mchorse.bbs_mod.ui.film.clips;

import mchorse.bbs_mod.camera.clips.modifiers.OrbitClip;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.UIAnchorKeyframeFactory;
import mchorse.bbs_mod.ui.utils.UI;

public class UIOrbitClip extends UIClip<OrbitClip>
{
    public UIButton selector;
    public UIToggle absolute;
    public UIToggle copy;
    public UITrackpad yaw;
    public UITrackpad pitch;
    public UITrackpad offsetX;
    public UITrackpad offsetY;
    public UITrackpad offsetZ;
    public UITrackpad distance;

    public UIOrbitClip(OrbitClip clip, IUIClipsDelegate editor)
    {
        super(clip, editor);
    }

    @Override
    protected void registerUI()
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

        this.absolute = new UIToggle(UIKeys.CAMERA_PANELS_ABSOLUTE, false, (b) -> this.clip.absolute.set(b.getValue()));
        this.copy = new UIToggle(UIKeys.CAMERA_PANELS_COPY_ENTITY, false, (b) -> this.clip.copy.set(b.getValue()));
        this.copy.tooltip(UIKeys.CAMERA_PANELS_COPY_ENTITY_TOOLTIP);

        this.yaw = new UITrackpad((value) -> UIFieldBinding.set(this.editor, this.clip.yaw, value.floatValue()));
        this.yaw.tooltip(UIKeys.CAMERA_PANELS_YAW);

        this.pitch = new UITrackpad((value) -> UIFieldBinding.set(this.editor, this.clip.pitch, value.floatValue()));
        this.pitch.tooltip(UIKeys.CAMERA_PANELS_PITCH);

        this.offsetX = new UITrackpad((v) -> UIFieldBinding.edit(this.editor, this.clip.offset, (p) -> p.x = v));
        this.offsetX.tooltip(UIKeys.GENERAL_X);
        this.offsetY = new UITrackpad((v) -> UIFieldBinding.edit(this.editor, this.clip.offset, (p) -> p.y = v));
        this.offsetY.tooltip(UIKeys.GENERAL_Y);
        this.offsetZ = new UITrackpad((v) -> UIFieldBinding.edit(this.editor, this.clip.offset, (p) -> p.z = v));
        this.offsetZ.tooltip(UIKeys.GENERAL_Z);

        for (UITrackpad field : new UITrackpad[] {this.offsetX, this.offsetY, this.offsetZ})
        {
            UIFieldBinding.menu(field, this.editor, this.clip.offset);
        }

        UIFieldBinding.sync(this.offsetX, this.editor, () -> this.clip.offset, (p) -> p.x);
        UIFieldBinding.sync(this.offsetY, this.editor, () -> this.clip.offset, (p) -> p.y);
        UIFieldBinding.sync(this.offsetZ, this.editor, () -> this.clip.offset, (p) -> p.z);

        this.distance = new UITrackpad((value) -> UIFieldBinding.set(this.editor, this.clip.distance, value.floatValue()));

        UIFieldBinding.menu(this.yaw, this.editor, this.clip.yaw);
        UIFieldBinding.menu(this.pitch, this.editor, this.clip.pitch);
        UIFieldBinding.menu(this.distance, this.editor, this.clip.distance);
        UIFieldBinding.sync(this.yaw, this.editor, this.clip.yaw);
        UIFieldBinding.sync(this.pitch, this.editor, this.clip.pitch);
        UIFieldBinding.sync(this.distance, this.editor, this.clip.distance);
    }

    @Override
    protected void registerPanels()
    {
        super.registerPanels();

        this.panels.add(this.section(UIKeys.CAMERA_PANELS_TARGET, this.selector, this.absolute, this.copy));
        this.panels.add(this.section(UIKeys.CAMERA_PANELS_DISTANCE, this.distance));
        this.panels.add(this.section(UIKeys.CAMERA_PANELS_ANGLE, UI.row(5, 0, 20, this.yaw, this.pitch)));
        this.panels.add(this.section(UIKeys.CAMERA_PANELS_OFFSET, this.offsetX, this.offsetY, this.offsetZ));
    }

    @Override
    public void fillData()
    {
        super.fillData();

        this.absolute.setValue(this.clip.absolute.get());
        this.copy.setValue(this.clip.copy.get());
        this.yaw.setValue(this.clip.yaw.get());
        this.pitch.setValue(this.clip.pitch.get());

        Point offset = this.clip.offset.get();

        this.offsetX.setValue((float) offset.x);
        this.offsetY.setValue((float) offset.y);
        this.offsetZ.setValue((float) offset.z);

        this.distance.setValue(this.clip.distance.get());
    }
}
