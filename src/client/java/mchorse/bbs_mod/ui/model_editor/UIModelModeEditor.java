package mchorse.bbs_mod.ui.model_editor;

import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.data.model.ModelMesh;
import mchorse.bbs_mod.cubic.editor.ModelEditorData;
import mchorse.bbs_mod.cubic.editor.ModelFormat;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.UIGizmoTransformEditor;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIStringList;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.overlay.UILabelOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIPromptOverlayPanel;
import mchorse.bbs_mod.ui.utils.Label;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.pose.Transform;
import org.joml.Matrix3f;
import org.joml.Vector2f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Model mode's sidebar: one outliner tree over the whole model — groups
 * with their cubes and meshes nested under them — plus property editors for
 * whichever row is picked. Structural operations (add/remove/rename/reparent
 * groups, add/remove cubes, move meshes) live in the tree's context menu.
 *
 * <p>For OBJ and VOX models only the hierarchy and group transforms are
 * editable; their meshes come from the source file and stay locked.</p>
 */
public class UIModelModeEditor extends UIScrollView
{
    private final UIModelEditorPanel panel;

    private UIStringList tree;

    /* Group properties: the transform editor works on a radians-domain proxy
     * (group transforms store rotation in degrees), synced back on every edit */
    private UISection groupSection;
    private UIPropTransform groupTransform;
    private final Transform groupProxy = new Transform();
    private ModelGroup boundGroup;

    /* Cube properties. The gizmo drives an invisible transform controller (the
     * numeric fields double as its readout); translate moves the whole cube,
     * rotate spins it about its pivot — both against a proxy synced to the cube. */
    private UISection cubeSection;
    private UIVector cubeFrom;
    private UIVector cubeSize;
    private UIVector cubePivot;
    private UIVector cubeRotate;
    private UITrackpad cubeInflate;
    private UIGizmoTransformEditor cubeTransform;
    private final Transform cubeProxy = new Transform();
    private ModelCube boundCube;
    /** The cube's inflate at the start of a gizmo gesture — scaling grows/shrinks it from here. */
    private float baseInflate;

    /* Mesh properties */
    private UISection meshSection;
    private UIVector meshOrigin;
    private UIVector meshRotate;
    private UITextbox meshMaterial;

    private ModelEditorData data;

    /** What each outliner row stands for, parallel to the list's entries. */
    private final List<Row> rows = new ArrayList<>();

    public UIModelModeEditor(UIModelEditorPanel panel)
    {
        super();

        this.panel = panel;

        this.column(UIConstants.MARGIN).vertical().stretch().scroll().padding(UIConstants.SCROLL_PADDING);
        this.scroll.cancelScrolling().opposite();

        this.createTree();
        this.createGroupSection();
        this.createCubeSection();
        this.createMeshSection();
    }

    /* Construction */

    private void createTree()
    {
        this.tree = new UIStringList((list) -> this.fillProperties());
        this.tree.background().h(UIStringList.DEFAULT_HEIGHT * 14);
        this.tree.context((menu) ->
        {
            Row row = this.getSelectedRow();
            ModelGroup group = row == null ? null : row.group;
            boolean geometry = this.canEditGeometry();

            menu.action(Icons.ADD, UIKeys.MODEL_EDITOR_MODEL_ADD_GROUP, () -> this.addGroup(group));

            if (row == null)
            {
                return;
            }

            if (row.isGroup())
            {
                menu.action(Icons.EDIT, UIKeys.MODEL_EDITOR_MODEL_RENAME_GROUP, () -> this.renameGroup(group));
                menu.action(Icons.UPLOAD, UIKeys.MODEL_EDITOR_MODEL_MOVE_GROUP, () -> this.moveGroup(group));

                if (geometry)
                {
                    menu.action(Icons.BLOCK, UIKeys.MODEL_EDITOR_MODEL_ADD_CUBE, () -> this.addCube(group));
                }

                menu.action(Icons.REMOVE, UIKeys.MODEL_EDITOR_MODEL_REMOVE_GROUP, () -> this.removeGroup(group));
            }

            if (row.cube != null && geometry)
            {
                menu.action(Icons.BLOCK, UIKeys.MODEL_EDITOR_MODEL_ADD_CUBE, () -> this.addCube(group));
                menu.action(Icons.DUPE, UIKeys.MODEL_EDITOR_MODEL_DUPE_CUBE, () -> this.dupeCube(group, row.cube));
                menu.action(Icons.REMOVE, UIKeys.MODEL_EDITOR_MODEL_REMOVE_CUBE, () ->
                {
                    group.cubes.remove(row.cube);
                    this.structureChanged();
                });
            }

            if (row.mesh != null && geometry && !row.mesh.external)
            {
                menu.action(Icons.UPLOAD, UIKeys.MODEL_EDITOR_MODEL_MOVE_MESH, () -> this.moveMesh(group, row.mesh));
                menu.action(Icons.REMOVE, UIKeys.MODEL_EDITOR_MODEL_REMOVE_MESH, () ->
                {
                    group.meshes.remove(row.mesh);
                    this.structureChanged();
                });
            }
        });

        this.add(UI.label(UIKeys.MODEL_EDITOR_MODEL_GROUPS), this.tree);
    }

    private void createGroupSection()
    {
        this.groupTransform = new UIPropTransform();
        this.groupTransform.enableHotkeys();
        this.groupTransform.callbacks(() -> {}, this::groupTransformChanged);
        this.groupTransform.hotkeyDrag(() -> this.panel.renderer.buildGizmoDrag());

        this.groupSection = new UISection(UIKeys.MODEL_EDITOR_MODEL_GROUP);
        this.groupSection.rememberAs("model_editor_model_group");
        this.groupSection.fields.add(this.groupTransform);
    }

    public UIPropTransform getGroupTransform()
    {
        return this.groupTransform;
    }

    /**
     * Sync a proxy edit (gizmo drag, hotkey op or numeric input) back onto the
     * bound group's initial transform, converting rotation back to degrees.
     */
    private void groupTransformChanged()
    {
        if (this.boundGroup == null)
        {
            return;
        }

        Transform initial = this.boundGroup.initial;

        initial.translate.set(this.groupProxy.translate);
        initial.scale.set(this.groupProxy.scale);
        initial.rotate.set(
            MathUtils.toDeg(this.groupProxy.rotate.x),
            MathUtils.toDeg(this.groupProxy.rotate.y),
            MathUtils.toDeg(this.groupProxy.rotate.z)
        );

        this.panel.markDirty();
    }

    /**
     * Snapshot the cube's inflate when a gizmo gesture begins and reset the
     * proxy scale to 1, so scaling grows/shrinks the cube from its current
     * inflate (see {@link #cubeTransformChanged}).
     */
    private void cubeEditStart()
    {
        ModelCube cube = this.getSelectedCube();

        this.baseInflate = cube == null ? 0F : cube.inflate;
        this.cubeProxy.scale.set(1F, 1F, 1F);
    }

    /**
     * Sync a cube gizmo edit back onto the cube. Translate moves the whole cube —
     * the box (origin) follows the pivot so they stay put relative to each other;
     * rotate becomes the cube's own euler (converted back to degrees); scale drives
     * the inflate (cubes have no real scale, so scaling expands/contracts them
     * uniformly, proportional to the cube's size so it feels like scaling).
     */
    private void cubeTransformChanged()
    {
        ModelCube cube = this.boundCube;
        Model model = this.model();

        if (cube == null || model == null)
        {
            return;
        }

        cube.origin.add(
            this.cubeProxy.translate.x - cube.pivot.x,
            this.cubeProxy.translate.y - cube.pivot.y,
            this.cubeProxy.translate.z - cube.pivot.z
        );
        cube.pivot.set(this.cubeProxy.translate);
        cube.rotate.set(
            MathUtils.toDeg(this.cubeProxy.rotate.x),
            MathUtils.toDeg(this.cubeProxy.rotate.y),
            MathUtils.toDeg(this.cubeProxy.rotate.z)
        );

        float averageScale = (this.cubeProxy.scale.x + this.cubeProxy.scale.y + this.cubeProxy.scale.z) / 3F;
        float averageSize = Math.max((cube.size.x + cube.size.y + cube.size.z) / 3F, 1F);

        cube.inflate = this.baseInflate + (averageScale - 1F) * (averageSize * 0.5F);

        cube.generateQuads(model.textureWidth, model.textureHeight);
        this.panel.geometryChanged();

        /* keep the numeric rows in step with the drag */
        this.cubeFrom.refresh();
        this.cubePivot.refresh();
        this.cubeRotate.refresh();
        this.cubeInflate.setValue(cube.inflate);
    }

    private void createCubeSection()
    {
        this.cubeFrom = new UIVector(this::cubeChanged);
        this.cubeSize = new UIVector(this::cubeChanged);
        this.cubePivot = new UIVector(this::cubeChanged);
        this.cubeRotate = new UIVector(this::cubeChanged);
        this.cubeInflate = new UITrackpad((v) ->
        {
            ModelCube cube = this.getSelectedCube();

            if (cube != null)
            {
                cube.inflate = v.floatValue();
                this.cubeChanged();
            }
        });
        this.cubeInflate.increment(0.1D);

        UIButton editUVs = new UIButton(UIKeys.MODEL_EDITOR_UV_EDIT, (b) ->
        {
            Model model = this.model();
            ModelCube cube = this.getSelectedCube();

            if (model != null && cube != null)
            {
                UIOverlay.addOverlay(this.getContext(), new UICubeUVOverlayPanel(this.panel, model, cube));
            }
        });

        /* Trailing button on the pivot row: drop the pivot onto the cube's centre */
        UIIcon centerPivot = new UIIcon(Icons.MOVE_TO, (b) -> this.centerPivot());

        centerPivot.tooltip(UIKeys.MODEL_EDITOR_MODEL_CENTER_PIVOT);
        centerPivot.w(20);
        this.cubePivot.row.add(centerPivot);

        /* Invisible gizmo controller for the selected cube — no trackpads of its
         * own (the numeric rows below show the values); it only ticks the drag,
         * receives G/R + numeric keys and hosts the accept/reject overlay. Gated
         * on a cube being selected so it never fights the group gizmo. */
        this.cubeTransform = new UIGizmoTransformEditor();
        this.cubeTransform.enableHotkeys(() -> this.getSelectedCube() != null);
        this.cubeTransform.callbacks(() -> {}, this::cubeTransformChanged);
        this.cubeTransform.editStart(this::cubeEditStart);
        this.cubeTransform.hotkeyDrag(() -> this.panel.renderer.buildGizmoDrag());
        this.add(this.cubeTransform);

        this.cubeSection = new UISection(UIKeys.MODEL_EDITOR_MODEL_CUBE);
        this.cubeSection.rememberAs("model_editor_model_cube");
        this.cubeSection.fields.add(UI.label(UIKeys.MODEL_EDITOR_MODEL_FROM), this.cubeFrom.row);
        this.cubeSection.fields.add(UI.label(UIKeys.MODEL_EDITOR_MODEL_SIZE), this.cubeSize.row);
        this.cubeSection.fields.add(UI.label(UIKeys.MODEL_EDITOR_MODEL_PIVOT), this.cubePivot.row);
        this.cubeSection.fields.add(UI.label(UIKeys.MODEL_EDITOR_MODEL_ROTATE), this.cubeRotate.row);
        this.cubeSection.fields.add(UI.label(UIKeys.MODEL_EDITOR_MODEL_INFLATE), this.cubeInflate);
        this.cubeSection.fields.add(editUVs);
    }

    private void createMeshSection()
    {
        this.meshOrigin = new UIVector(this::meshChanged);
        this.meshRotate = new UIVector(this::meshChanged);
        this.meshMaterial = new UITextbox(1000, (material) ->
        {
            ModelMesh mesh = this.getSelectedMesh();

            if (mesh != null && !mesh.external)
            {
                mesh.material = material;
                this.meshChanged();
            }
        });

        this.meshSection = new UISection(UIKeys.MODEL_EDITOR_MODEL_MESH);
        this.meshSection.rememberAs("model_editor_model_mesh");
        this.meshSection.fields.add(UI.label(UIKeys.MODEL_EDITOR_MODEL_ORIGIN), this.meshOrigin.row);
        this.meshSection.fields.add(UI.label(UIKeys.MODEL_EDITOR_MODEL_ROTATE), this.meshRotate.row);
        this.meshSection.fields.add(UI.label(UIKeys.MODEL_EDITOR_MODEL_MATERIAL), this.meshMaterial);
    }

    /* Selection accessors */

    private Model model()
    {
        return this.data == null || !(this.data.getModelInstance().getModel() instanceof Model model) ? null : model;
    }

    private boolean canEditGeometry()
    {
        ModelFormat format = this.data == null ? null : this.data.getFormat();

        return format == ModelFormat.BBS || format == ModelFormat.GEO;
    }

    private Row getSelectedRow()
    {
        return CollectionUtils.getSafe(this.rows, this.tree.getIndex());
    }

    /**
     * The selected group, when a group row is picked. Cube and mesh rows
     * return null — the gizmo and viewport picking only deal in groups.
     */
    public ModelGroup getSelectedGroup()
    {
        Row row = this.getSelectedRow();

        return row != null && row.isGroup() ? row.group : null;
    }

    /**
     * The group the gizmo edits within: the selected group, or the owning group
     * of a selected cube (so the cube gizmo can walk to its frame). Mesh rows
     * have no gizmo, so they report none.
     */
    public ModelGroup getGizmoOwnerGroup()
    {
        Row row = this.getSelectedRow();

        return row == null || row.mesh != null ? null : row.group;
    }

    /** The cube the gizmo edits, or null when a group (or nothing) is selected. */
    public ModelCube getGizmoCube()
    {
        return this.getSelectedCube();
    }

    /** The transform controller the viewport gizmo should drive for the current selection. */
    public UIGizmoTransformEditor getActiveTransform()
    {
        return this.getSelectedCube() != null ? this.cubeTransform : this.groupTransform;
    }

    public ModelCube getSelectedCube()
    {
        Row row = this.getSelectedRow();

        return row == null ? null : row.cube;
    }

    private ModelMesh getSelectedMesh()
    {
        Row row = this.getSelectedRow();

        return row == null ? null : row.mesh;
    }

    /* Structural operations */

    private void addGroup(ModelGroup parent)
    {
        this.prompt(UIKeys.MODEL_EDITOR_MODEL_ADD_GROUP, (name) ->
        {
            Model model = this.model();

            if (model == null || name.trim().isEmpty() || model.getGroup(name) != null)
            {
                return;
            }

            ModelGroup group = new ModelGroup(name.trim());

            if (parent != null)
            {
                parent.children.add(group);
            }
            else
            {
                model.topGroups.add(group);
            }

            this.structureChanged();
            this.selectGroup(group.id);
        });
    }

    private void renameGroup(ModelGroup group)
    {
        this.prompt(UIKeys.MODEL_EDITOR_MODEL_RENAME_GROUP, (name) ->
        {
            Model model = this.model();
            String trimmed = name.trim();

            if (model == null || trimmed.isEmpty() || model.getGroup(trimmed) != null)
            {
                return;
            }

            this.data.renameGroup(group.id, trimmed);
            this.panel.markDirty();
            this.fillTree();
            this.selectGroup(trimmed);
        });
    }

    private void removeGroup(ModelGroup group)
    {
        Model model = this.model();

        if (model == null)
        {
            return;
        }

        /* a model with no top level groups can't even load, so the last one stays */
        if (group.parent == null && model.topGroups.size() <= 1)
        {
            return;
        }

        if (group.parent != null)
        {
            group.parent.children.remove(group);
        }
        else
        {
            model.topGroups.remove(group);
        }

        this.structureChanged();
    }

    private void moveGroup(ModelGroup group)
    {
        Model model = this.model();

        if (model == null)
        {
            return;
        }

        List<Label<String>> labels = new ArrayList<>();

        labels.add(new Label<>(UIKeys.MODEL_EDITOR_MODEL_TOP_LEVEL, ""));

        for (String key : model.getGroupKeysInHierarchyOrder())
        {
            /* a group can't become a child of itself or of its own subtree */
            if (!key.equals(group.id) && !model.getAllChildrenKeys(group.id).contains(key))
            {
                labels.add(new Label<>(IKey.raw(key), key));
            }
        }

        UILabelOverlayPanel<String> panel = new UILabelOverlayPanel<>(UIKeys.MODEL_EDITOR_MODEL_MOVE_GROUP, labels, (label) ->
        {
            ModelGroup target = label.value.isEmpty() ? null : model.getGroup(label.value);

            if (group.parent != null)
            {
                group.parent.children.remove(group);
            }
            else
            {
                model.topGroups.remove(group);
            }

            if (target != null)
            {
                target.children.add(group);
            }
            else
            {
                model.topGroups.add(group);
            }

            this.structureChanged();
            this.selectGroup(group.id);
        });

        UIOverlay.addOverlay(this.getContext(), panel);
    }

    private void addCube(ModelGroup group)
    {
        Model model = this.model();

        if (model == null || group == null)
        {
            return;
        }

        ModelCube cube = new ModelCube();

        cube.origin.set(-4F, 0F, -4F);
        cube.size.set(8F, 8F, 8F);
        cube.setupBoxUV(new Vector2f(0F, 0F), false);
        cube.generateQuads(model.textureWidth, model.textureHeight);

        group.cubes.add(cube);
        this.structureChanged();
        this.selectElement(cube, null);
    }

    private void dupeCube(ModelGroup group, ModelCube cube)
    {
        Model model = this.model();

        if (model == null)
        {
            return;
        }

        ModelCube copy = new ModelCube();

        copy.fromData(cube.toData());
        copy.generateQuads(model.textureWidth, model.textureHeight);

        group.cubes.add(copy);
        this.structureChanged();
        this.selectElement(copy, null);
    }

    private void moveMesh(ModelGroup group, ModelMesh mesh)
    {
        Model model = this.model();

        if (model == null)
        {
            return;
        }

        List<Label<String>> labels = new ArrayList<>();

        for (String key : model.getGroupKeysInHierarchyOrder())
        {
            if (!key.equals(group.id))
            {
                labels.add(new Label<>(IKey.raw(key), key));
            }
        }

        UILabelOverlayPanel<String> panel = new UILabelOverlayPanel<>(UIKeys.MODEL_EDITOR_MODEL_MOVE_MESH, labels, (label) ->
        {
            ModelGroup target = model.getGroup(label.value);

            if (target != null)
            {
                group.meshes.remove(mesh);
                target.meshes.add(mesh);
                this.structureChanged();
                this.selectElement(null, mesh);
            }
        });

        UIOverlay.addOverlay(this.getContext(), panel);
    }

    private void prompt(IKey title, Consumer<String> callback)
    {
        UIPromptOverlayPanel panel = new UIPromptOverlayPanel(title, UIKeys.MODEL_EDITOR_MODEL_NAME_PROMPT, callback);

        UIOverlay.addOverlay(this.getContext(), panel);
    }

    /* Change plumbing */

    /**
     * A structural change happened (groups or elements added, removed or
     * moved): re-index the model, rebuild render buffers and refresh the tree.
     */
    private void structureChanged()
    {
        Model model = this.model();

        if (model != null)
        {
            model.initialize();
        }

        this.panel.geometryChanged();
        this.fillTree();
    }

    private void cubeChanged()
    {
        Model model = this.model();
        ModelCube cube = this.getSelectedCube();

        if (model != null && cube != null)
        {
            cube.generateQuads(model.textureWidth, model.textureHeight);
            this.panel.geometryChanged();

            /* keep the gizmo proxy in step with numeric edits — otherwise the
             * next gizmo drag snapshots the stale proxy and snaps the cube back,
             * discarding the field change (pivot/rotation are what the proxy holds) */
            this.syncCubeProxy(cube);
        }
    }

    /**
     * Drop the selected cube's pivot onto its centre without moving the cube.
     * The pivot is the rotation centre, so on a rotated cube simply setting it to
     * {@code origin + size/2} would swing the geometry around the old pivot. So
     * the pivot goes to the cube's RENDERED centre ({@code pivot + R·(centre −
     * pivot)}) and the origin is shifted to keep the box exactly where it is —
     * for an unrotated cube (R = identity) this reduces to the plain centre.
     */
    private void centerPivot()
    {
        ModelCube cube = this.getSelectedCube();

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

        this.cubeFrom.refresh();
        this.cubePivot.refresh();
        this.cubeChanged();
    }

    /** Refresh the gizmo proxy from the cube (translate = pivot, rotate = cube's euler). */
    private void syncCubeProxy(ModelCube cube)
    {
        this.cubeProxy.translate.set(cube.pivot);
        this.cubeProxy.rotate.set(
            MathUtils.toRad(cube.rotate.x),
            MathUtils.toRad(cube.rotate.y),
            MathUtils.toRad(cube.rotate.z)
        );
    }

    private void meshChanged()
    {
        ModelMesh mesh = this.getSelectedMesh();

        if (mesh != null && !mesh.external)
        {
            this.panel.geometryChanged();
        }
    }

    /* Filling */

    public void fill(ModelEditorData data)
    {
        this.data = data;

        this.fillTree();
    }

    private void fillTree()
    {
        Row selected = this.getSelectedRow();

        this.tree.clear();
        this.rows.clear();

        Model model = this.model();

        if (model != null)
        {
            for (ModelGroup group : model.topGroups)
            {
                this.fillGroup(group, 0);
            }
        }

        /* try restoring the selection: model objects persist across
         * re-initialization, so identity matching finds the same row */
        if (selected != null)
        {
            for (int i = 0; i < this.rows.size(); i++)
            {
                Row row = this.rows.get(i);

                if (row.group == selected.group && row.cube == selected.cube && row.mesh == selected.mesh)
                {
                    this.tree.setIndex(i);

                    break;
                }
            }
        }

        this.fillProperties();
    }

    private void fillGroup(ModelGroup group, int depth)
    {
        String indent = "· ".repeat(depth);
        String childIndent = "· ".repeat(depth + 1);

        this.rows.add(new Row(group, null, null));
        this.tree.add(indent + group.id);

        for (int i = 0; i < group.cubes.size(); i++)
        {
            this.rows.add(new Row(group, group.cubes.get(i), null));
            this.tree.add(childIndent + UIKeys.MODEL_EDITOR_MODEL_CUBE.get() + " #" + i);
        }

        for (int i = 0; i < group.meshes.size(); i++)
        {
            ModelMesh mesh = group.meshes.get(i);
            String material = mesh.material.isEmpty() ? "" : " (" + mesh.material + ")";
            String external = mesh.external ? " " + UIKeys.MODEL_EDITOR_MODEL_EXTERNAL.get() : "";

            this.rows.add(new Row(group, null, mesh));
            this.tree.add(childIndent + UIKeys.MODEL_EDITOR_MODEL_MESH.get() + " #" + i + material + external);
        }

        for (ModelGroup child : group.children)
        {
            this.fillGroup(child, depth + 1);
        }
    }

    public void selectGroup(String id)
    {
        this.selectRow((row) -> row.isGroup() && row.group.id.equals(id));
    }

    public void selectElement(ModelCube cube, ModelMesh mesh)
    {
        this.selectRow((row) -> cube != null ? row.cube == cube : row.mesh == mesh);
    }

    private void selectRow(Predicate<Row> matcher)
    {
        for (int i = 0; i < this.rows.size(); i++)
        {
            if (matcher.test(this.rows.get(i)))
            {
                this.tree.setIndex(i);
                this.fillProperties();

                return;
            }
        }
    }

    private void fillProperties()
    {
        Row row = this.getSelectedRow();
        ModelGroup group = row != null && row.isGroup() ? row.group : null;
        ModelCube cube = row == null ? null : row.cube;
        ModelMesh mesh = row == null ? null : row.mesh;
        boolean geometry = this.canEditGeometry();

        /* Only the section matching the picked row lives in the sidebar — the
         * others aren't hidden, they're absent, so no blank space is reserved */
        UISection section = null;

        if (group != null)
        {
            section = this.groupSection;
        }
        else if (geometry && cube != null)
        {
            section = this.cubeSection;
        }
        else if (geometry && mesh != null && !mesh.external)
        {
            section = this.meshSection;
        }

        this.remove(this.groupSection);
        this.remove(this.cubeSection);
        this.remove(this.meshSection);

        if (section != null)
        {
            this.add(section);
        }

        this.boundGroup = group;

        if (group != null)
        {
            this.groupProxy.translate.set(group.initial.translate);
            this.groupProxy.scale.set(group.initial.scale);
            this.groupProxy.rotate.set(
                MathUtils.toRad(group.initial.rotate.x),
                MathUtils.toRad(group.initial.rotate.y),
                MathUtils.toRad(group.initial.rotate.z)
            );
            this.groupTransform.setTransform(this.groupProxy);
        }
        else
        {
            this.groupTransform.setTransform(null);
        }

        this.boundCube = cube;

        if (cube != null)
        {
            this.cubeFrom.bind(() -> cube.origin);
            this.cubeSize.bind(() -> cube.size);
            this.cubePivot.bind(() -> cube.pivot);
            this.cubeRotate.bind(() -> cube.rotate);
            this.cubeInflate.setValue(cube.inflate);

            /* the gizmo proxy's translate is the pivot (the anchor it moves), its
             * rotate the cube's own euler — scale is unused (cubes have no scale) */
            this.syncCubeProxy(cube);
            this.cubeProxy.scale.set(1F, 1F, 1F);
            this.cubeTransform.setTransform(this.cubeProxy);
        }
        else
        {
            this.cubeTransform.setTransform(null);
        }

        if (mesh != null && !mesh.external)
        {
            this.meshOrigin.bind(() -> mesh.origin);
            this.meshRotate.bind(() -> mesh.rotate);
            this.meshMaterial.setText(mesh.material);
        }

        this.resize();
    }

    /**
     * One outliner row: a group (cube and mesh null), one of a group's cubes,
     * or one of its meshes.
     */
    private static class Row
    {
        public final ModelGroup group;
        public final ModelCube cube;
        public final ModelMesh mesh;

        public Row(ModelGroup group, ModelCube cube, ModelMesh mesh)
        {
            this.group = group;
            this.cube = cube;
            this.mesh = mesh;
        }

        public boolean isGroup()
        {
            return this.cube == null && this.mesh == null;
        }
    }

    /**
     * Three trackpads editing a vector's components in place.
     */
    private static class UIVector
    {
        public final UIElement row;

        private final UITrackpad x;
        private final UITrackpad y;
        private final UITrackpad z;

        private Supplier<Vector3f> target;

        public UIVector(Runnable changed)
        {
            this.x = this.trackpad((v) -> this.get().x = v, changed);
            this.y = this.trackpad((v) -> this.get().y = v, changed);
            this.z = this.trackpad((v) -> this.get().z = v, changed);
            this.row = UI.row(this.x, this.y, this.z);
        }

        private UITrackpad trackpad(Consumer<Float> apply, Runnable changed)
        {
            UITrackpad trackpad = new UITrackpad((v) ->
            {
                if (this.target != null)
                {
                    apply.accept(v.floatValue());
                    changed.run();
                }
            });

            trackpad.increment(1D);

            return trackpad;
        }

        private Vector3f get()
        {
            return this.target.get();
        }

        public void bind(Supplier<Vector3f> target)
        {
            this.target = target;

            this.refresh();
        }

        /** Re-read the bound vector into the trackpads (e.g. after a gizmo edit). */
        public void refresh()
        {
            if (this.target == null)
            {
                return;
            }

            Vector3f vector = this.target.get();

            this.x.setValue(vector.x);
            this.y.setValue(vector.y);
            this.z.setValue(vector.z);
        }
    }
}