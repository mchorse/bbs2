package mchorse.bbs_mod.ui.model_editor.model;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelData;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.data.model.ModelMesh;
import mchorse.bbs_mod.cubic.editor.ModelEditorData;
import mchorse.bbs_mod.cubic.editor.ModelFormat;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.UIGizmoTransformEditor;
import mchorse.bbs_mod.ui.framework.elements.utils.UIDraggable;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.model_editor.IModelEditor;
import mchorse.bbs_mod.ui.model_editor.UIModelEditorPanel;
import mchorse.bbs_mod.ui.model_editor.UIModelEditorRenderer;
import mchorse.bbs_mod.ui.model_editor.model.sections.UICubeSection;
import mchorse.bbs_mod.ui.model_editor.model.sections.UIGroupSection;
import mchorse.bbs_mod.ui.model_editor.model.sections.UIMeshSection;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.MathUtils;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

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

    /* package-visible so the element sections (GroupSection / CubeSection / MeshSection)
     * can reach the shared renderer and the geometryChanged / modelChanged chokepoints */
    public final UIModelEditorPanel panel;

    private UIModelOutliner outliner;

    /** The gizmo tool, shared by all selection kinds; the viewport tool icons switch it. */
    private GizmoTool tool = GizmoTool.TRANSLATE;

    /* Viewport controls that float over the shared 3D preview (they live in the
     * panel's editor area, but model mode owns and drives them). The two gizmo
     * tool icons switch what the gizmo drag moves; the right UV sidebar holds the
     * UV editor and is shown throughout model mode (see updateUVSidebar). */
    private UIIcon translateToolIcon;
    private UIIcon pivotToolIcon;
    private UIElement viewportTools;
    private UIElement uvSidebar;
    private UIModelUVEditor uvEditor;
    private UIDraggable uvDraggable;
    /** Whether the right UV sidebar is currently shown (so layout only re-flows on a change). */
    private boolean uvSidebarShown;

    /** Whether model mode is the active editor (drives the UV sidebar and the tool icons). */
    private boolean active;

    /* The three element property editors, one per selectable kind. Each owns a
     * UISection of numeric rows plus a bare gizmo driven off a proxy transform: the
     * shared plumbing lives in UIElementSection, the per-kind data mapping in the
     * subclass. fillProperties binds the picked row's kind and parks the others. */
    private UIGroupSection groupSection;
    private UICubeSection cubeSection;
    private UIMeshSection meshSection;

    /* package-visible: the outliner renames groups on the shared document */
    ModelEditorData data;

    public UIModelModeEditor(UIModelEditorPanel panel)
    {
        super();

        this.panel = panel;

        this.column(UIConstants.MARGIN).vertical().stretch().scroll().padding(UIConstants.SCROLL_PADDING);
        this.scroll.cancelScrolling().opposite();

        this.outliner = new UIModelOutliner(this);
        this.add(UI.label(UIKeys.MODEL_EDITOR_MODEL_GROUPS), this.outliner.getTree());
        this.groupSection = new UIGroupSection(this);
        this.cubeSection = new UICubeSection(this);
        this.meshSection = new UIMeshSection(this);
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
        this.translateToolIcon.highlight(() -> this.tool == GizmoTool.TRANSLATE ? Direction.LEFT : null);
        this.translateToolIcon.tooltip(UIKeys.MODEL_EDITOR_TOOL_TRANSLATE, Direction.RIGHT);
        this.pivotToolIcon = new UIIcon(Icons.ANCHOR, (b) -> this.setTool(GizmoTool.PIVOT));
        this.pivotToolIcon.highlight(() -> this.tool == GizmoTool.PIVOT ? Direction.LEFT : null);
        this.pivotToolIcon.tooltip(UIKeys.MODEL_EDITOR_TOOL_PIVOT, Direction.RIGHT);
        this.viewportTools = UI.column(0, this.translateToolIcon, this.pivotToolIcon);
        this.viewportTools.relative(this.panel.renderer).w(20);
        this.viewportTools.setVisible(false);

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
        uvContent.full(this.uvSidebar);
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

        renderer.setupGizmo(() -> this.data != null, this.outliner::getGizmoOwnerGroup, this::getActiveTransform, this.outliner::selectGroup, () -> false);
        renderer.setGizmoElement(this.outliner::isPivotedElementSelected);
        renderer.setupElementPicking(() -> true, (pick) -> this.outliner.selectElement(pick.cube(), pick.mesh()));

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

        this.uvEditor.setCube(show ? this.outliner.getSelectedCube() : null);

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

    /**
     * Move a group and everything under it by {@code delta} (in model units):
     * shift the group's own pivot, bake the delta into each cube (origin + pivot,
     * regenerating quads) and each non-external mesh (origin + vertices), then
     * recurse into child groups. This is what makes the Translate tool / Position
     * row move the whole construction rather than just the rotation centre.
     *
     * <p>Package-visible: {@link UIGroupSection} bakes a subtree move through here.</p>
     */
    public void translateSubtree(ModelGroup group, Vector3f delta)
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

    /** Shift a mesh's pivot and all of its baked vertices (base + shape keys) by {@code delta}. Package-visible for {@link UIMeshSection} and {@link #translateSubtree}. */
    public void translateMesh(ModelMesh mesh, Vector3f delta)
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

    /* UI state (for undo/redo focus restoration) — delegated to the outliner */

    public String getSelectedGroup()
    {
        return this.outliner.getSelectedRowGroup();
    }

    public int getSelectedCubeIndex()
    {
        return this.outliner.getSelectedCubeIndex();
    }

    public int getSelectedMeshIndex()
    {
        return this.outliner.getSelectedMeshIndex();
    }

    /** Restore the outliner selection by stable identity after an undo/redo. */
    public void restoreSelection(String groupId, int cubeIndex, int meshIndex)
    {
        this.outliner.restoreSelection(groupId, cubeIndex, meshIndex);
    }

    /* Selection accessors */

    public Model model()
    {
        return this.data == null || !(this.data.getModelInstance().getModel() instanceof Model model) ? null : model;
    }

    public boolean canEditGeometry()
    {
        ModelFormat format = this.data == null ? null : this.data.getFormat();

        return format == ModelFormat.BBS || format == ModelFormat.GEO;
    }

    /** The transform controller the viewport gizmo should drive for the current selection. */
    public UIGizmoTransformEditor getActiveTransform()
    {
        if (this.outliner.getSelectedCube() != null)
        {
            return this.cubeSection.getGizmo();
        }

        if (this.outliner.getGizmoMesh() != null)
        {
            return this.meshSection.getGizmo();
        }

        return this.groupSection.getGizmo();
    }

    /**
     * If the cube maintains a box UV net, re-lay it out from its stored offset and
     * mirror so its six per-face UVs stay a correct box arrangement as the cube's
     * dimensions change. The per-face UVs remain the canonical, rendered data — this
     * only keeps them in sync while the Box UV Layout toggle is on.
     */
    public void maintainBoxUV(ModelCube cube)
    {
        if (cube != null && cube.boxUV)
        {
            cube.setupBoxUV(cube.boxUVOffset, cube.boxUVMirror);
            this.refreshUVEditor();
        }
    }

    /* Filling */

    public void fill(ModelEditorData data)
    {
        this.data = data;

        this.outliner.fillTree();
    }

    public void fillProperties()
    {
        ModelGroup group = this.outliner.getSelectedGroup();
        ModelCube cube = this.outliner.getSelectedCube();
        ModelMesh mesh = this.outliner.getSelectedMesh();
        boolean geometry = this.canEditGeometry();

        /* Only the section matching the picked row lives in the sidebar — the
         * others aren't hidden, they're absent, so no blank space is reserved */
        UISection section = null;

        if (group != null)
        {
            section = this.groupSection.getSection();
        }
        else if (geometry && cube != null)
        {
            section = this.cubeSection.getSection();
        }
        else if (geometry && mesh != null && !mesh.external)
        {
            section = this.meshSection.getSection();
        }

        this.remove(this.groupSection.getSection());
        this.remove(this.cubeSection.getSection());
        this.remove(this.meshSection.getSection());

        if (section != null)
        {
            this.add(section);
        }

        /* Each section binds the picked row's element (or null to park its gizmo);
         * the base handles row binding, proxy sync and the gizmo hand-off. Cube takes
         * the raw row cube — its section visibility is gated on geometry above. */
        this.groupSection.bind(group);
        this.cubeSection.bind(cube);
        this.meshSection.bind(mesh != null && !mesh.external ? mesh : null);

        this.resize();

        /* show/hide + bind the right UV sidebar to the current cube selection */
        this.updateUVSidebar();
    }
}