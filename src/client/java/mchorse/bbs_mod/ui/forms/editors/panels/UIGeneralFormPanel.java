package mchorse.bbs_mod.ui.forms.editors.panels;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UIKeybind;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.keys.KeyCombo;

public class UIGeneralFormPanel extends UIFormPanel<Form>
{
    public UIKeybind hotkey;

    public UIToggle visible;
    public UIToggle pickable;

    public UIToggle lighting;
    public UIToggle shaderShadow;
    public UIToggle additiveColor;
    public UITrackpad uiScale;
    public UITextbox name;
    public UIPropTransform transform;

    public UIToggle hitbox;
    public UITrackpad hitboxWidth;
    public UITrackpad hitboxHeight;
    public UITrackpad hitboxSneakMultiplier;
    public UITrackpad hitboxEyeHeight;

    public UITrackpad hp;
    public UITrackpad speed;
    public UITrackpad stepHeight;

    public UIGeneralFormPanel(UIForm editor)
    {
        super(editor);

        this.hotkey = new UIKeybind((combo) ->
        {
            this.form.hotkey.set(combo.keys.isEmpty() ? 0 : combo.keys.get(0));
        });
        this.hotkey.single().tooltip(UIKeys.FORMS_EDITORS_GENERAL_HOTKEY);
        this.sync(this.hotkey, () -> this.form.hotkey, () -> this.hotkey.reading, (value) -> this.hotkey.setKeyCombo(new KeyCombo(IKey.EMPTY, value)));

        this.visible = new UIToggle(UIKeys.FORMS_EDITORS_GENERAL_VISIBLE, (b) -> this.setValue(this.form.visible, b.getValue()));
        this.animate(this.visible, () -> this.form.visible);
        this.pickable = new UIToggle(UIKeys.FORMS_EDITORS_GENERAL_PICKABLE, (b) -> this.setValue(this.form.pickable, b.getValue()));
        this.pickable.tooltip(UIKeys.FORMS_EDITORS_GENERAL_PICKABLE_TOOLTIP);
        this.animate(this.pickable, () -> this.form.pickable);
        this.lighting = new UIToggle(UIKeys.FORMS_EDITORS_GENERAL_LIGHTING, (b) -> this.setValue(this.form.lighting, b.getValue() ? 1F : 0F));
        this.lighting.tooltip(UIKeys.FORMS_EDITORS_GENERAL_LIGHTING_TOOLTIP);
        this.animate(this.lighting, () -> this.form.lighting, () -> false, (value) -> this.lighting.setValue(value.floatValue() > 0F));
        this.shaderShadow = new UIToggle(UIKeys.FORMS_EDITORS_GENERAL_SHADER_SHADOW, (b) -> this.setValue(this.form.shaderShadow, b.getValue()));
        this.animate(this.shaderShadow, () -> this.form.shaderShadow);
        this.additiveColor = new UIToggle(UIKeys.FORMS_EDITORS_ADDITIVE_COLOR, (b) -> this.setValue(this.form.additiveColor, b.getValue()));
        this.animate(this.additiveColor, () -> this.form.additiveColor);
        this.uiScale = new UITrackpad((v) -> this.form.uiScale.set(v.floatValue()));
        this.uiScale.limit(0.01D, 100D);
        this.sync(this.uiScale, () -> this.form.uiScale);
        this.name = new UITextbox(120, (t) -> this.form.name.set(t));
        this.sync(this.name, () -> this.form.name);

        this.transform = new UIPropTransform();
        this.animate(this.transform, () -> this.form.transform);
        this.transform.enableHotkeys();

        this.hitbox = new UIToggle(UIKeys.CAMERA_PANELS_ENABLED, (b) -> this.form.hitbox.set(b.getValue()));
        this.sync(this.hitbox, () -> this.form.hitbox);
        this.hitboxWidth = new UITrackpad((v) -> this.form.hitboxWidth.set(v.floatValue()));
        this.hitboxWidth.limit(0).tooltip(UIKeys.FORMS_EDITORS_GENERAL_HITBOX_WIDTH);
        this.sync(this.hitboxWidth, () -> this.form.hitboxWidth);
        this.hitboxHeight = new UITrackpad((v) -> this.form.hitboxHeight.set(v.floatValue()));
        this.hitboxHeight.limit(0).tooltip(UIKeys.FORMS_EDITORS_GENERAL_HITBOX_HEIGHT);
        this.sync(this.hitboxHeight, () -> this.form.hitboxHeight);
        this.hitboxSneakMultiplier = new UITrackpad((v) -> this.form.hitboxSneakMultiplier.set(v.floatValue()));
        this.hitboxSneakMultiplier.limit(0, 1);
        this.sync(this.hitboxSneakMultiplier, () -> this.form.hitboxSneakMultiplier);
        this.hitboxEyeHeight = new UITrackpad((v) -> this.form.hitboxEyeHeight.set(v.floatValue()));
        this.hitboxEyeHeight.limit(0, 1);
        this.sync(this.hitboxEyeHeight, () -> this.form.hitboxEyeHeight);

        this.hp = new UITrackpad((v) -> this.form.hp.set(v.floatValue()));
        this.hp.limit(1F);
        this.sync(this.hp, () -> this.form.hp);
        this.speed = new UITrackpad((v) -> this.form.speed.set(v.floatValue()));
        this.speed.limit(0F);
        this.sync(this.speed, () -> this.form.speed);
        this.stepHeight = new UITrackpad((v) -> this.form.stepHeight.set(v.floatValue()));
        this.stepHeight.limit(0F);
        this.sync(this.stepHeight, () -> this.form.stepHeight);

        UISection display = new UISection(UIKeys.FORMS_EDITORS_GENERAL_SECTION_DISPLAY);

        display.setExpanded(false);
        display.fields.add(UI.label(UIKeys.FORMS_EDITORS_GENERAL_DISPLAY), this.name, this.hotkey, this.visible, this.pickable, this.lighting, this.shaderShadow, this.additiveColor, UI.label(UIKeys.FORMS_EDITORS_GENERAL_UI_SCALE), this.uiScale);
        display.rememberAs("form_general_display");

        UISection transform = new UISection(UIKeys.FORMS_EDITORS_GENERAL_SECTION_TRANSFORM);

        transform.fields.add(this.transform);
        transform.rememberAs("form_general_transform");

        UISection hitbox = new UISection(UIKeys.FORMS_EDITORS_GENERAL_HITBOX);

        hitbox.setExpanded(false);
        hitbox.fields.add(
            this.hitbox,
            UI.row(this.hitboxWidth, this.hitboxHeight),
            UI.label(UIKeys.FORMS_EDITORS_GENERAL_HITBOX_SNEAK_MULTIPLIER), this.hitboxSneakMultiplier,
            UI.label(UIKeys.FORMS_EDITORS_GENERAL_HITBOX_EYE_HEIGHT), this.hitboxEyeHeight
        );
        hitbox.rememberAs("form_general_hitbox");

        UISection movement = new UISection(UIKeys.FORMS_EDITORS_GENERAL_SECTION_MOVEMENT);

        movement.setExpanded(false);
        movement.fields.add(
            UI.label(UIKeys.FORMS_EDITORS_GENERAL_HP), this.hp,
            UI.label(UIKeys.FORMS_EDITORS_GENERAL_MOVEMENT_SPEED), this.speed.tooltip(UIKeys.FORMS_EDITORS_GENERAL_MOVEMENT_SPEED_TOOLTIP),
            UI.label(UIKeys.FORMS_EDITORS_GENERAL_STEP_HEIGHT), this.stepHeight
        );
        movement.rememberAs("form_general_movement");

        this.options.add(
            display,
            transform,
            hitbox,
            movement
        );
    }

    @Override
    public void startEdit(Form form)
    {
        super.startEdit(form);

        /* The other fields keep themselves fresh through their bindings */
        this.transform.setTransform(form.transform.get());

        this.options.resize();
    }
}
