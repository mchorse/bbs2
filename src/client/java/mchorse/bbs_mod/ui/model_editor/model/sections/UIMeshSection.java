package mchorse.bbs_mod.ui.model_editor.model.sections;

import mchorse.bbs_mod.cubic.data.model.ModelMesh;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.model_editor.model.UIModelModeEditor;
import mchorse.bbs_mod.ui.model_editor.model.UIModelModeEditor.GizmoTool;
import mchorse.bbs_mod.ui.model_editor.model.UIVector;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.utils.MathUtils;
import org.joml.Vector3f;

/**
 * Mesh editor: origin, rotation and material. The gizmo moves the whole mesh
 * (origin + baked vertices) in the Translate tool, or just its origin (the
 * rotation centre) in the Pivot tool; the numeric Origin row always moves the
 * origin alone. External meshes are never bound here (they aren't editable).
 */
public class UIMeshSection extends UIElementSection<ModelMesh>
{
    private final UIVector origin = new UIVector(this::onFieldChanged);
    private final UIVector rotate = new UIVector(this::onFieldChanged);
    private final UITextbox material = new UITextbox(1000, (value) ->
    {
        if (this.bound != null && !this.bound.external)
        {
            this.bound.material = value;
            this.onFieldChanged();
        }
    });

    public UIMeshSection(UIModelModeEditor editor)
    {
        super(editor, UIKeys.MODEL_EDITOR_MODEL_MESH, "model_editor_model_mesh");

        this.section.fields.add(UI.label(UIKeys.MODEL_EDITOR_MODEL_ORIGIN), this.origin.row);
        this.section.fields.add(UI.label(UIKeys.MODEL_EDITOR_MODEL_ROTATE), this.rotate.row);
        this.section.fields.add(UI.label(UIKeys.MODEL_EDITOR_MODEL_MATERIAL), this.material);
    }

    @Override
    protected void bindRows(ModelMesh mesh)
    {
        this.origin.bind(() -> mesh.origin);
        this.rotate.bind(() -> mesh.rotate);
        this.material.setText(mesh.material);
    }

    @Override
    protected void syncProxy(ModelMesh mesh)
    {
        this.proxy.translate.set(mesh.origin);
        this.proxy.rotate.set(
            MathUtils.toRad(mesh.rotate.x),
            MathUtils.toRad(mesh.rotate.y),
            MathUtils.toRad(mesh.rotate.z)
        );
        /* meshes carry no scale; keep the proxy's inert (the old code reset it at bind) */
        this.proxy.scale.set(1F, 1F, 1F);
    }

    @Override
    protected void applyGizmo()
    {
        ModelMesh mesh = this.bound;

        if (mesh == null || mesh.external)
        {
            return;
        }

        if (this.editor.getTool() == GizmoTool.TRANSLATE)
        {
            Vector3f delta = new Vector3f(this.proxy.translate).sub(mesh.origin);

            this.editor.translateMesh(mesh, delta);
        }
        else
        {
            mesh.origin.set(this.proxy.translate);
        }

        mesh.rotate.set(
            MathUtils.toDeg(this.proxy.rotate.x),
            MathUtils.toDeg(this.proxy.rotate.y),
            MathUtils.toDeg(this.proxy.rotate.z)
        );

        this.editor.panel.geometryChanged();
        this.refreshRows();
    }

    @Override
    protected void refreshRows()
    {
        this.origin.refresh();
        this.rotate.refresh();
    }

    /** A numeric field changed: notify the document and keep the gizmo proxy in step. */
    private void onFieldChanged()
    {
        if (this.bound == null || this.bound.external)
        {
            return;
        }

        this.editor.panel.geometryChanged();
        this.resyncProxy();
    }
}
