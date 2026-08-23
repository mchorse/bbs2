package mchorse.bbs_mod.ui.film.clips;

import mchorse.bbs_mod.camera.clips.misc.ImageClip;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.input.UITexturePicker;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.UI;

public class UIImageClip extends UIClip<ImageClip>
{
    public UIButton pickImage;
    public UIColor color;
    public UIPropTransform transform;
    public UITrackpad anchorX;
    public UITrackpad anchorY;
    public UITrackpad windowX;
    public UITrackpad windowY;

    public UIImageClip(ImageClip clip, IUIClipsDelegate editor)
    {
        super(clip, editor);
    }

    @Override
    protected void registerUI()
    {
        super.registerUI();

        this.pickImage = this.bind(new UIButton(UIKeys.CAMERA_PANELS_SUBTITLE_IMAGE_PICK, (b) ->
        {
            UITexturePicker.open(this.getContext(), this.clip.texture.evaluateAt(UIFieldBinding.cursorTick(this.editor, this.clip.texture)), (l) -> UIFieldBinding.set(this.editor, this.clip.texture, l));
        }), this.clip.texture);
        this.transform = this.bindOverlayGizmo(this.bind(new UIPropTransform(), this.clip.transform));
        this.color = this.bind(new UIColor(), this.clip.color);
        this.color.withAlpha();
        this.anchorX = this.bind(new UITrackpad(), this.clip.anchorX);
        this.anchorY = this.bind(new UITrackpad(), this.clip.anchorY);
        this.windowX = this.bind(new UITrackpad(), this.clip.windowX);
        this.windowY = this.bind(new UITrackpad(), this.clip.windowY);
    }

    @Override
    protected void registerPanels()
    {
        super.registerPanels();

        this.panels.add(this.section(UIKeys.CAMERA_PANELS_SUBTITLE_IMAGE, this.pickImage, this.color));
        this.panels.add(this.section(UIKeys.CAMERA_PANELS_SUBTITLE_ANCHOR, UI.row(this.anchorX, this.anchorY)));
        this.panels.add(this.section(UIKeys.CAMERA_PANELS_SUBTITLE_WINDOW, UI.row(this.windowX, this.windowY)));
        this.panels.add(this.section(UIKeys.CAMERA_PANELS_SUBTITLE_TRANSFORM, this.transform));
    }
}
