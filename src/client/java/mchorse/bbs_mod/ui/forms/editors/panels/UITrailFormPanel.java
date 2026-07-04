package mchorse.bbs_mod.ui.forms.editors.panels;

import mchorse.bbs_mod.forms.forms.TrailForm;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITexturePicker;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.UI;

public class UITrailFormPanel extends UIFormPanel<TrailForm>
{
    public UIButton pick;
    public UITrackpad length;
    public UIToggle loop;
    public UIToggle paused;

    public UITrailFormPanel(UIForm editor)
    {
        super(editor);

        this.pick = new UIButton(UIKeys.FORMS_EDITORS_BILLBOARD_PICK_TEXTURE, (b) ->
        {
            UITexturePicker.open(this.getContext(), this.form.texture.get(), (l) -> this.form.texture.set(l));
        });
        this.length = new UITrackpad((v) -> this.setValue(this.form.length, v.floatValue()));
        this.animate(this.length, () -> this.form.length);
        this.loop = new UIToggle(UIKeys.FORMS_EDITORS_TRAIL_LOOP, (b) -> this.setValue(this.form.loop, b.getValue()));
        this.animate(this.loop, () -> this.form.loop);
        this.paused = new UIToggle(UIKeys.FORMS_EDITORS_VANILLA_PARTICLE_PAUSED, (b) -> this.setValue(this.form.paused, b.getValue()));
        this.animate(this.paused, () -> this.form.paused);

        this.options.add(this.pick, UI.label(UIKeys.FORMS_EDITORS_TRAIL_LENGTH), this.length, this.loop, this.paused);
    }

    @Override
    public void startEdit(TrailForm form)
    {
        super.startEdit(form);

        this.length.setValue(form.length.get());
        this.loop.setValue(form.loop.get());
        this.paused.setValue(form.paused.get());
    }
}