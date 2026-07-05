package mchorse.bbs_mod.ui.forms.editors.panels;

import mchorse.bbs_mod.forms.forms.ExtrudedForm;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.input.UITexturePicker;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.colors.Color;

public class UIExtrudedFormPanel extends UIFormPanel<ExtrudedForm>
{
    public UIIcon pick;
    public UIColor color;
    public UIToggle billboard;
    public UIToggle shading;

    public UIExtrudedFormPanel(UIForm editor)
    {
        super(editor);

        this.pick = new UIIcon(Icons.MATERIAL, (b) ->
        {
            UITexturePicker.open(this.getContext(), this.form.texture.get(), (l) -> this.form.texture.set(l));
        });
        this.pick.tooltip(UIKeys.FORMS_EDITORS_BILLBOARD_PICK_TEXTURE);
        this.pick.h(UIConstants.CONTROL_HEIGHT);
        this.color = new UIColor((c) -> this.setValue(this.form.color, Color.rgba(c)));
        this.color.direction(Direction.LEFT).withAlpha();
        this.animate(this.color, () -> this.form.color);
        this.billboard = new UIToggle(UIKeys.FORMS_EDITORS_BILLBOARD_TITLE, false, (b) -> this.setValue(this.form.billboard, b.getValue()));
        this.animate(this.billboard, () -> this.form.billboard);
        this.shading = new UIToggle(UIKeys.FORMS_EDITORS_BILLBOARD_SHADING, false, (b) -> this.setValue(this.form.shading, b.getValue()));
        this.animate(this.shading, () -> this.form.shading);

        this.options.add(UI.row(this.pick, this.color), this.billboard, this.shading);
    }

    @Override
    public void startEdit(ExtrudedForm form)
    {
        super.startEdit(form);

        this.color.setColor(form.color.get().getARGBColor());
        this.billboard.setValue(form.billboard.get());
        this.shading.setValue(form.shading.get());
    }
}