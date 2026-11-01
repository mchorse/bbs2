package mchorse.bbs_mod.ui.forms.editors.panels;

import mchorse.bbs_mod.forms.forms.VideoForm;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIStringOverlayPanel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.video.VideoManager;

public class UIVideoFormPanel extends UIFormPanel<VideoForm>
{
    public UIButton pick;
    public UIToggle loop;
    public UIToggle billboard;
    public UITrackpad offset;

    public UIVideoFormPanel(UIForm editor)
    {
        super(editor);

        this.pick = new UIButton(UIKeys.CAMERA_PANELS_VIDEO_PICK, (b) ->
        {
            UIStringOverlayPanel panel = UIStringOverlayPanel.links(UIKeys.CAMERA_PANELS_VIDEO_PICK, VideoManager.getVideoLinks(), (l) -> this.setValue(this.form.video, l));

            UIOverlay.addOverlay(this.getContext(), panel.set(this.getValue(this.form.video)));
        });
        this.decorateAnimatable(this.pick, () -> this.form.video);
        this.loop = new UIToggle(UIKeys.CAMERA_PANELS_VIDEO_LOOP, false, (b) -> this.form.loop.set(b.getValue()));
        this.billboard = new UIToggle(UIKeys.FORMS_EDITORS_VIDEO_BILLBOARD, false, (b) -> this.setValue(this.form.billboard, b.getValue()));
        this.animate(this.billboard, () -> this.form.billboard);
        this.offset = new UITrackpad((value) -> this.setValue(this.form.videoOffset, value.floatValue()));
        this.offset.tooltip(UIKeys.FORMS_EDITORS_VIDEO_OFFSET);
        this.animate(this.offset, () -> this.form.videoOffset);

        this.options.add(this.pick, this.loop, this.billboard);
        this.options.add(UI.label(UIKeys.FORMS_EDITORS_VIDEO_PLAYBACK).marginTop(UIConstants.SECTION_GAP), this.offset);
    }

    @Override
    public void startEdit(VideoForm form)
    {
        super.startEdit(form);

        /* The animated fields keep themselves fresh through their bindings */
        this.loop.setValue(form.loop.get());
    }
}
