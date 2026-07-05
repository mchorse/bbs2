package mchorse.bbs_mod.ui.forms.editors.panels;

import mchorse.bbs_mod.forms.forms.BillboardForm;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.forms.editors.utils.UICropOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.input.UITexturePicker;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.colors.Color;

public class UIBillboardFormPanel extends UIFormPanel<BillboardForm>
{
    public UIIcon pick;
    public UIToggle billboard;
    public UIToggle linear;
    public UIToggle mipmap;

    public UIButton openCrop;
    public UIToggle resizeCrop;
    public UIColor color;

    public UITrackpad offsetX;
    public UITrackpad offsetY;
    public UITrackpad rotation;

    public UIToggle shading;

    public UIBillboardFormPanel(UIForm editor)
    {
        super(editor);

        this.pick = new UIIcon(Icons.MATERIAL, (b) ->
        {
            UITexturePicker.open(this.getContext(), this.form.texture.get(), (l) -> this.form.texture.set(l));
        });
        this.pick.tooltip(UIKeys.FORMS_EDITORS_BILLBOARD_PICK_TEXTURE);
        this.pick.h(UIConstants.CONTROL_HEIGHT);
        this.billboard = new UIToggle(UIKeys.FORMS_EDITORS_BILLBOARD_TITLE, false, (b) -> this.setValue(this.form.billboard, b.getValue()));
        this.animate(this.billboard, () -> this.form.billboard);
        this.linear = new UIToggle(UIKeys.TEXTURES_LINEAR, false, (b) -> this.setValue(this.form.linear, b.getValue()));
        this.animate(this.linear, () -> this.form.linear);
        this.mipmap = new UIToggle(UIKeys.TEXTURES_MIPMAP, false, (b) -> this.setValue(this.form.mipmap, b.getValue()));
        this.animate(this.mipmap, () -> this.form.mipmap);
        this.openCrop = new UIButton(UIKeys.FORMS_EDITORS_BILLBOARD_EDIT_CROP, (b) ->
        {
            UIOverlay.addOverlay(this.getContext(), new UICropOverlayPanel(this.form.texture.get(), this.form.crop.get()), 0.5F, 0.5F);
        });
        this.resizeCrop = new UIToggle(UIKeys.FORMS_EDITORS_BILLBOARD_RESIZE_CROP, false, (b) -> this.form.resizeCrop.set(b.getValue()));
        this.color = new UIColor((value) -> this.setValue(this.form.color, Color.rgba(value))).direction(Direction.LEFT).withAlpha();
        this.animate(this.color, () -> this.form.color);

        this.offsetX = new UITrackpad((value) -> this.setValue(this.form.offsetX, value.floatValue()));
        this.offsetX.tooltip(UIKeys.FORMS_EDITORS_BILLBOARD_OFFSET_X);
        this.animate(this.offsetX, () -> this.form.offsetX);
        this.offsetY = new UITrackpad((value) -> this.setValue(this.form.offsetY, value.floatValue()));
        this.offsetY.tooltip(UIKeys.FORMS_EDITORS_BILLBOARD_OFFSET_Y);
        this.animate(this.offsetY, () -> this.form.offsetY);
        this.rotation = new UITrackpad((value) -> this.setValue(this.form.rotation, value.floatValue()));
        this.rotation.tooltip(UIKeys.FORMS_EDITORS_BILLBOARD_ROTATION);
        this.animate(this.rotation, () -> this.form.rotation);

        this.shading = new UIToggle(UIKeys.FORMS_EDITORS_BILLBOARD_SHADING, false, (b) -> this.setValue(this.form.shading, b.getValue()));
        this.animate(this.shading, () -> this.form.shading);

        this.options.add(UI.row(this.pick, this.color), this.billboard, this.linear, this.mipmap);
        this.options.add(UI.label(UIKeys.FORMS_EDITORS_BILLBOARD_CROP).marginTop(UIConstants.SECTION_GAP), this.openCrop, this.resizeCrop);
        this.options.add(UI.label(UIKeys.FORMS_EDITORS_BILLBOARD_UV_SHIFT).marginTop(UIConstants.SECTION_GAP), UI.row(this.offsetX, this.offsetY), this.rotation, this.shading);
    }

    @Override
    public void startEdit(BillboardForm form)
    {
        super.startEdit(form);

        this.billboard.setValue(form.billboard.get());
        this.linear.setValue(form.linear.get());
        this.mipmap.setValue(form.mipmap.get());

        this.resizeCrop.setValue(form.resizeCrop.get());
        this.color.setColor(form.color.get().getARGBColor());

        this.offsetX.setValue(form.offsetX.get());
        this.offsetY.setValue(form.offsetY.get());
        this.rotation.setValue(form.rotation.get());

        this.shading.setValue(form.shading.get());
    }
}