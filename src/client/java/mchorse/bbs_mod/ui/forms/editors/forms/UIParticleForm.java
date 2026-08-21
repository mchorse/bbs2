package mchorse.bbs_mod.ui.forms.editors.forms;

import mchorse.bbs_mod.forms.forms.ParticleForm;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.editors.panels.UIParticleFormPanel;
import mchorse.bbs_mod.ui.utils.icons.Icons;

public class UIParticleForm extends UIForm<ParticleForm>
{
    private UIParticleFormPanel particleFormPanel;

    public UIParticleForm()
    {
        super();

        this.particleFormPanel = new UIParticleFormPanel(this);
        this.defaultPanel = this.particleFormPanel;

        this.registerPanel(this.defaultPanel, UIKeys.FORMS_EDITORS_PARTICLE_TITLE, Icons.PARTICLE).helpKey("form_editor.particle");
        this.registerDefaultPanels();

        this.defaultPanel.keys().register(Keys.FORMS_PICK_TEXTURE, () ->
        {
            if (this.view != this.particleFormPanel)
            {
                this.setPanel(this.particleFormPanel);
            }

            this.particleFormPanel.pick.clickItself();
        });
    }
}
