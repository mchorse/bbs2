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
    public UITrackpad fov;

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
        this.fov = this.bind(new UITrackpad(), this.clip.fov);
        this.fov.tooltip(UIKeys.CAMERA_PANELS_FOV);
    }

    @Override
    public void fillViewportContextMenu(ContextMenuManager menu, float u, float v)
    {
        menu.action(Icons.EYEDROPPER, UIKeys.CAMERA_PANELS_FOCUS_CAPTURE, () -> this.captureFocusDistance(u, v));
    }

    private void captureFocusDistance(float u, float v)
    {
        DepthPicker.INSTANCE.request(u, v, (distance) ->
        {
            if (distance == null)
            {
                return;
            }

            double offset = this.editor.isCameraView() ? this.clip.lastOffset : 0D;

            UIFieldBinding.set(this.editor, this.clip.focus, (float) (distance - offset));
        });
    }

    @Override
    protected void registerPanels()
    {
        super.registerPanels();

        this.panels.add(this.section(UIKeys.C_CLIP.get("bbs:dolly_zoom"), this.focus, this.fov));
    }
}
