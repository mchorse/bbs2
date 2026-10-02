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
import mchorse.bbs_mod.graphics.window.BBSInput;
public class UIModelModeEditor extends UIScrollView implements IModelEditor
{
    /**
     * Temporary (or maybe permanent) disable of the geometry editing. I realized
     * I have no desire to finish it to Blockbench level, so I'll keep it basic
     * just for the pivot point editing.
     */
    public static final boolean GEOMETRY_EDITING_ENABLED = false;

    private static float uvSidebarWidth = 0.22F;

    public final UIModelEditorPanel panel;

    private UIModelOutliner outliner;

    private GizmoTool tool = GizmoTool.TRANSLATE;

    private UIIcon translateToolIcon;
    private UIIcon pivotToolIcon;
    private UIElement viewportTools;
    private UIElement uvSidebar;
    private UIModelUVEditor uvEditor;
    private UIDraggable uvDraggable;

    private boolean uvSidebarShown;
    private boolean active;

    private UIGroupSection groupSection;
    private UICubeSection cubeSection;
    private UIMeshSection meshSection;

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

        this.setVisible(false);
    }

    public GizmoTool getTool()
    {
        return this.tool;
    }

    public void setTool(GizmoTool tool)
    {
        this.tool = tool;
    }

    /* Construction */

    private void createViewportControls()
    {
        this.translateToolIcon = new UIIcon(Icons.ALL_DIRECTIONS, (b) -> this.setTool(GizmoTool.TRANSLATE));
        this.translateToolIcon.highlight(() -> this.tool == GizmoTool.TRANSLATE ? Direction.LEFT : null);
        this.translateToolIcon.tooltip(UIKeys.MODEL_EDITOR_TOOL_TRANSLATE, Direction.RIGHT);
        this.pivotToolIcon = new UIIcon(Icons.ANCHOR, (b) -> this.setTool(GizmoTool.PIVOT));
        this.pivotToolIcon.highlight(() -> this.tool == GizmoTool.PIVOT ? Direction.LEFT : null);
        this.pivotToolIcon.tooltip(UIKeys.MODEL_EDITOR_TOOL_PIVOT, Direction.RIGHT);
        this.viewportTools = UI.column(0, this.translateToolIcon, this.pivotToolIcon);
        this.viewportTools.relative(this.panel.renderer).w(20);
        this.viewportTools.setVisible(false);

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
        this.uvDraggable.cursors(BBSInput.HRESIZE_CURSOR, BBSInput.HRESIZE_CURSOR);
        this.uvDraggable.relative(this.uvSidebar).x(0F).y(0.5F).w(6).h(40).anchor(0.5F, 0.5F);
        this.uvDraggable.setVisible(false);
    }

    /* Mode lifecycle */

    @Override
    public void activate()
    {
        this.active = true;
        this.setVisible(true);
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

    public void updateUVSidebar()
    {
        boolean show = this.active;

        if (!GEOMETRY_EDITING_ENABLED)
        {
            show = false;
        }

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

        if (show)
        {
            this.uvEditor.fitCanvas();
        }
    }

    public void refreshUVEditor()
    {
        if (this.uvEditor != null)
        {
            this.uvEditor.refreshFaces();
        }
    }

    private void renderUVSidebarBackground(UIContext context)
    {
        this.uvSidebar.area.render(context.batcher, BBSColors.a25());
    }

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
        if (!GEOMETRY_EDITING_ENABLED)
        {
            return false;
        }

        ModelFormat format = this.data == null ? null : this.data.getFormat();

        return format == ModelFormat.BBS || format == ModelFormat.GEO;
    }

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
        this.groupSection.bind(group);
        this.cubeSection.bind(cube);
        this.meshSection.bind(mesh != null && !mesh.external ? mesh : null);

        this.resize();

        /* show/hide + bind the right UV sidebar to the current cube selection */
        this.updateUVSidebar();
    }

    public enum GizmoTool
    {
        TRANSLATE, PIVOT
    }
}