package mchorse.bbs_mod.ui.model_editor;

import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.editor.ModelEditorData;
import mchorse.bbs_mod.cubic.editor.ModelFormat;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.ContentType;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.dashboard.panels.UIDataDashboardPanel;
import mchorse.bbs_mod.ui.dashboard.panels.UISplashScreen;
import mchorse.bbs_mod.ui.dashboard.panels.overlay.UICRUDOverlayPanel;
import mchorse.bbs_mod.ui.dashboard.panels.tabs.DataTab;
import mchorse.bbs_mod.ui.dashboard.panels.tabs.UIDataTabs;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.utils.UIDraggable;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.pose.Pose;
import org.lwjgl.glfw.GLFW;

/**
 * The model editor: edits the models loaded by the model manager. Depending
 * on the model's format it offers up to three modes — configuration
 * (config.json), model (groups, cubes, meshes) and animation — sharing a
 * resizable sidebar on the left and a 3D viewport on the right.
 */
public class UIModelEditorPanel extends UIDataDashboardPanel<ModelEditorData>
{
    public enum Mode
    {
        CONFIGURATION, MODEL, ANIMATION
    }

    /** Sidebar width as a fraction of the editor area, persists per-session. */
    private static float sidebarWidth = 0.25F;

    public UIModelEditorRenderer renderer;
    public UISplashScreen splash;

    private UIElement sidebar;
    private UIDraggable draggable;
    private UIModelConfigEditor configView;
    private UIModelModeEditor modelView;
    private UIElement animationView;

    private UIElement topBarActions;
    private UIElement topBarSeparator;
    private UIIcon configModeIcon;
    private UIIcon modelModeIcon;
    private UIIcon animationModeIcon;
    private UIIcon openModelMenu;

    private Mode mode = Mode.CONFIGURATION;

    public UIModelEditorPanel(UIDashboard dashboard)
    {
        super(dashboard);
        this.enableTabs();

        /* Sidebar on the left, viewport filling the rest; the draggable sits
         * on top of both (added last) so it wins the edge's mouse events */
        this.sidebar = new UIElement();
        this.sidebar.relative(this.editor).w(sidebarWidth).minW(200).h(1F);

        this.configView = new UIModelConfigEditor(this);
        this.configView.relative(this.sidebar).w(1F).h(1F);
        this.modelView = new UIModelModeEditor(this);
        this.modelView.relative(this.sidebar).w(1F).h(1F);
        this.animationView = new UIElement();
        this.animationView.relative(this.sidebar).w(1F).h(1F);
        this.sidebar.add(this.configView, this.modelView, this.animationView);

        this.renderer = new UIModelEditorRenderer();
        this.renderer.relative(this.sidebar).x(1F).wTo(this.editor.area, 1F).h(1F);
        this.renderer.setPoseSupplier(this::getPreviewPose);
        this.renderer.setupGizmo(
            () -> this.data != null && this.mode == Mode.MODEL,
            () -> this.mode == Mode.MODEL ? this.modelView.getSelectedGroup() : null,
            () -> this.modelView.getGroupTransform(),
            (bone) -> this.modelView.selectGroup(bone)
        );

        this.draggable = new UIDraggable((context) ->
        {
            float w = MathUtils.clamp((context.mouseX - this.editor.area.x) / (float) this.editor.area.w, 0.1F, 0.5F);

            sidebarWidth = w;
            this.sidebar.w(w);
            this.editor.resize();
        });
        this.draggable.cursors(GLFW.GLFW_HRESIZE_CURSOR, GLFW.GLFW_HRESIZE_CURSOR);
        this.draggable.relative(this.sidebar).x(1F).y(0.5F).w(6).h(40).anchor(0.5F, 0.5F);

        this.editor.add(this.sidebar, this.renderer, this.draggable);

        this.splash = new UISplashScreen(this, Icons.POSE, UIKeys.SPLASH_OPEN_MODELS, UIKeys.SPLASH_RECENT_MODELS, ContentType::getRecentModels);
        this.splash.relative(this).y(UIDataTabs.TABS_HEIGHT_PX).wTo(this.iconBar.area).h(1F, -UIDataTabs.TABS_HEIGHT_PX);
        this.add(this.splash);

        this.overlay.namesList.setFileIcon(Icons.POSE);

        /* Common CRUD actions live in the task bar strip instead of the sidebar */
        this.iconBar.remove(this.openOverlay);
        this.iconBar.remove(this.saveIcon);

        this.configModeIcon = new UIIcon(Icons.GEAR, (b) -> this.setMode(Mode.CONFIGURATION));
        this.modelModeIcon = new UIIcon(Icons.LIMB, (b) -> this.setMode(Mode.MODEL));
        this.animationModeIcon = new UIIcon(Icons.CURVES, (b) -> this.setMode(Mode.ANIMATION));
        this.openModelMenu = new UIIcon(Icons.MORE, (b) -> this.openListOverlay());

        this.configModeIcon.wh(TOP_BAR_BUTTON_SIZE, TOP_BAR_BUTTON_SIZE).tooltip(UIKeys.MODEL_EDITOR_MODES_CONFIGURATION, Direction.TOP);
        this.modelModeIcon.wh(TOP_BAR_BUTTON_SIZE, TOP_BAR_BUTTON_SIZE).tooltip(UIKeys.MODEL_EDITOR_MODES_MODEL, Direction.TOP);
        this.animationModeIcon.wh(TOP_BAR_BUTTON_SIZE, TOP_BAR_BUTTON_SIZE).tooltip(UIKeys.MODEL_EDITOR_MODES_ANIMATION, Direction.TOP);
        this.openModelMenu.wh(TOP_BAR_BUTTON_SIZE, TOP_BAR_BUTTON_SIZE).tooltip(UIKeys.PANELS_KEYS_OPEN_DATA_MANAGER, Direction.TOP);
        this.saveIcon.wh(TOP_BAR_BUTTON_SIZE, TOP_BAR_BUTTON_SIZE).tooltip(UIKeys.GENERAL_SAVE, Direction.TOP);

        this.topBarSeparator = new UIElement();
        this.topBarSeparator.wh(TOP_BAR_SEPARATOR_WIDTH, UIDataTabs.TABS_HEIGHT_PX);

        int actionsWidth = 4 * TOP_BAR_BUTTON_SIZE + TOP_BAR_SEPARATOR_WIDTH + TOP_BAR_BUTTON_SIZE;

        this.topBarActions = new UIElement();
        this.topBarActions.relative(this.dashboard.getPanels().taskBar).x(1F).y(0.5F).anchor(1F, 0.5F).wh(actionsWidth, TOP_BAR_BUTTON_SIZE).row(0).resize();
        this.topBarActions.add(new UIRenderable(this::renderTopBarActions), this.configModeIcon, this.modelModeIcon, this.animationModeIcon, this.topBarSeparator, this.saveIcon, this.openModelMenu);

        this.fill(null);
    }

    public Mode getMode()
    {
        return this.mode;
    }

    /**
     * A config value changed: flag unsaved changes and re-apply the config
     * onto the working copy so the viewport previews it immediately.
     */
    public void configChanged()
    {
        if (this.data != null)
        {
            this.markDirty();
            this.data.getModelInstance().applyConfig(this.data.config);
        }
    }

    /**
     * The model's geometry changed: flag unsaved changes and re-bake the
     * working copy's render buffers so the viewport shows the change.
     */
    public void geometryChanged()
    {
        if (this.data != null)
        {
            this.markDirty();
            this.data.rebuildBuffers();
        }
    }

    /**
     * The pose previewed in the viewport: the sneaking pose while its config
     * section is being edited, the plain bind pose otherwise.
     */
    private Pose getPreviewPose()
    {
        if (this.data != null && this.mode == Mode.CONFIGURATION && this.configView.isPoseSectionExpanded())
        {
            return this.data.config.sneakingPose.get();
        }

        return null;
    }

    public void setMode(Mode mode)
    {
        if (!this.isModeAvailable(mode))
        {
            mode = Mode.CONFIGURATION;
        }

        this.mode = mode;

        this.configView.setVisible(mode == Mode.CONFIGURATION);
        this.modelView.setVisible(mode == Mode.MODEL);
        this.animationView.setVisible(mode == Mode.ANIMATION);
    }

    public boolean isModeAvailable(Mode mode)
    {
        if (this.data == null)
        {
            return false;
        }

        ModelFormat format = this.data.getFormat();

        if (mode == Mode.MODEL)
        {
            return format.modelMode;
        }
        else if (mode == Mode.ANIMATION)
        {
            return format.animationMode;
        }

        return true;
    }

    @Override
    protected IKey getTitle()
    {
        return UIKeys.MODEL_EDITOR_TITLE;
    }

    @Override
    public ContentType getType()
    {
        return ContentType.MODELS;
    }

    @Override
    public Icon getTabIcon(DataTab tab)
    {
        return tab != null && tab.dataId == null ? Icons.SEARCH : Icons.POSE;
    }

    @Override
    protected UICRUDOverlayPanel createOverlayPanel()
    {
        return new UIModelOverlayPanel(this.getTitle(), this, this::pickData);
    }

    @Override
    protected int getSidebarWidthPx()
    {
        return 0;
    }

    @Override
    public UIElement getTaskbarActions()
    {
        return this.topBarActions;
    }

    @Override
    protected boolean shouldAutoOpenListOnFirstResize()
    {
        return false;
    }

    @Override
    public void fill(ModelEditorData data)
    {
        ModelEditorData old = this.data;

        super.fill(data);

        /* the replaced document's working copy holds GPU buffers (BOBJ VAOs) */
        if (old != null && old != data)
        {
            old.delete();
        }
    }

    @Override
    protected void fillData(ModelEditorData data)
    {
        this.splash.setVisible(data == null);

        this.configModeIcon.setEnabled(data != null);
        this.modelModeIcon.setEnabled(data != null && this.isModeAvailable(Mode.MODEL));
        this.animationModeIcon.setEnabled(data != null && this.isModeAvailable(Mode.ANIMATION));

        if (data != null)
        {
            ModelInstance model = data.getModelInstance();

            /* build render buffers like the game does — big models are far too
             * slow through the immediate path; geometry edits must go through
             * ModelEditorData.rebuildBuffers() to show up */
            model.setup();

            this.renderer.setModel(model);
            this.renderer.reset();
        }
        else
        {
            this.renderer.setModel(null);
        }

        this.configView.fill(data);
        this.modelView.fill(data);
        this.setMode(Mode.CONFIGURATION);
    }

    private void renderTopBarActions(UIContext context)
    {
        if (this.topBarActions == null || !this.topBarActions.isVisible())
        {
            return;
        }

        boolean hasData = this.data != null;

        this.renderTopBarButton(context, this.configModeIcon, hasData && this.mode == Mode.CONFIGURATION);
        this.renderTopBarButton(context, this.modelModeIcon, hasData && this.mode == Mode.MODEL);
        this.renderTopBarButton(context, this.animationModeIcon, hasData && this.mode == Mode.ANIMATION);
        this.renderTopBarSeparator(context, this.topBarSeparator);
        this.renderSaveFlash(context);
        this.renderTopBarButton(context, this.saveIcon, false);
        this.renderTopBarButton(context, this.openModelMenu, false);
    }

    @Override
    public void resize()
    {
        int top = this.getContentTopOffsetPx();

        this.splash.y(top).h(1F, -top);

        super.resize();
    }
}