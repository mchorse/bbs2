package mchorse.bbs_mod.ui.film.clips;

import mchorse.bbs_mod.camera.clips.modifiers.DollyZoomClip;
import mchorse.bbs_mod.graphics.DepthPicker;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.icons.Icons;

public class UIDollyZoomClip extends UIClip<DollyZoomClip>
{
    public UITrackpad focus;
    public UIIcon capture;

    public UIDollyZoomClip(DollyZoomClip clip, IUIClipsDelegate editor)
    {
        super(clip, editor);
    }

    @Override
    protected void registerUI()
    {
        super.registerUI();

        this.focus = this.bind(new UITrackpad(), this.clip.focus);
        this.focus.tooltip(UIKeys.CAMERA_PANELS_FOCUS_DISTANCE);

        this.capture = new UIIcon(Icons.EYEDROPPER, (b) -> this.captureFocusDistance());
        this.capture.tooltip(UIKeys.CAMERA_PANELS_FOCUS_CAPTURE);
        this.capture.w(20);
    }

    /**
     * Sample the scene depth at the center of the view and drop the resulting
     * distance to the subject into the focus field. The read is deferred by a
     * frame (see {@link DepthPicker}) so it lands once the world has finished
     * rendering; a sky hit returns null and leaves the value untouched.
     *
     * Focus means the subject's distance from the camera as it stands at the
     * clip's start, while the depth read measures it from the camera the clip
     * has already dollied away — by {@link DollyZoomClip#lastOffset}, which
     * grows the further the current FOV sits from the one at the clip's start.
     * Taking that offset back off is what makes the captured value come out the
     * same wherever the playhead is and whatever the FOV does in between.
     *
     * Center-only for now, but the picker takes a normalized point, so a
     * click-a-point variant would only change the coordinates passed here.
     */
    private void captureFocusDistance()
    {
        DepthPicker.INSTANCE.request(0.5F, 0.5F, (distance) ->
        {
            if (distance == null)
            {
                return;
            }

            /* In the free and orbit camera modes the dolly never displaced what's on screen */
            double offset = this.editor.isCameraView() ? this.clip.lastOffset : 0D;

            UIFieldBinding.set(this.editor, this.clip.focus, (float) (distance - offset));
        });
    }

    @Override
    protected void registerPanels()
    {
        super.registerPanels();

        this.panels.add(this.section(UIKeys.C_CLIP.get("bbs:dolly_zoom"), UI.row(this.focus, this.capture)));
    }
}
