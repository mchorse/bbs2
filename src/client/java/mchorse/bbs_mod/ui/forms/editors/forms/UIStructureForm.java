package mchorse.bbs_mod.ui.forms.editors.forms;

import mchorse.bbs_mod.forms.forms.StructureForm;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.editors.panels.UIStructureFormPanel;
import mchorse.bbs_mod.ui.utils.icons.Icons;

public class UIStructureForm extends UIForm<StructureForm>
{
    private UIStructureFormPanel formPanel;

    public UIStructureForm()
    {
        super();

        this.formPanel = new UIStructureFormPanel(this);
        this.defaultPanel = this.formPanel;

        this.registerPanel(this.formPanel, UIKeys.FORMS_EDITORS_STRUCTURE_TITLE, Icons.STRUCTURE).helpKey("form_editor.structure");
        this.registerDefaultPanels();
    }
}
