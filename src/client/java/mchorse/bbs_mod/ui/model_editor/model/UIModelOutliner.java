package mchorse.bbs_mod.ui.model_editor.model;

import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.data.model.ModelMesh;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.context.UISearchListContextMenu;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIStringList;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIPromptOverlayPanel;
import mchorse.bbs_mod.ui.utils.Label;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.CollectionUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Model mode's outliner: one flat {@link UIStringList} over the whole model —
 * groups with their cubes and meshes indented beneath them — backed by a parallel
 * {@link #rows} list that carries the real structure. It owns the current
 * selection and every structural edit: add/remove/rename/reparent groups,
 * add/dupe/remove cubes, move meshes (context menu), plus drag-and-drop
 * reparenting.
 *
 * <p>The tree is created here and handed to the editor (which places it in its
 * sidebar); the editor asks this for the current selection to route the gizmo and
 * fill the property sections, and this calls back into the editor's shared model,
 * geometry chokepoints and {@code fillProperties} on selection or structure change.</p>
 */
public class UIModelOutliner
{
    private final UIModelModeEditor editor;
    private final UIStringList tree;

    /** What each outliner row stands for, parallel to the list's entries. */
    private final List<Row> rows = new ArrayList<>();

    public UIModelOutliner(UIModelModeEditor editor)
    {
        this.editor = editor;

        this.tree = new UIStringList((list) -> editor.fillProperties())
        {
            @Override
            protected boolean sortElements()
            {
                /* the outliner is model-ordered — never alphabetize on a sort() */
                return false;
            }

            @Override
            protected void handleSwap(int from, int to)
            {
                /* a drop reparents in the model, not the flat display list (which
                 * structureChanged rebuilds), so ignore the base list swap */
                UIModelOutliner.this.reparentRow(from, to);
            }
        };
        /* enable drag-to-reorder — the overridden handleSwap turns a drop into a reparent */
        this.tree.sorting();
        this.tree.background().h(UIStringList.DEFAULT_HEIGHT * 14);
        this.tree.context((menu) ->
        {
            Row row = this.getSelectedRow();
            ModelGroup group = row == null ? null : row.group;
            boolean geometry = this.editor.canEditGeometry();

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
    }

    /** The tree widget, for the editor to place in its sidebar. */
    public UIStringList getTree()
    {
        return this.tree;
    }

    /* Selection accessors */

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
     * of a selected cube or (non-external) mesh, so the element gizmo can walk to
     * its frame. External mesh rows have no gizmo, so they report none.
     */
    public ModelGroup getGizmoOwnerGroup()
    {
        Row row = this.getSelectedRow();

        if (row == null || (row.mesh != null && row.mesh.external))
        {
            return null;
        }

        return row.group;
    }

    /** Whether a pivoted element (a cube or a non-external mesh) is selected. */
    public boolean isPivotedElementSelected()
    {
        return this.getSelectedCube() != null || this.getGizmoMesh() != null;
    }

    public ModelCube getSelectedCube()
    {
        Row row = this.getSelectedRow();

        return row == null ? null : row.cube;
    }

    public ModelMesh getSelectedMesh()
    {
        Row row = this.getSelectedRow();

        return row == null ? null : row.mesh;
    }

    /** The selected mesh the gizmo edits, or null when it's external (or none is selected). */
    public ModelMesh getGizmoMesh()
    {
        ModelMesh mesh = this.getSelectedMesh();

        return mesh != null && !mesh.external ? mesh : null;
    }

    /* UI state (for undo/redo focus restoration) — selection by stable identity
     * (group id + element index), so it survives the deserialize an undo performs. */

    /** The selected row's group id, whatever its kind, or null when nothing is selected. */
    public String getSelectedRowGroup()
    {
        Row row = this.getSelectedRow();

        return row == null ? null : row.group.id;
    }

    /** The selected cube's index within its group, or -1 when a cube isn't selected. */
    public int getSelectedCubeIndex()
    {
        Row row = this.getSelectedRow();

        return row == null || row.cube == null ? -1 : row.group.cubes.indexOf(row.cube);
    }

    /** The selected mesh's index within its group, or -1 when a mesh isn't selected. */
    public int getSelectedMeshIndex()
    {
        Row row = this.getSelectedRow();

        return row == null || row.mesh == null ? -1 : row.group.meshes.indexOf(row.mesh);
    }

    /**
     * Re-select a row by stable identity — group id plus (optionally) the cube or
     * mesh index within it — matching the descriptors {@link #getSelectedRowGroup}
     * and friends produce. Used to restore the selection after an undo/redo.
     */
    public void restoreSelection(String groupId, int cubeIndex, int meshIndex)
    {
        if (groupId == null)
        {
            return;
        }

        this.selectRow((row) ->
        {
            if (!row.group.id.equals(groupId))
            {
                return false;
            }

            if (cubeIndex >= 0)
            {
                return row.cube != null && row.group.cubes.indexOf(row.cube) == cubeIndex;
            }

            if (meshIndex >= 0)
            {
                return row.mesh != null && row.group.meshes.indexOf(row.mesh) == meshIndex;
            }

            return row.isGroup();
        });
    }

    /* Structural operations */

    private void addGroup(ModelGroup parent)
    {
        this.prompt(UIKeys.MODEL_EDITOR_MODEL_ADD_GROUP, (name) ->
        {
            Model model = this.editor.model();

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
            Model model = this.editor.model();
            String trimmed = name.trim();

            if (model == null || trimmed.isEmpty() || model.getGroup(trimmed) != null)
            {
                return;
            }

            this.editor.data.renameGroup(group.id, trimmed);
            this.editor.panel.documentChanged();
            this.fillTree();
            this.selectGroup(trimmed);
        });
    }

    private void removeGroup(ModelGroup group)
    {
        Model model = this.editor.model();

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
        Model model = this.editor.model();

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

        UISearchListContextMenu<String> menu = new UISearchListContextMenu<>(UIKeys.MODEL_EDITOR_MODEL_MOVE_GROUP, labels, (label) ->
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

        this.tree.getContext().replaceContextMenu(menu);
    }

    private void addCube(ModelGroup group)
    {
        Model model = this.editor.model();

        if (model == null || group == null)
        {
            return;
        }

        ModelCube cube = new ModelCube();

        cube.origin.set(-4F, 0F, -4F);
        cube.size.set(8F, 8F, 8F);
        /* start new cubes with a maintained box UV net (offset 0,0), so their faces
         * auto-lay-out and keep in sync as the cube is resized */
        cube.boxUV = true;
        cube.setupBoxUV(cube.boxUVOffset, cube.boxUVMirror);
        cube.generateQuads(model.textureWidth, model.textureHeight);

        group.cubes.add(cube);
        this.structureChanged();
        this.selectElement(cube, null);
    }

    private void dupeCube(ModelGroup group, ModelCube cube)
    {
        Model model = this.editor.model();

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
        Model model = this.editor.model();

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

        UISearchListContextMenu<String> menu = new UISearchListContextMenu<>(UIKeys.MODEL_EDITOR_MODEL_MOVE_MESH, labels, (label) ->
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

        this.tree.getContext().replaceContextMenu(menu);
    }

    private void prompt(IKey title, Consumer<String> callback)
    {
        UIPromptOverlayPanel panel = new UIPromptOverlayPanel(title, UIKeys.MODEL_EDITOR_MODEL_NAME_PROMPT, callback);

        UIOverlay.addOverlay(this.tree.getContext(), panel);
    }

    /* Drag-and-drop reparenting (the outliner's drop handler routes here) */

    /**
     * Handle a drag-and-drop in the outliner: reparent the dragged row onto the drop
     * target. A group becomes a child of the target's group (guarding cycles); a cube
     * or non-external mesh moves into the target's group, slotted at the target
     * element when dropped onto one of the same kind.
     */
    private void reparentRow(int from, int to)
    {
        Model model = this.editor.model();
        Row dragged = CollectionUtils.getSafe(this.rows, from);
        Row target = CollectionUtils.getSafe(this.rows, to);

        if (model == null || dragged == null || target == null || target.group == null)
        {
            return;
        }

        if (dragged.isGroup())
        {
            this.dropGroup(model, dragged.group, target.group);
        }
        else if (dragged.cube != null)
        {
            this.dropCube(dragged.group, dragged.cube, target);
        }
        else if (dragged.mesh != null && !dragged.mesh.external)
        {
            this.dropMesh(dragged.group, dragged.mesh, target);
        }
    }

    /** Reparent a group under the target group (no-op on a cycle or when already its child). */
    private void dropGroup(Model model, ModelGroup group, ModelGroup target)
    {
        if (target == group || group.parent == target)
        {
            return;
        }

        /* a group can't become a child of itself or of its own subtree */
        if (model.getAllChildrenKeys(group.id).contains(target.id))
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

        target.children.add(group);
        this.structureChanged();
        this.selectGroup(group.id);
    }

    /** Move a cube into the target row's group, slotted at the target cube when dropped onto one. */
    private void dropCube(ModelGroup from, ModelCube cube, Row target)
    {
        if (!this.editor.canEditGeometry())
        {
            return;
        }

        ModelGroup group = target.group;

        from.cubes.remove(cube);

        int index = target.cube != null ? group.cubes.indexOf(target.cube) : -1;

        if (index >= 0)
        {
            group.cubes.add(index, cube);
        }
        else
        {
            group.cubes.add(cube);
        }

        this.structureChanged();
        this.selectElement(cube, null);
    }

    /** Move a non-external mesh into the target row's group, slotted at the target mesh when dropped onto one. */
    private void dropMesh(ModelGroup from, ModelMesh mesh, Row target)
    {
        if (!this.editor.canEditGeometry())
        {
            return;
        }

        ModelGroup group = target.group;

        from.meshes.remove(mesh);

        int index = target.mesh != null ? group.meshes.indexOf(target.mesh) : -1;

        if (index >= 0)
        {
            group.meshes.add(index, mesh);
        }
        else
        {
            group.meshes.add(mesh);
        }

        this.structureChanged();
        this.selectElement(null, mesh);
    }

    /* Change plumbing */

    /**
     * A structural change happened (groups or elements added, removed or
     * moved): re-index the model, rebuild render buffers and refresh the tree.
     */
    private void structureChanged()
    {
        Model model = this.editor.model();

        if (model != null)
        {
            model.initialize();
        }

        this.editor.panel.geometryChanged();
        this.fillTree();
    }

    /* Filling */

    public void fillTree()
    {
        Row selected = this.getSelectedRow();

        this.tree.clear();
        this.rows.clear();

        Model model = this.editor.model();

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

        this.editor.fillProperties();
    }

    private void fillGroup(ModelGroup group, int depth)
    {
        /* Plain two-space indent per hierarchy level — no branch glyphs or arrows,
         * just alignment (the parallel {@link #rows} list carries the real structure). */
        String indent = "  ".repeat(depth);
        String childIndent = "  ".repeat(depth + 1);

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
                this.editor.fillProperties();

                return;
            }
        }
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
}
