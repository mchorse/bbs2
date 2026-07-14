package mchorse.bbs_mod.ui.model_editor.model;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelData;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.data.model.ModelMesh;
import mchorse.bbs_mod.cubic.editor.ModelEditorData;
import mchorse.bbs_mod.cubic.editor.ModelFormat;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.context.UISearchListContextMenu;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.UIGizmoTransformEditor;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIStringList;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIPromptOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.utils.UIDraggable;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.model_editor.IModelEditor;
import mchorse.bbs_mod.ui.model_editor.UIModelEditorPanel;
import mchorse.bbs_mod.ui.model_editor.UIModelEditorRenderer;
import mchorse.bbs_mod.ui.model_editor.UIModelUVEditor;
import mchorse.bbs_mod.ui.utils.Label;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.pose.Transform;
import org.joml.Matrix3f;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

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
public class UIModelModeEditor extends UIScrollView implements IModelEditor
{
    /**
     * Which quantity the viewport gizmo (and the numeric rows) edit when they
     * translate a group, cube or mesh: {@link #TRANSLATE} moves the whole
     * construction, {@link #PIVOT} moves only its pivot / rotation centre.
     */
    public enum GizmoTool
    {
        TRANSLATE, PIVOT
    }

    /** Right UV sidebar width as a fraction of the editor area, persists per-session. */
    private static float uvSidebarWidth = 0.22F;

    private final UIModelEditorPanel panel;

    private UIStringList tree;

    /** The gizmo tool, shared by all selection kinds; the viewport tool icons switch it. */
    private GizmoTool tool = GizmoTool.TRANSLATE;

    /* Viewport controls that float over the shared 3D preview (they live in the
     * panel's editor area, but model mode owns and drives them). The two gizmo
     * tool icons switch what the gizmo drag moves; the right UV sidebar holds the
     * UV editor and is shown throughout model mode (see updateUVSidebar). */
    private UIIcon translateToolIcon;
    private UIIcon pivotToolIcon;
    private UIElement viewportTools;
    private UIRenderable viewportToolsLayer;
    private UIElement uvSidebar;
    private UIModelUVEditor uvEditor;
    private UIDraggable uvDraggable;
    /** Whether the right UV sidebar is currently shown (so layout only re-flows on a change). */
    private boolean uvSidebarShown;

    /** Whether model mode is the active editor (drives the UV sidebar and the tool icons). */
    private boolean active;

    /* Group properties: like the cube, the gizmo drives an invisible transform
     * controller off a radians-domain proxy (group transforms store rotation in
     * degrees) while the numeric rows below are its readout. The Position row and
     * the Translate tool move the whole subtree; the Pivot row and the Pivot tool
     * move only the rotation centre. */
    private UISection groupSection;
    private UIVector groupPosition;
    private UIVector groupPivot;
    private UIVector groupRotate;
    private UIVector groupScale;
    private UIGizmoTransformEditor groupTransform;
    private final Transform groupProxy = new Transform();
    /** Scratch anchor the Position row edits (it moves the subtree by the delta from the pivot). */
    private final Vector3f groupPositionValue = new Vector3f();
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
    /* The cube's dimensions and anchor at the start of a gizmo gesture. The scale
     * gizmo grows {@link #baseSize} per axis about {@link #baseCenter} — the same
     * symmetric growth the old inflate scaling gave, but writing the actual size —
     * while translation moves the box relative to {@link #basePivot}. Inflate is
     * left untouched. */
    private final Vector3f baseSize = new Vector3f();
    private final Vector3f baseCenter = new Vector3f();
    private final Vector3f basePivot = new Vector3f();

    /* Mesh properties. Meshes are structurally like cubes — their origin is the
     * rotation pivot and their geometry lives in absolute space — so they get the
     * same invisible gizmo controller driven by a proxy (translate = origin,
     * rotate = the mesh's euler). Translate moves the whole mesh (origin + baked
     * vertices), Pivot moves only the origin. */
    private UISection meshSection;
    private UIVector meshOrigin;
    private UIVector meshRotate;
    private UITextbox meshMaterial;
    private UIGizmoTransformEditor meshTransform;
    private final Transform meshProxy = new Transform();
    private ModelMesh boundMesh;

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
        this.createViewportControls();

        /* hidden until model mode is activated (see activate) */
        this.setVisible(false);
    }

    /* Construction */

    /**
     * Build the controls model mode floats over the shared viewport: the gizmo
     * tool switch (top-left) and the right UV sidebar. They are added to the
     * panel's editor area by the panel (which orders the whole layer stack); this
     * editor owns their state, visibility, layout and rendering.
     */
    private void createViewportControls()
    {
        /* Gizmo tool switch in the viewport's top-left corner: Translate moves the
         * whole construction, Pivot moves only the pivot point. The layer behind
         * the icons paints the active tool's accent (see renderViewportTools). */
        this.translateToolIcon = new UIIcon(Icons.ALL_DIRECTIONS, (b) -> this.setTool(GizmoTool.TRANSLATE));
        this.pivotToolIcon = new UIIcon(Icons.ANCHOR, (b) -> this.setTool(GizmoTool.PIVOT));
        this.translateToolIcon.tooltip(UIKeys.MODEL_EDITOR_TOOL_TRANSLATE, Direction.RIGHT);
        this.pivotToolIcon.tooltip(UIKeys.MODEL_EDITOR_TOOL_PIVOT, Direction.RIGHT);
        this.viewportTools = UI.column(this.translateToolIcon, this.pivotToolIcon);
        this.viewportTools.relative(this.panel.renderer).w(20);
        this.viewportTools.setVisible(false);
        this.viewportToolsLayer = new UIRenderable(this::renderViewportTools);

        /* Right UV sidebar: holds the UV editor, shown throughout model mode. Like
         * the texture painter's preview host, the viewport's width is computed from
         * this sidebar's left edge (see updateUVSidebar), so the panel adds it to the
         * editor before the renderer for its area to resolve first. It paints its own
         * deeper surface (behind its content) so it only shows while visible. */
        this.uvSidebar = new UIElement();
        this.uvSidebar.relative(this.panel.getEditorArea()).x(1F).anchor(1F, 0F).w(uvSidebarWidth).minW(180).h(1F);
        this.uvSidebar.setVisible(false);

        this.uvEditor = new UIModelUVEditor(this.panel);

        UIScrollView uvContent = new UIScrollView();
        uvContent.relative(this.uvSidebar).w(1F).h(1F);
        uvContent.column(UIConstants.MARGIN).vertical().stretch().scroll().padding(UIConstants.SCROLL_PADDING);
        uvContent.scroll.cancelScrolling().opposite();
        uvContent.add(this.uvEditor);
        this.uvSidebar.add(new UIRenderable(this::renderUVSidebarBackground), uvContent);

        this.uvDraggable = new UIDraggable((context) ->
        {
            UIElement editor = this.panel.getEditorArea();
            float w = MathUtils.clamp((editor.area.ex() - context.mouseX) / (float) editor.area.w, 0.15F, 0.5F);

            uvSidebarWidth = w;
            this.uvSidebar.w(w);
            editor.resize();
        });
        this.uvDraggable.cursors(GLFW.GLFW_HRESIZE_CURSOR, GLFW.GLFW_HRESIZE_CURSOR);
        this.uvDraggable.relative(this.uvSidebar).x(0F).y(0.5F).w(6).h(40).anchor(0.5F, 0.5F);
        this.uvDraggable.setVisible(false);
    }

    /* Mode lifecycle */

    @Override
    public void activate()
    {
        this.active = true;
        this.setVisible(true);

        /* Model mode edits the rest transform (moveToGroupPivot, no X sign flip),
         * so the gizmo runs in world space (not channel space); a plain viewport
         * click drills into the individual cube/mesh (holding shift selects the
         * group). No pose preparer — model mode shows the bind pose. */
        UIModelEditorRenderer renderer = this.panel.renderer;

        renderer.setupGizmo(() -> this.data != null, this::getGizmoOwnerGroup, this::getActiveTransform, this::selectGroup, () -> false);
        renderer.setGizmoElement(this::isPivotedElementSelected);
        renderer.setupElementPicking(() -> true, (pick) -> this.selectElement(pick.cube(), pick.mesh()));

        this.viewportTools.setVisible(true);
        this.updateUVSidebar();
    }

    @Override
    public void deactivate()
    {
        this.active = false;
        this.setVisible(false);
        this.viewportTools.setVisible(false);

        /* hide the UV sidebar and hand the viewport width back to the next mode */
        this.updateUVSidebar();
    }

    /* Viewport controls (added to the editor area by the panel) */

    public UIElement getUVSidebar()
    {
        return this.uvSidebar;
    }

    public UIDraggable getUVDraggable()
    {
        return this.uvDraggable;
    }

    public UIElement getViewportTools()
    {
        return this.viewportTools;
    }

    public UIRenderable getViewportToolsLayer()
    {
        return this.viewportToolsLayer;
    }

    /**
     * The right UV sidebar is present throughout model mode and hidden in the other
     * modes. It binds to the selected cube, or to null when a group/mesh is picked —
     * in which case the editor disables itself rather than the sidebar disappearing.
     * Showing/hiding shrinks the viewport (its width is computed from the sidebar's
     * left edge), so only re-flow the layout when the shown state actually changes.
     */
    public void updateUVSidebar()
    {
        boolean show = this.active;

        this.uvEditor.setCube(show ? this.getSelectedCube() : null);

        if (show == this.uvSidebarShown)
        {
            return;
        }

        this.uvSidebarShown = show;
        this.uvSidebar.setVisible(show);
        this.uvDraggable.setVisible(show);

        UIModelEditorRenderer renderer = this.panel.renderer;
        UIElement editor = this.panel.getEditorArea();

        if (show)
        {
            this.uvSidebar.w(uvSidebarWidth);
            renderer.wTo(this.uvSidebar.area, 0F, -UIConstants.MARGIN);
        }
        else
        {
            this.uvSidebar.w(0F);
            renderer.wTo(editor.area, 1F);
        }

        editor.resize();

        /* the map can only fit itself once its area is laid out (i.e. after this resize) */
        if (show)
        {
            this.uvEditor.fitCanvas();
        }
    }

    /** Re-read the UV editor's fields — used after box UV relayouts. */
    public void refreshUVEditor()
    {
        if (this.uvEditor != null)
        {
            this.uvEditor.refreshFaces();
        }
    }

    /** The right UV sidebar's deeper surface, painted behind its content while it is shown. */
    private void renderUVSidebarBackground(UIContext context)
    {
        this.uvSidebar.area.render(context.batcher, BBSColors.a25());
    }

    /**
     * Highlight the active viewport tool icon with an accent bar (no backdrop, so the
     * icons sit directly over the 3D preview) — the accent mirrors the mode icons.
     */
    private void renderViewportTools(UIContext context)
    {
        if (this.data == null || !this.active)
        {
            return;
        }

        this.renderToolButton(context, this.translateToolIcon, this.tool == GizmoTool.TRANSLATE);
        this.renderToolButton(context, this.pivotToolIcon, this.tool == GizmoTool.PIVOT);
    }

    private void renderToolButton(UIContext context, UIIcon icon, boolean active)
    {
        if (active)
        {
            UIIcon.renderHighlight(context.batcher, icon.area, Direction.LEFT);
        }

        icon.active(active);
    }

    private void createTree()
    {
        this.tree = new UIStringList((list) -> this.fillProperties())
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
                UIModelModeEditor.this.reparentRow(from, to);
            }
        };
        /* enable drag-to-reorder — the overridden handleSwap turns a drop into a reparent */
        this.tree.sorting();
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

    /** The gizmo tool the viewport icons switch between (translate whole vs pivot only). */
    public GizmoTool getTool()
    {
        return this.tool;
    }

    public void setTool(GizmoTool tool)
    {
        this.tool = tool;
    }

    private void createGroupSection()
    {
        this.groupPosition = new UIVector(this::groupPositionChanged);
        this.groupPivot = new UIVector(this::groupPivotChanged);
        this.groupRotate = new UIVector(this::groupRotateChanged);
        this.groupScale = new UIVector(this::groupScaleChanged);
        this.groupScale.increment(0.1D);

        /* Trailing button on the pivot row: drop the pivot onto the average of the
         * group's children's pivots (child groups, cubes and meshes) */
        UIIcon centerPivot = new UIIcon(Icons.MOVE_TO, (b) -> this.centerGroupPivot());

        centerPivot.tooltip(UIKeys.MODEL_EDITOR_MODEL_CENTER_PIVOT_CHILDREN);
        centerPivot.w(20);
        this.groupPivot.row.add(centerPivot);

        /* Invisible gizmo controller for the selected group (mirrors the cube's):
         * no trackpads of its own, the numeric rows are its readout. Gated on a
         * group being selected so it never fights the cube/mesh gizmo. */
        this.groupTransform = new UIGizmoTransformEditor();
        this.groupTransform.enableHotkeys(() -> this.getSelectedGroup() != null);
        this.groupTransform.callbacks(() -> {}, this::groupTransformChanged);
        this.groupTransform.hotkeyDrag(() -> this.panel.renderer.buildGizmoDrag());
        this.groupTransform.disableCtrlUniformScale();
        this.add(this.groupTransform);

        this.groupSection = new UISection(UIKeys.MODEL_EDITOR_MODEL_GROUP);
        this.groupSection.rememberAs("model_editor_model_group");
        this.groupSection.fields.add(UI.label(UIKeys.MODEL_EDITOR_MODEL_POSITION), this.groupPosition.row);
        this.groupSection.fields.add(UI.label(UIKeys.MODEL_EDITOR_MODEL_PIVOT), this.groupPivot.row);
        this.groupSection.fields.add(UI.label(UIKeys.MODEL_EDITOR_MODEL_ROTATE), this.groupRotate.row);
        this.groupSection.fields.add(UI.label(UIKeys.MODEL_EDITOR_CONFIG_SCALE), this.groupScale.row);
    }

    /**
     * Sync a gizmo/hotkey edit back onto the bound group's initial transform.
     * Rotation and scale apply directly (converted back to degrees); translation
     * depends on the active tool — {@link GizmoTool#TRANSLATE} moves the whole
     * subtree (baking the delta into every descendant's geometry), {@link
     * GizmoTool#PIVOT} moves only the rotation centre.
     */
    private void groupTransformChanged()
    {
        if (this.boundGroup == null)
        {
            return;
        }

        Transform initial = this.boundGroup.initial;

        initial.scale.set(this.groupProxy.scale);
        initial.rotate.set(
            MathUtils.toDeg(this.groupProxy.rotate.x),
            MathUtils.toDeg(this.groupProxy.rotate.y),
            MathUtils.toDeg(this.groupProxy.rotate.z)
        );

        if (this.tool == GizmoTool.TRANSLATE)
        {
            Vector3f delta = new Vector3f(this.groupProxy.translate).sub(initial.translate);

            this.translateSubtree(this.boundGroup, delta);
            this.panel.geometryChanged();
        }
        else
        {
            initial.translate.set(this.groupProxy.translate);
            this.panel.modelChanged();
        }

        this.refreshGroupRows();
    }

    /** Numeric Position edit: move the whole subtree so the pivot reaches the typed value. */
    private void groupPositionChanged()
    {
        if (this.boundGroup == null)
        {
            return;
        }

        Vector3f delta = new Vector3f(this.groupPositionValue).sub(this.boundGroup.initial.translate);

        if (delta.x != 0F || delta.y != 0F || delta.z != 0F)
        {
            this.translateSubtree(this.boundGroup, delta);
        }

        this.groupPivot.refresh();
        this.syncGroupProxy();
        this.panel.geometryChanged();
    }

    /** Numeric Pivot edit: move only the rotation centre (the trackpad wrote it into initial.translate). */
    private void groupPivotChanged()
    {
        if (this.boundGroup == null)
        {
            return;
        }

        this.groupPositionValue.set(this.boundGroup.initial.translate);
        this.groupPosition.refresh();
        this.syncGroupProxy();
        this.panel.modelChanged();
    }

    private void groupRotateChanged()
    {
        if (this.boundGroup == null)
        {
            return;
        }

        this.syncGroupProxy();
        this.panel.modelChanged();
    }

    private void groupScaleChanged()
    {
        if (this.boundGroup == null)
        {
            return;
        }

        this.syncGroupProxy();
        this.panel.modelChanged();
    }

    /** Refresh the group's numeric rows (and the Position anchor) from its transform. */
    private void refreshGroupRows()
    {
        if (this.boundGroup == null)
        {
            return;
        }

        this.groupPositionValue.set(this.boundGroup.initial.translate);
        this.groupPosition.refresh();
        this.groupPivot.refresh();
        this.groupRotate.refresh();
        this.groupScale.refresh();
    }

    /** Refresh the gizmo proxy from the group (translate = pivot, rotate in radians). */
    private void syncGroupProxy()
    {
        ModelGroup group = this.boundGroup;

        if (group == null)
        {
            return;
        }

        this.groupProxy.translate.set(group.initial.translate);
        this.groupProxy.scale.set(group.initial.scale);
        this.groupProxy.rotate.set(
            MathUtils.toRad(group.initial.rotate.x),
            MathUtils.toRad(group.initial.rotate.y),
            MathUtils.toRad(group.initial.rotate.z)
        );
    }

    /**
     * Move a group and everything under it by {@code delta} (in model units):
     * shift the group's own pivot, bake the delta into each cube (origin + pivot,
     * regenerating quads) and each non-external mesh (origin + vertices), then
     * recurse into child groups. This is what makes the Translate tool / Position
     * row move the whole construction rather than just the rotation centre.
     */
    private void translateSubtree(ModelGroup group, Vector3f delta)
    {
        Model model = this.model();

        group.initial.translate.add(delta);

        for (ModelCube cube : group.cubes)
        {
            cube.origin.add(delta);
            cube.pivot.add(delta);

            if (model != null)
            {
                cube.generateQuads(model.textureWidth, model.textureHeight);
            }
        }

        for (ModelMesh mesh : group.meshes)
        {
            if (!mesh.external)
            {
                this.translateMesh(mesh, delta);
            }
        }

        for (ModelGroup child : group.children)
        {
            this.translateSubtree(child, delta);
        }
    }

    /** Shift a mesh's pivot and all of its baked vertices (base + shape keys) by {@code delta}. */
    private void translateMesh(ModelMesh mesh, Vector3f delta)
    {
        mesh.origin.add(delta);

        for (Vector3f vertex : mesh.baseData.vertices)
        {
            vertex.add(delta);
        }

        for (ModelData data : mesh.data.values())
        {
            for (Vector3f vertex : data.vertices)
            {
                vertex.add(delta);
            }
        }
    }

    /**
     * Move the group's pivot (rotation centre) onto the average of its direct
     * children's pivots — child groups' pivots, cube pivots and mesh origins. Like
     * the cube's centre-pivot this only relocates the rotation centre; it doesn't
     * move the geometry.
     */
    private void centerGroupPivot()
    {
        ModelGroup group = this.getSelectedGroup();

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

        this.refreshGroupRows();
        this.syncGroupProxy();
        this.panel.modelChanged();
    }

    /**
     * Snapshot the cube's dimensions and anchor when a gizmo gesture begins and
     * reset the proxy scale to 1, so scaling grows the size from its current
     * dimensions about the box centre (see {@link #cubeTransformChanged}).
     */
    private void cubeEditStart()
    {
        ModelCube cube = this.getSelectedCube();

        if (cube != null)
        {
            this.baseSize.set(cube.size);
            this.baseCenter.set(cube.origin).add(cube.size.x * 0.5F, cube.size.y * 0.5F, cube.size.z * 0.5F);
            this.basePivot.set(cube.pivot);
        }

        this.cubeProxy.scale.set(1F, 1F, 1F);
    }

    /**
     * Sync a cube gizmo edit back onto the cube. Rotate becomes the cube's own euler
     * (converted back to degrees). Scale drives the actual dimensions — the same size
     * property the sidebar edits — per axis, symmetric about the box centre, leaving
     * {@code inflate} untouched. Translate moves the whole cube (the box follows the
     * pivot) in the Translate tool, or only the rotation centre in the Pivot tool.
     */
    private void cubeTransformChanged()
    {
        ModelCube cube = this.boundCube;
        Model model = this.model();

        if (cube == null || model == null)
        {
            return;
        }

        cube.rotate.set(
            MathUtils.toDeg(this.cubeProxy.rotate.x),
            MathUtils.toDeg(this.cubeProxy.rotate.y),
            MathUtils.toDeg(this.cubeProxy.rotate.z)
        );

        /* scale → dimensions, per axis (never inflate) */
        cube.size.set(
            this.baseSize.x * this.cubeProxy.scale.x,
            this.baseSize.y * this.cubeProxy.scale.y,
            this.baseSize.z * this.cubeProxy.scale.z
        );

        cube.pivot.set(this.cubeProxy.translate);

        /* symmetric about the box centre; in the Translate tool the centre rides
         * along with the pivot so the whole box moves, in the Pivot tool it stays */
        Vector3f center = new Vector3f(this.baseCenter);

        if (this.tool == GizmoTool.TRANSLATE)
        {
            center.add(
                this.cubeProxy.translate.x - this.basePivot.x,
                this.cubeProxy.translate.y - this.basePivot.y,
                this.cubeProxy.translate.z - this.basePivot.z
            );
        }

        cube.origin.set(
            center.x - cube.size.x * 0.5F,
            center.y - cube.size.y * 0.5F,
            center.z - cube.size.z * 0.5F
        );

        this.maintainBoxUV(cube);
        cube.generateQuads(model.textureWidth, model.textureHeight);
        this.panel.geometryChanged();

        /* keep the numeric rows in step with the drag */
        this.cubeFrom.refresh();
        this.cubeSize.refresh();
        this.cubePivot.refresh();
        this.cubeRotate.refresh();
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
        this.cubeTransform.disableCtrlUniformScale();
        this.add(this.cubeTransform);

        this.cubeSection = new UISection(UIKeys.MODEL_EDITOR_MODEL_CUBE);
        this.cubeSection.rememberAs("model_editor_model_cube");
        this.cubeSection.fields.add(UI.label(UIKeys.MODEL_EDITOR_MODEL_FROM), this.cubeFrom.row);
        this.cubeSection.fields.add(UI.label(UIKeys.MODEL_EDITOR_MODEL_SIZE), this.cubeSize.row);
        this.cubeSection.fields.add(UI.label(UIKeys.MODEL_EDITOR_MODEL_PIVOT), this.cubePivot.row);
        this.cubeSection.fields.add(UI.label(UIKeys.MODEL_EDITOR_MODEL_ROTATE), this.cubeRotate.row);
        this.cubeSection.fields.add(UI.label(UIKeys.MODEL_EDITOR_MODEL_INFLATE), this.cubeInflate);

        /* The UV editor itself lives in the panel's dedicated right sidebar (shown
         * when a cube is selected); the cube section here only carries the geometry
         * fields. See UIModelEditorPanel.updateUVSidebar. */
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

        /* Invisible gizmo controller for the selected mesh — the same setup as the
         * cube's; gated on a non-external mesh being selected. */
        this.meshTransform = new UIGizmoTransformEditor();
        this.meshTransform.enableHotkeys(() -> this.getGizmoMesh() != null);
        this.meshTransform.callbacks(() -> {}, this::meshTransformChanged);
        this.meshTransform.hotkeyDrag(() -> this.panel.renderer.buildGizmoDrag());
        this.meshTransform.disableCtrlUniformScale();
        this.add(this.meshTransform);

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

    /** The transform controller the viewport gizmo should drive for the current selection. */
    public UIGizmoTransformEditor getActiveTransform()
    {
        if (this.getSelectedCube() != null)
        {
            return this.cubeTransform;
        }

        if (this.getGizmoMesh() != null)
        {
            return this.meshTransform;
        }

        return this.groupTransform;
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

    /** The selected mesh the gizmo edits, or null when it's external (or none is selected). */
    private ModelMesh getGizmoMesh()
    {
        ModelMesh mesh = this.getSelectedMesh();

        return mesh != null && !mesh.external ? mesh : null;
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
            this.panel.documentChanged();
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

        this.getContext().replaceContextMenu(menu);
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

        this.getContext().replaceContextMenu(menu);
    }

    private void prompt(IKey title, Consumer<String> callback)
    {
        UIPromptOverlayPanel panel = new UIPromptOverlayPanel(title, UIKeys.MODEL_EDITOR_MODEL_NAME_PROMPT, callback);

        UIOverlay.addOverlay(this.getContext(), panel);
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
        Model model = this.model();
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
        if (!this.canEditGeometry())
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
        if (!this.canEditGeometry())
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
            this.maintainBoxUV(cube);
            cube.generateQuads(model.textureWidth, model.textureHeight);
            this.panel.geometryChanged();

            /* keep the gizmo proxy in step with numeric edits — otherwise the
             * next gizmo drag snapshots the stale proxy and snaps the cube back,
             * discarding the field change (pivot/rotation are what the proxy holds) */
            this.syncCubeProxy(cube);
        }
    }

    /**
     * If the cube maintains a box UV net, re-lay it out from its stored offset and
     * mirror so its six per-face UVs stay a correct box arrangement as the cube's
     * dimensions change. The per-face UVs remain the canonical, rendered data — this
     * only keeps them in sync while the Box UV Layout toggle is on.
     */
    void maintainBoxUV(ModelCube cube)
    {
        if (cube != null && cube.boxUV)
        {
            cube.setupBoxUV(cube.boxUVOffset, cube.boxUVMirror);
            this.refreshUVEditor();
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

            /* keep the gizmo proxy in step with numeric edits (same as the cube) */
            this.syncMeshProxy(mesh);
        }
    }

    /**
     * Sync a mesh gizmo/hotkey edit back onto the mesh. Rotation applies directly
     * (converted to degrees); translation depends on the active tool — {@link
     * GizmoTool#TRANSLATE} moves the whole mesh (origin + baked vertices), {@link
     * GizmoTool#PIVOT} moves only its origin (the rotation centre).
     */
    private void meshTransformChanged()
    {
        ModelMesh mesh = this.boundMesh;

        if (mesh == null || mesh.external)
        {
            return;
        }

        if (this.tool == GizmoTool.TRANSLATE)
        {
            Vector3f delta = new Vector3f(this.meshProxy.translate).sub(mesh.origin);

            this.translateMesh(mesh, delta);
        }
        else
        {
            mesh.origin.set(this.meshProxy.translate);
        }

        mesh.rotate.set(
            MathUtils.toDeg(this.meshProxy.rotate.x),
            MathUtils.toDeg(this.meshProxy.rotate.y),
            MathUtils.toDeg(this.meshProxy.rotate.z)
        );

        this.panel.geometryChanged();

        /* keep the numeric rows in step with the drag */
        this.meshOrigin.refresh();
        this.meshRotate.refresh();
    }

    /** Refresh the gizmo proxy from the mesh (translate = origin, rotate in radians). */
    private void syncMeshProxy(ModelMesh mesh)
    {
        this.meshProxy.translate.set(mesh.origin);
        this.meshProxy.rotate.set(
            MathUtils.toRad(mesh.rotate.x),
            MathUtils.toRad(mesh.rotate.y),
            MathUtils.toRad(mesh.rotate.z)
        );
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
            /* Position and Pivot both display the pivot (initial.translate); the
             * Position row edits a scratch anchor and moves the subtree by the
             * delta, the Pivot row edits the pivot directly */
            this.groupPositionValue.set(group.initial.translate);
            this.groupPosition.bind(() -> this.groupPositionValue);
            this.groupPivot.bind(() -> group.initial.translate);
            this.groupRotate.bind(() -> group.initial.rotate);
            this.groupScale.bind(() -> group.initial.scale);

            this.syncGroupProxy();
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
             * rotate the cube's own euler — scale is 1 each gesture (it drives size) */
            this.syncCubeProxy(cube);
            this.cubeProxy.scale.set(1F, 1F, 1F);
            this.cubeTransform.setTransform(this.cubeProxy);
        }
        else
        {
            this.cubeTransform.setTransform(null);
        }

        this.boundMesh = mesh != null && !mesh.external ? mesh : null;

        if (this.boundMesh != null)
        {
            this.meshOrigin.bind(() -> mesh.origin);
            this.meshRotate.bind(() -> mesh.rotate);
            this.meshMaterial.setText(mesh.material);

            /* the gizmo proxy's translate is the origin (the pivot it moves), its
             * rotate the mesh's own euler — scale is unused (meshes have no scale) */
            this.syncMeshProxy(mesh);
            this.meshProxy.scale.set(1F, 1F, 1F);
            this.meshTransform.setTransform(this.meshProxy);
        }
        else
        {
            this.meshTransform.setTransform(null);
        }

        this.resize();

        /* show/hide + bind the right UV sidebar to the current cube selection */
        this.updateUVSidebar();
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

        /** Set the drag/scroll increment on all three components. */
        public void increment(double increment)
        {
            this.x.increment(increment);
            this.y.increment(increment);
            this.z.increment(increment);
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