package mchorse.bbs_mod.ui.film.clips;

import mchorse.bbs_mod.camera.clips.misc.SubtitleClip;
import mchorse.bbs_mod.camera.data.Placement;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.clips.widgets.UIPlacement;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.input.UITexturePicker;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.utils.Direction;

public class UISubtitleClip extends UIClip<SubtitleClip>
{
    public UIPlacement placement;
    public UIColor color;
    public UIToggle textShadow;
    public UIColor background;
    public UITrackpad backgroundOffset;
    public UITrackpad shadow;
    public UIToggle shadowOpaque;
    public UITrackpad lineHeight;
    public UITrackpad maxWidth;
    public UIButton pickImage;
    public UIToggle imageRight;
    public UITrackpad imageScale;

    public UISubtitleClip(SubtitleClip clip, IUIClipsDelegate editor)
    {
        super(clip, editor);
    }

    @Override
    protected void registerUI()
    {
        super.registerUI();

        this.placement = new UIPlacement(this.editor, this.clip.placement, new Placement(SubtitleClip.DEFAULT_SCALE));
        this.color = this.bind(new UIColor(), this.clip.color).withAlpha();
        this.textShadow = this.bind(new UIToggle(UIKeys.CAMERA_PANELS_SUBTITLE_TEXT_SHADOW, null), this.clip.textShadow);
        this.background = this.bind(new UIColor(), this.clip.background).withAlpha();
        this.backgroundOffset = this.bind(new UITrackpad(), this.clip.backgroundOffset);
        this.shadow = this.bind(new UITrackpad(), this.clip.shadow).limit(0);
        this.shadowOpaque = this.bind(new UIToggle(UIKeys.CAMERA_PANELS_SUBTITLE_OPAQUE, null), this.clip.shadowOpaque);
        this.lineHeight = this.bind(new UITrackpad(), this.clip.lineHeight).limit(0).integer();
        this.lineHeight.tooltip(UIKeys.CAMERA_PANELS_SUBTITLE_LINE_HEIGHT, Direction.BOTTOM);
        this.maxWidth = this.bind(new UITrackpad(), this.clip.maxWidth).limit(0).integer();
        this.maxWidth.tooltip(UIKeys.CAMERA_PANELS_SUBTITLE_MAX_WIDTH, Direction.BOTTOM);
        this.pickImage = this.bind(new UIButton(UIKeys.CAMERA_PANELS_SUBTITLE_IMAGE_PICK, (b) ->
        {
            UITexturePicker.open(this.getContext(), this.clip.image.evaluateAt(UIFieldBinding.cursorTick(this.editor, this.clip.image)), (l) -> UIFieldBinding.set(this.editor, this.clip.image, l));
        }), this.clip.image);
        this.imageRight = this.bind(new UIToggle(UIKeys.CAMERA_PANELS_SUBTITLE_IMAGE_RIGHT, null), this.clip.imageRight);
        this.imageScale = this.bind(new UITrackpad(), this.clip.imageScale).limit(0);
        this.imageScale.tooltip(UIKeys.CAMERA_PANELS_SUBTITLE_IMAGE_SIZE, Direction.BOTTOM);
    }

    @Override
    protected void registerPanels()
    {
        super.registerPanels();

        this.panels.add(this.section(UIKeys.CAMERA_PANELS_SUBTITLE_TEXT, this.color, this.textShadow));
        this.panels.add(this.section(UIKeys.CAMERA_PANELS_PLACEMENT, this.placement.fields()));
        this.panels.add(this.section(UIKeys.CAMERA_PANELS_SUBTITLE_BACKGROUND, this.background, this.backgroundOffset));
        this.panels.add(this.section(UIKeys.CAMERA_PANELS_SUBTITLE_SHADOW, this.shadow, this.shadowOpaque));
        this.panels.add(this.section(UIKeys.CAMERA_PANELS_SUBTITLE_CONSTRAINT, UI.row(this.lineHeight, this.maxWidth)));
        this.panels.add(this.section(UIKeys.CAMERA_PANELS_SUBTITLE_IMAGE, this.pickImage, this.imageRight, this.imageScale));
    }
}
