package mchorse.bbs_mod.ui.model_editor.model.sections;

import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.model_editor.model.UIModelModeEditor;
import mchorse.bbs_mod.ui.model_editor.model.UIModelModeEditor.GizmoTool;
import mchorse.bbs_mod.ui.model_editor.model.UIVector;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.MathUtils;
import org.joml.Matrix3f;
import org.joml.Vector3f;

/**
 * Cube editor: from (origin), size, pivot, rotation and inflate. The scale gizmo
 * grows the actual dimensions (never inflate), symmetric about the box centre;
 * the Translate tool rides the centre along with the pivot, the Pivot tool moves
 * only the rotation centre.
 */
public class UICubeSection extends UIElementSection<ModelCube>
{
    private final UIVector from = new UIVector(this::onFieldChanged);
    private final UIVector size = new UIVector(this::onFieldChanged);
    private final UIVector pivot = new UIVector(this::onFieldChanged);
    private final UIVector rotate = new UIVector(this::onFieldChanged);
    private final UITrackpad inflate = new UITrackpad((v) ->
    {
        if (this.bound != null)
        {
            this.bound.inflate = v.floatValue();
            this.onFieldChanged();
        }
    });
    private final Vector3f baseSize = new Vector3f();
    private final Vector3f baseCenter = new Vector3f();
    private final Vector3f basePivot = new Vector3f();

    public UICubeSection(UIModelModeEditor editor)
    {
        super(editor, UIKeys.MODEL_EDITOR_MODEL_CUBE, "model_editor_model_cube");

        /* editStart snapshots the cube's dimensions so a scale drag grows the size
         * from where it started, about the box centre (see onEditStart). */
        this.gizmo.editStart(this::onEditStart);

        this.inflate.increment(0.1D);

        /* Trailing button on the pivot row: drop the pivot onto the cube's centre */
        UIIcon centerPivot = new UIIcon(Icons.MOVE_TO, (b) -> this.centerPivot());

        centerPivot.tooltip(UIKeys.MODEL_EDITOR_MODEL_CENTER_PIVOT);
        centerPivot.w(20);
        this.pivot.row.add(centerPivot);

        this.section.fields.add(UI.label(UIKeys.MODEL_EDITOR_MODEL_FROM), this.from.row);
        this.section.fields.add(UI.label(UIKeys.MODEL_EDITOR_MODEL_SIZE), this.size.row);
        this.section.fields.add(UI.label(UIKeys.MODEL_EDITOR_MODEL_PIVOT), this.pivot.row);
        this.section.fields.add(UI.label(UIKeys.MODEL_EDITOR_MODEL_ROTATE), this.rotate.row);
        this.section.fields.add(UI.label(UIKeys.MODEL_EDITOR_MODEL_INFLATE), this.inflate);

        /* The UV editor itself lives in the panel's dedicated right sidebar (shown
         * when a cube is selected); the cube section here only carries the geometry
         * fields. See UIModelModeEditor.updateUVSidebar. */
    }

    @Override
    protected void bindRows(ModelCube cube)
    {
        this.from.bind(() -> cube.origin);
        this.size.bind(() -> cube.size);
        this.pivot.bind(() -> cube.pivot);
        this.rotate.bind(() -> cube.rotate);
        this.inflate.setValue(cube.inflate);
    }

    @Override
    protected void syncProxy(ModelCube cube)
    {
        this.proxy.translate.set(cube.pivot);
        this.proxy.rotate.set(
            MathUtils.toRad(cube.rotate.x),
            MathUtils.toRad(cube.rotate.y),
            MathUtils.toRad(cube.rotate.z)
        );
        this.proxy.scale.set(1F, 1F, 1F);
    }

    /**
     * Snapshot the cube's dimensions and anchor when a gizmo gesture begins and
     * reset the proxy scale to 1, so scaling grows the size from its current
     * dimensions about the box centre (see {@link #applyGizmo()}).
     */
    private void onEditStart()
    {
        ModelCube cube = this.bound;

        if (cube != null)
        {
            this.baseSize.set(cube.size);
            this.baseCenter.set(cube.origin).add(cube.size.x * 0.5F, cube.size.y * 0.5F, cube.size.z * 0.5F);
            this.basePivot.set(cube.pivot);
        }

        this.proxy.scale.set(1F, 1F, 1F);
    }
    @Override
    protected void applyGizmo()
    {
        ModelCube cube = this.bound;
        Model model = this.editor.model();

        if (cube == null || model == null)
        {
            return;
        }

        cube.rotate.set(
            MathUtils.toDeg(this.proxy.rotate.x),
            MathUtils.toDeg(this.proxy.rotate.y),
            MathUtils.toDeg(this.proxy.rotate.z)
        );

        /* scale → dimensions, per axis (never inflate) */
        cube.size.set(
            this.baseSize.x * this.proxy.scale.x,
            this.baseSize.y * this.proxy.scale.y,
            this.baseSize.z * this.proxy.scale.z
        );

        cube.pivot.set(this.proxy.translate);

        /* symmetric about the box centre; in the Translate tool the centre rides
         * along with the pivot so the whole box moves, in the Pivot tool it stays */
        Vector3f center = new Vector3f(this.baseCenter);

        if (this.editor.getTool() == GizmoTool.TRANSLATE)
        {
            center.add(
                this.proxy.translate.x - this.basePivot.x,
                this.proxy.translate.y - this.basePivot.y,
                this.proxy.translate.z - this.basePivot.z
            );
        }

        cube.origin.set(
            center.x - cube.size.x * 0.5F,
            center.y - cube.size.y * 0.5F,
            center.z - cube.size.z * 0.5F
        );

        this.editor.maintainBoxUV(cube);
        cube.generateQuads(model.textureWidth, model.textureHeight);
        this.editor.panel.geometryChanged();

        this.refreshRows();
    }

    @Override
    protected void refreshRows()
    {
        this.from.refresh();
        this.size.refresh();
        this.pivot.refresh();
        this.rotate.refresh();
    }

    private void onFieldChanged()
    {
        Model model = this.editor.model();

        if (model == null || this.bound == null)
        {
            return;
        }

        this.editor.maintainBoxUV(this.bound);
        this.bound.generateQuads(model.textureWidth, model.textureHeight);
        this.editor.panel.geometryChanged();
        this.resyncProxy();
    }

    private void centerPivot()
    {
        ModelCube cube = this.bound;

        if (cube == null)
        {
            return;
        }

        Vector3f half = new Vector3f(cube.size).mul(0.5F);
        Vector3f offset = new Vector3f(cube.origin).add(half).sub(cube.pivot);

        new Matrix3f()
            .rotateZ(MathUtils.toRad(cube.rotate.z))
            .rotateY(MathUtils.toRad(cube.rotate.y))
            .rotateX(MathUtils.toRad(cube.rotate.x))
            .transform(offset);

        cube.pivot.add(offset);
        cube.origin.set(cube.pivot).sub(half);

        this.from.refresh();
        this.pivot.refresh();
        this.onFieldChanged();
    }
}
