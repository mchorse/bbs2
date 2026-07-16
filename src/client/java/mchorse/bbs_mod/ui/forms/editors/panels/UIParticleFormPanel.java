package mchorse.bbs_mod.ui.forms.editors.panels;

import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.ParticleForm;
import mchorse.bbs_mod.forms.renderers.ParticleFormRenderer;
import mchorse.bbs_mod.particles.emitter.ParticleEmitter;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITexturePicker;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;

public class UIParticleFormPanel extends UIFormPanel<ParticleForm>
{
    public UIButton pick;
    public UIToggle paused;
    public UITrackpad[] users;

    public UIParticleFormPanel(UIForm editor)
    {
        super(editor);

        this.pick = new UIButton(UIKeys.FORMS_EDITORS_BILLBOARD_PICK_TEXTURE, (b) -> this.pickTexture());

        this.paused = new UIToggle(UIKeys.FORMS_EDITORS_PARTICLE_PAUSED, (b) -> this.setValue(this.form.paused, b.getValue()));
        this.animate(this.paused, () -> this.form.paused);

        this.users = new UITrackpad[6];

        for (int i = 0; i < this.users.length; i++)
        {
            final int index = i;

            UITrackpad user = new UITrackpad((v) -> this.setValue(this.user(index), v.floatValue()));

            user.tooltip(UIKeys.FORMS_EDITORS_PARTICLE_USER.format(index + 1));
            this.animate(user, () -> this.user(index));

            this.users[i] = user;
        }

        this.options.add(this.pick, this.paused);
        this.options.add(UI.label(UIKeys.FORMS_EDITORS_PARTICLE_USER_VARIABLES).marginTop(UIConstants.SECTION_GAP));
        this.options.add(UI.row(this.users[0], this.users[1]), UI.row(this.users[2], this.users[3]), UI.row(this.users[4], this.users[5]));
    }

    /* The six user variables are separate fields on the form (feeding the effect's
     * variable.emitter_user_1..6 expressions), so resolve the one for a given index
     * to address them by index in both the edit callback and the animate decoration */
    private ValueFloat user(int index)
    {
        switch (index)
        {
            case 0: return this.form.user1;
            case 1: return this.form.user2;
            case 2: return this.form.user3;
            case 3: return this.form.user4;
            case 4: return this.form.user5;
            default: return this.form.user6;
        }
    }

    private void pickTexture()
    {
        Link texture = this.form.texture.get();
        ParticleEmitter emitter = ((ParticleFormRenderer) FormUtilsClient.getRenderer(this.form)).getEmitter();

        /* Open the picker on the effect's own texture when no override was chosen yet,
         * so it starts from what's actually being rendered */
        if (emitter != null && texture == null)
        {
            texture = emitter.scheme.texture;
        }

        UITexturePicker.open(this.getContext(), texture, (l) -> this.form.texture.set(l));
    }

    @Override
    public void startEdit(ParticleForm form)
    {
        super.startEdit(form);

        this.paused.setValue(form.paused.get());

        for (int i = 0; i < this.users.length; i++)
        {
            this.users[i].setValue(this.user(i).get());
        }
    }
}
