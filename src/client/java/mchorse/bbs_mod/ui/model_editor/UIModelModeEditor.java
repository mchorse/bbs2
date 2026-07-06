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
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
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

    /* Cube properties */
    private UISection cubeSection;
    private UIVector cubeFrom;
    private UIVector cubeSize;
    private UIVector cubePivot;
    private UIVector cubeRotate;
    private UITrackpad cubeInflate;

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

    private ModelCube getSelectedCube()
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
        }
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

    private void selectElement(ModelCube cube, ModelMesh mesh)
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

        if (cube != null)
        {
            this.cubeFrom.bind(() -> cube.origin);
            this.cubeSize.bind(() -> cube.size);
            this.cubePivot.bind(() -> cube.pivot);
            this.cubeRotate.bind(() -> cube.rotate);
            this.cubeInflate.setValue(cube.inflate);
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

            Vector3f vector = target.get();

            this.x.setValue(vector.x);
            this.y.setValue(vector.y);
            this.z.setValue(vector.z);
        }
    }
}