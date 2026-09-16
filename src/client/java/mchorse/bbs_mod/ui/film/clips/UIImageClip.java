package mchorse.bbs_mod.ui.film.clips;

import mchorse.bbs_mod.camera.clips.misc.ImageClip;
import mchorse.bbs_mod.camera.data.Placement;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.clips.widgets.UIPlacement;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.input.UITexturePicker;

public class UIImageClip extends UIClip<ImageClip>
{
    public UIButton pickImage;
    public UIColor color;
    public UIToggle fullscreen;
    public UIToggle smooth;
    public UIPlacement placement;

    public UIImageClip(ImageClip clip, IUIClipsDelegate editor)
    {
        super(clip, editor);
    }

    @Override
    protected void registerUI()
    {
        super.registerUI();

        this.pickImage = this.bind(new UIButton(UIKeys.CAMERA_PANELS_IMAGE_PICK, (b) ->
        {
            UITexturePicker.open(this.getContext(), this.clip.texture.evaluateAt(UIFieldBinding.cursorTick(this.editor, this.clip.texture)), (l) -> UIFieldBinding.set(this.editor, this.clip.texture, l));
        }), this.clip.texture);
        this.color = this.bind(new UIColor(), this.clip.color);
        this.color.withAlpha();
        this.fullscreen = this.bind(new UIToggle(UIKeys.CAMERA_PANELS_IMAGE_FULLSCREEN, null), this.clip.fullscreen);
        this.smooth = this.bind(new UIToggle(UIKeys.CAMERA_PANELS_IMAGE_SMOOTH, null), this.clip.smooth);
        this.placement = new UIPlacement(this.editor, this.clip.placement, new Placement());
    }

    @Override
    protected void registerPanels()
    {
        super.registerPanels();

        this.panels.add(this.section(UIKeys.CAMERA_PANELS_IMAGE_IMAGE, this.pickImage, this.fullscreen, this.smooth, this.color));
        this.panels.add(this.section(UIKeys.CAMERA_PANELS_PLACEMENT, this.placement.fields()));
    }
}
