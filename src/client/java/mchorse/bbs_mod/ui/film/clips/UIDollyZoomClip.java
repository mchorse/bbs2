package mchorse.bbs_mod.ui.film.clips;

import mchorse.bbs_mod.camera.clips.modifiers.DollyZoomClip;
import mchorse.bbs_mod.graphics.DepthPicker;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.ui.utils.icons.Icons;

public class UIDollyZoomClip extends UIClip<DollyZoomClip>
{
    public UITrackpad focus;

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
    }

    @Override
    public void fillViewportContextMenu(ContextMenuManager menu, float u, float v)
    {
        menu.action(Icons.EYEDROPPER, UIKeys.CAMERA_PANELS_FOCUS_CAPTURE, () -> this.captureFocusDistance(u, v));
    }

    /**
     * Sample the scene depth under the clicked point and drop the resulting distance to
     * the subject into the focus field. The read is deferred by a frame (see
     * {@link DepthPicker}) so it lands once the world has finished rendering; a sky hit
     * returns null and leaves the value untouched.
     *
     * Focus means the subject's distance from the camera as it stands at the clip's start,
     * while the depth read measures it from the camera the clip has already dollied away —
     * by {@link DollyZoomClip#lastOffset}, which grows the further the current FOV sits from
     * the one at the clip's start. Taking that offset back off is what makes the captured
     * value come out the same wherever the playhead is and whatever the FOV does in between.
     * The offset is along the view axis and so is the depth read, so this stays exact for an
     * off-center pick.
     */
    private void captureFocusDistance(float u, float v)
    {
        DepthPicker.INSTANCE.request(u, v, (distance) ->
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

        this.panels.add(this.section(UIKeys.C_CLIP.get("bbs:dolly_zoom"), this.focus));
    }
}
