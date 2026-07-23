package mchorse.bbs_mod.ui.film.clips;

import mchorse.bbs_mod.camera.clips.modifiers.OrbitClip;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.AnchorPickers;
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
                AnchorPickers.displayActors(this.getContext(), panel.getController().getEntities(), this.clip.selector.get(), (i) -> this.clip.selector.set(i));
            }
        });
        this.selector.tooltip(UIKeys.CAMERA_PANELS_TARGET_TOOLTIP);

        this.absolute = new UIToggle(UIKeys.CAMERA_PANELS_ABSOLUTE, false, (b) -> this.clip.absolute.set(b.getValue()));
        this.copy = new UIToggle(UIKeys.CAMERA_PANELS_COPY_ENTITY, false, (b) -> this.clip.copy.set(b.getValue()));
        this.copy.tooltip(UIKeys.CAMERA_PANELS_COPY_ENTITY_TOOLTIP);

        this.yaw = this.bind(new UITrackpad(), this.clip.yaw);
        this.yaw.tooltip(UIKeys.CAMERA_PANELS_YAW);

        this.pitch = this.bind(new UITrackpad(), this.clip.pitch);
        this.pitch.tooltip(UIKeys.CAMERA_PANELS_PITCH);

        UITrackpad[] offset = UIFieldBinding.pointFields(this.editor, this.clip.offset);

        this.offsetX = offset[0];
        this.offsetY = offset[1];
        this.offsetZ = offset[2];

        this.distance = this.bind(new UITrackpad(), this.clip.distance);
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

        /* The bound fields (yaw/pitch/offset/distance) keep themselves fresh */
        this.absolute.setValue(this.clip.absolute.get());
        this.copy.setValue(this.clip.copy.get());
    }
}
