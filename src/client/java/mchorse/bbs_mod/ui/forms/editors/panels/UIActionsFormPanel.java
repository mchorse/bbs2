package mchorse.bbs_mod.ui.forms.editors.panels;

import mchorse.bbs_mod.cubic.animation.ActionsConfig;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.forms.values.ValueActionsConfig;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.utils.pose.UIActionsConfigEditor;

public class UIActionsFormPanel extends UIFormPanel<ModelForm>
{
    public UIActionsConfigEditor editor;

    public UIActionsFormPanel(UIForm editor)
    {
        super(editor);

        this.editor = new UIActionsConfigEditor(this::getFieldBinding, this::actionsProperty, this::resetAnimator);
        this.editor.setUndoId("model_action_editor");
        this.editor.animations.list.expandUntil(this.editor);

        this.options.add(this.editor);
    }

    private ValueActionsConfig actionsProperty()
    {
        return this.form == null ? null : this.form.actions;
    }

    private void resetAnimator()
    {
        if (this.form != null)
        {
            ((ModelFormRenderer) FormUtilsClient.getRenderer(this.form)).resetAnimator();
        }
    }

    @Override
    public void startEdit(ModelForm form)
    {
        super.startEdit(form);

        this.editor.setConfigs(form);
    }

    @Override
    public void finishEdit()
    {
        super.finishEdit();

        ActionsConfig.removeDefaultActions(this.form.actions.get().actions);
    }
}