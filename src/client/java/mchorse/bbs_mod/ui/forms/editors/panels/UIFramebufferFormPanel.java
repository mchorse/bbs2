package mchorse.bbs_mod.ui.forms.editors.panels;

import mchorse.bbs_mod.forms.forms.FramebufferForm;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.UI;

public class UIFramebufferFormPanel extends UIFormPanel<FramebufferForm>
{
    public UITrackpad width;
    public UITrackpad height;
    public UITrackpad scale;

    public UIFramebufferFormPanel(UIForm editor)
    {
        super(editor);

        this.width = new UITrackpad((v) -> this.setValue(this.form.width, v.intValue()));
        this.width.limit(2, 4096, true).tooltip(UIKeys.FORMS_EDITORS_FRAMEBUFFER_WIDTH);
        this.animate(this.width, () -> this.form.width);
        this.height = new UITrackpad((v) -> this.setValue(this.form.height, v.intValue()));
        this.height.limit(2, 4096, true).tooltip(UIKeys.FORMS_EDITORS_FRAMEBUFFER_HEIGHT);
        this.animate(this.height, () -> this.form.height);
        this.scale = new UITrackpad((v) -> this.setValue(this.form.scale, v.floatValue()));
        this.scale.tooltip(UIKeys.TRANSFORMS_SCALE);
        this.animate(this.scale, () -> this.form.scale);

        this.options.add(UI.label(UIKeys.FORMS_EDITORS_FRAMEBUFFER_RESOLUTION), this.width, this.height, this.scale);
    }

    @Override
    public void startEdit(FramebufferForm form)
    {
        super.startEdit(form);

        this.width.setValue(form.width.get());
        this.height.setValue(form.height.get());
        this.scale.setValue(form.scale.get());
    }
}
