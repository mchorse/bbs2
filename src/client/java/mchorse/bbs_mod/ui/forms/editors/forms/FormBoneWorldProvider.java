package mchorse.bbs_mod.ui.forms.editors.forms;

import mchorse.bbs_mod.ui.forms.editors.IFormEditorHost;
import mchorse.bbs_mod.ui.utils.IWorldTransformProvider;
import org.joml.Matrix4f;
public class FormBoneWorldProvider implements IWorldTransformProvider
{
    private final UIForm<?> form;

    public FormBoneWorldProvider(UIForm<?> form)
    {
        this.form = form;
    }

    @Override
    public boolean getWorldMatrix(Matrix4f out)
    {
        IFormEditorHost editor = this.form.editor;
        String bone = this.form.getGizmoBonePath();

        if (editor == null || bone == null || this.form.getGizmoProperty() == null)
        {
            return false;
        }

        Matrix4f matrix = this.form.getOriginMatrix(editor.getSamplingTick());

        if (matrix == null)
        {
            return false;
        }

        out.set(matrix);

        return true;
    }
}
