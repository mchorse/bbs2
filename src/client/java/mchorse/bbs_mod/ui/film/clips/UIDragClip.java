package mchorse.bbs_mod.ui.film.clips;

import mchorse.bbs_mod.camera.clips.modifiers.DragClip;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.utils.UICameraUtils;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggleIcons;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
public class UIDragClip extends UIClip<DragClip>
{
    public UIToggle deterministic;
    public UITrackpad factor;
    public UITrackpad rate;
    public UIToggleIcons active;

    public UIDragClip(DragClip clip, IUIClipsDelegate editor)
    {
        super(clip, editor);
    }

    @Override
    protected void registerUI()
    {
        super.registerUI();

        this.deterministic = new UIToggle(UIKeys.CAMERA_PANELS_DETERMINISTIC, (b) ->
        {
            this.clip.deterministic.set(b.getValue());
            this.clip.resetCache();
        });
        this.deterministic.tooltip(UIKeys.CAMERA_PANELS_DETERMINISTIC_TOOLTIP);

        this.factor = this.bind(new UITrackpad(), this.clip.factor);
        this.factor.values(0.05F, 0.01F, 0.2F).increment(0.1F).tooltip(UIKeys.CAMERA_PANELS_FACTOR_TOOLTIP);

        this.rate = new UITrackpad((value) -> this.clip.rate.set(value.intValue()));
        this.rate.limit(this.clip.rate).tooltip(UIKeys.CAMERA_PANELS_RATE_TOOLTIP);

        this.active = UICameraUtils.createActiveMask((icons) ->
        {
            this.clip.active.set(icons.getValue());
            this.clip.resetCache();
        });
    }

    @Override
    protected void registerPanels()
    {
        super.registerPanels();

        this.panels.add(this.section(UIKeys.C_CLIP.get("bbs:drag"), this.deterministic));
        this.panels.add(this.section(UIKeys.CAMERA_PANELS_FACTOR, this.factor, this.rate), this.active);
    }

    @Override
    public void fillData()
    {
        super.fillData();

        /* The bound factor keeps itself fresh */
        this.deterministic.setValue(this.clip.deterministic.get());
        this.rate.setValue(this.clip.rate.get());
        this.active.setValue(this.clip.active.get());
    }
}