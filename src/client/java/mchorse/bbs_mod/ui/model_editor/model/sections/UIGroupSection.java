package mchorse.bbs_mod.ui.model_editor.model.sections;

import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.data.model.ModelMesh;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.model_editor.model.UIModelModeEditor;
import mchorse.bbs_mod.ui.model_editor.model.UIModelModeEditor.GizmoTool;
import mchorse.bbs_mod.ui.model_editor.model.UIVector;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.pose.Transform;
import org.joml.Vector3f;

/**
 * Group editor: position, pivot, rotation and scale. Unlike the cube and mesh
 * it exposes both translate behaviours as numeric rows — the Position row (and
 * the Translate tool) move the whole subtree, baking the delta into every
 * descendant's geometry, while the Pivot row (and the Pivot tool) move only the
 * rotation centre. Groups also carry a real scale, so their proxy keeps it.
 */
public class UIGroupSection extends UIElementSection<ModelGroup>
{
    private final UIVector position = new UIVector(this::onPositionChanged);
    private final UIVector pivot = new UIVector(this::onPivotChanged);
    private final UIVector rotate = new UIVector(this::onRotateOrScaleChanged);
    private final UIVector scale = new UIVector(this::onRotateOrScaleChanged);

    /** Scratch anchor the Position row edits (it moves the subtree by the delta from the pivot). */
    private final Vector3f positionValue = new Vector3f();

    public UIGroupSection(UIModelModeEditor editor)
    {
        super(editor, UIKeys.MODEL_EDITOR_MODEL_GROUP, "model_editor_model_group");

        this.scale.increment(0.1D);

        /* Trailing button on the pivot row: drop the pivot onto the average of the
         * group's children's pivots (child groups, cubes and meshes) */
        UIIcon centerPivot = new UIIcon(Icons.MOVE_TO, (b) -> this.centerPivot());

        centerPivot.tooltip(UIKeys.MODEL_EDITOR_MODEL_CENTER_PIVOT_CHILDREN);
        centerPivot.w(20);
        this.pivot.row.add(centerPivot);

        this.section.fields.add(UI.label(UIKeys.MODEL_EDITOR_MODEL_POSITION), this.position.row);
        this.section.fields.add(UI.label(UIKeys.MODEL_EDITOR_MODEL_PIVOT), this.pivot.row);
        this.section.fields.add(UI.label(UIKeys.MODEL_EDITOR_MODEL_ROTATE), this.rotate.row);
        this.section.fields.add(UI.label(UIKeys.MODEL_EDITOR_CONFIG_SCALE), this.scale.row);
    }

    @Override
    protected void bindRows(ModelGroup group)
    {
        /* Position and Pivot both display the pivot (initial.translate); the Position
         * row edits a scratch anchor and moves the subtree by the delta, the Pivot row
         * edits the pivot directly */
        this.positionValue.set(group.initial.translate);
        this.position.bind(() -> this.positionValue);
        this.pivot.bind(() -> group.initial.translate);
        this.rotate.bind(() -> group.initial.rotate);
        this.scale.bind(() -> group.initial.scale);
    }

    @Override
    protected void syncProxy(ModelGroup group)
    {
        this.proxy.translate.set(group.initial.translate);
        this.proxy.scale.set(group.initial.scale);
        this.proxy.rotate.set(
            MathUtils.toRad(group.initial.rotate.x),
            MathUtils.toRad(group.initial.rotate.y),
            MathUtils.toRad(group.initial.rotate.z)
        );
    }

    /**
     * Sync a gizmo/hotkey edit back onto the bound group's initial transform.
     * Rotation and scale apply directly (converted back to degrees); translation
     * depends on the active tool — Translate moves the whole subtree (baking the
     * delta into every descendant's geometry), Pivot moves only the rotation centre.
     */
    @Override
    protected void applyGizmo()
    {
        ModelGroup group = this.bound;

        if (group == null)
        {
            return;
        }

        Transform initial = group.initial;

        initial.scale.set(this.proxy.scale);
        initial.rotate.set(
            MathUtils.toDeg(this.proxy.rotate.x),
            MathUtils.toDeg(this.proxy.rotate.y),
            MathUtils.toDeg(this.proxy.rotate.z)
        );

        if (this.editor.getTool() == GizmoTool.TRANSLATE)
        {
            Vector3f delta = new Vector3f(this.proxy.translate).sub(initial.translate);

            this.editor.translateSubtree(group, delta);
            this.editor.panel.geometryChanged();
        }
        else
        {
            initial.translate.set(this.proxy.translate);
            this.editor.panel.modelChanged();
        }

        this.refreshRows();
    }

    @Override
    protected void refreshRows()
    {
        if (this.bound == null)
        {
            return;
        }

        this.positionValue.set(this.bound.initial.translate);
        this.position.refresh();
        this.pivot.refresh();
        this.rotate.refresh();
        this.scale.refresh();
    }

    /** Numeric Position edit: move the whole subtree so the pivot reaches the typed value. */
    private void onPositionChanged()
    {
        if (this.bound == null)
        {
            return;
        }

        Vector3f delta = new Vector3f(this.positionValue).sub(this.bound.initial.translate);

        if (delta.x != 0F || delta.y != 0F || delta.z != 0F)
        {
            this.editor.translateSubtree(this.bound, delta);
        }

        this.pivot.refresh();
        this.resyncProxy();
        this.editor.panel.geometryChanged();
    }

    /** Numeric Pivot edit: move only the rotation centre (the trackpad wrote it into initial.translate). */
    private void onPivotChanged()
    {
        if (this.bound == null)
        {
            return;
        }

        this.positionValue.set(this.bound.initial.translate);
        this.position.refresh();
        this.resyncProxy();
        this.editor.panel.modelChanged();
    }

    /** Numeric Rotate or Scale edit: both just re-sync the proxy and mark the model changed. */
    private void onRotateOrScaleChanged()
    {
        if (this.bound == null)
        {
            return;
        }

        this.resyncProxy();
        this.editor.panel.modelChanged();
    }

    /**
     * Move the group's pivot (rotation centre) onto the average of its direct
     * children's pivots — child groups' pivots, cube pivots and mesh origins. Like
     * the cube's centre-pivot this only relocates the rotation centre; it doesn't
     * move the geometry.
     */
    private void centerPivot()
    {
        ModelGroup group = this.bound;

        if (group == null)
        {
            return;
        }

        Vector3f sum = new Vector3f();
        int count = 0;

        for (ModelGroup child : group.children)
        {
            sum.add(child.initial.translate);
            count++;
        }

        for (ModelCube cube : group.cubes)
        {
            sum.add(cube.pivot);
            count++;
        }

        for (ModelMesh mesh : group.meshes)
        {
            sum.add(mesh.origin);
            count++;
        }

        if (count == 0)
        {
            return;
        }

        group.initial.translate.set(sum.div(count));

        this.refreshRows();
        this.resyncProxy();
        this.editor.panel.modelChanged();
    }
}
