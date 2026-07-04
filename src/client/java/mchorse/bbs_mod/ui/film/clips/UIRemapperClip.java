package mchorse.bbs_mod.ui.film.clips;

import mchorse.bbs_mod.camera.clips.modifiers.RemapperClip;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;

public class UIRemapperClip extends UIClip<RemapperClip>
{
    public UITrackpad factor;

    public UIRemapperClip(RemapperClip clip, IUIClipsDelegate editor)
    {
        super(clip, editor);
    }

    @Override
    protected void registerUI()
    {
        super.registerUI();

        this.factor = new UITrackpad((value) -> UIFieldBinding.set(this.editor, this.clip.factor, value.doubleValue()));
        this.factor.limit(this.clip.factor).tooltip(UIKeys.CAMERA_PANELS_REMAPPER_FACTOR);
        UIFieldBinding.menu(this.factor, this.editor, this.clip.factor);
        UIFieldBinding.sync(this.factor, this.editor, this.clip.factor);
    }

    @Override
    protected void registerPanels()
    {
        super.registerPanels();

        this.panels.add(this.section(UIKeys.C_CLIP.get("bbs:remapper"), this.factor));
    }

    @Override
    public void fillData()
    {
        super.fillData();

        this.factor.setValue(this.clip.factor.get());
    }
}
