package mchorse.bbs_mod.ui.forms.editors.panels;

import mchorse.bbs_mod.forms.forms.VanillaParticleForm;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.forms.editors.utils.UIParticleSettings;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.UI;

public class UIVanillaParticleFormPanel extends UIFormPanel<VanillaParticleForm>
{
    public UIParticleSettings settings;
    public UIToggle paused;
    public UIToggle local;
    public UITrackpad velocity;
    public UITrackpad count;
    public UITrackpad frequency;
    public UITrackpad scatteringYaw;
    public UITrackpad scatteringPitch;
    public UITrackpad offsetX;
    public UITrackpad offsetY;
    public UITrackpad offsetZ;

    public UIVanillaParticleFormPanel(UIForm editor)
    {
        super(editor);

        this.settings = new UIParticleSettings();
        this.paused = new UIToggle(UIKeys.FORMS_EDITORS_VANILLA_PARTICLE_PAUSED, (b) -> this.setValue(this.form.paused, b.getValue()));
        this.animate(this.paused, () -> this.form.paused);
        this.local = new UIToggle(UIKeys.FORMS_EDITORS_VANILLA_PARTICLE_LOCAL, (b) -> this.setValue(this.form.local, b.getValue()));
        this.animate(this.local, () -> this.form.local);
        this.velocity = new UITrackpad((v) -> this.setValue(this.form.velocity, v.floatValue()));
        this.animate(this.velocity, () -> this.form.velocity);
        this.count = new UITrackpad((v) -> this.setValue(this.form.count, v.intValue())).integer();
        this.count.tooltip(UIKeys.FORMS_EDITORS_VANILLA_PARTICLE_COUNT);
        this.animate(this.count, () -> this.form.count);
        this.frequency = new UITrackpad((v) -> this.setValue(this.form.frequency, v.intValue())).integer();
        this.frequency.tooltip(UIKeys.FORMS_EDITORS_VANILLA_PARTICLE_FREQUENCY);
        this.animate(this.frequency, () -> this.form.frequency);
        this.scatteringYaw = new UITrackpad((v) -> this.setValue(this.form.scatteringYaw, v.floatValue()));
        this.scatteringYaw.tooltip(UIKeys.FORMS_EDITORS_VANILLA_PARTICLE_HORIZONTAL);
        this.animate(this.scatteringYaw, () -> this.form.scatteringYaw);
        this.scatteringPitch = new UITrackpad((v) -> this.setValue(this.form.scatteringPitch, v.floatValue()));
        this.scatteringPitch.tooltip(UIKeys.FORMS_EDITORS_VANILLA_PARTICLE_VERTICAL);
        this.animate(this.scatteringPitch, () -> this.form.scatteringPitch);
        this.offsetX = new UITrackpad((v) -> this.setValue(this.form.offsetX, v.floatValue()));
        this.offsetX.tooltip(UIKeys.GENERAL_X);
        this.animate(this.offsetX, () -> this.form.offsetX);
        this.offsetY = new UITrackpad((v) -> this.setValue(this.form.offsetY, v.floatValue()));
        this.offsetY.tooltip(UIKeys.GENERAL_Y);
        this.animate(this.offsetY, () -> this.form.offsetY);
        this.offsetZ = new UITrackpad((v) -> this.setValue(this.form.offsetZ, v.floatValue()));
        this.offsetZ.tooltip(UIKeys.GENERAL_Z);
        this.animate(this.offsetZ, () -> this.form.offsetZ);

        this.options.add(this.settings, this.paused.marginTop(UIConstants.SECTION_GAP), this.local, UI.label(UIKeys.FORMS_EDITORS_VANILLA_PARTICLE_VELOCITY).marginTop(UIConstants.SECTION_GAP), this.velocity);
        this.options.add(UI.label(UIKeys.FORMS_EDITORS_VANILLA_PARTICLE_EMISSION).marginTop(UIConstants.SECTION_GAP), this.count, this.frequency);
        this.options.add(UI.label(UIKeys.FORMS_EDITORS_VANILLA_PARTICLE_SCATTER).marginTop(UIConstants.SECTION_GAP), this.scatteringYaw, this.scatteringPitch);
        this.options.add(UI.label(UIKeys.FORMS_EDITORS_VANILLA_PARTICLE_OFFSET).marginTop(UIConstants.SECTION_GAP), this.offsetX, this.offsetY, this.offsetZ);
    }

    @Override
    public void startEdit(VanillaParticleForm form)
    {
        super.startEdit(form);

        this.settings.setSettings(form.settings.get());
        this.paused.setValue(form.paused.get());
        this.local.setValue(form.local.get());
        this.velocity.setValue(form.velocity.get());
        this.count.setValue(form.count.get());
        this.frequency.setValue(form.frequency.get());
        this.scatteringYaw.setValue(form.scatteringYaw.get());
        this.scatteringPitch.setValue(form.scatteringPitch.get());
        this.offsetX.setValue(form.offsetX.get());
        this.offsetY.setValue(form.offsetY.get());
        this.offsetZ.setValue(form.offsetZ.get());
    }
}