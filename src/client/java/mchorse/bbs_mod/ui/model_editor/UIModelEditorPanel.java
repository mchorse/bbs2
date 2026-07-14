package mchorse.bbs_mod.ui.model_editor;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.editor.ModelEditorData;
import mchorse.bbs_mod.cubic.editor.ModelEditorSnapshotUndo;
import mchorse.bbs_mod.cubic.editor.ModelFormat;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.resources.Link;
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
import mchorse.bbs_mod.ui.model_editor.config.UIModelConfigEditor;
import mchorse.bbs_mod.ui.model_editor.model.UIModelModeEditor;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.undo.CompoundUndo;
import mchorse.bbs_mod.utils.undo.IUndo;
import mchorse.bbs_mod.utils.undo.UndoManager;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

/**
 * The model editor: edits the models loaded by the model manager. Depending
 * on the model's format it offers up to three modes — configuration
 * (config.json), model (groups, cubes, meshes) and animation — sharing a
 * resizable sidebar on the left and a 3D viewport on the right.
 *
 * <p>Each mode is a {@link IModelEditor}; the panel keeps exactly one active at
 * a time and coordinates the parts that span all of them — switching modes,
 * the undo/redo history, and the shared viewport/sidebar lifecycle. Everything
 * that belongs to a single mode (its controls, viewport configuration and
 * layout) lives in that mode's editor, installed on {@link IModelEditor#activate()}.</p>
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
    private UIModelAnimationEditor animationView;

    private UIElement topBarActions;
    private UIElement topBarSeparator;
    private UIIcon configModeIcon;
    private UIIcon modelModeIcon;
    private UIIcon animationModeIcon;

    private Mode mode = Mode.CONFIGURATION;

    /** The editor for the current mode; the panel drives its activate/deactivate lifecycle. */
    private IModelEditor activeEditor;

    /** How far apart (ms) two same-slice edits may be and still fold into one undo step. */
    private static final long UNDO_MERGE_WINDOW = 250;
    private static final int UNDO_HISTORY_LIMIT = 50;

    /**
     * Snapshot-based undo history: each edit chokepoint (config, geometry,
     * animation) captures a before/after snapshot of just its own slice. The
     * document is the undo context; the last committed snapshot per slice is
     * the "before" of the next edit (see {@link #pushSnapshot}).
     */
    private UndoManager<ModelEditorData> undoManager;
    private final Map<ModelEditorData.Scope, MapType> committed = new EnumMap<>(ModelEditorData.Scope.class);
    private ModelEditorData.Scope lastEditScope;
    private long lastEditTime;

    /** Set while an undo/redo is applying, so the refresh it triggers can't push a new snapshot. */
    private boolean applyingUndo;

    public UIModelEditorPanel(UIDashboard dashboard)
    {
        super(dashboard);
        this.enableTabs();

        /* Sidebar on the left, viewport filling the rest; the draggable sits
         * on top of both (added last) so it wins the edge's mouse events */
        this.sidebar = new UIElement();
        this.sidebar.relative(this.editor).w(sidebarWidth).minW(200).h(1F);

        /* The viewport is shared by every mode; each editor installs its own
         * interaction and preview configuration when it becomes active (see
         * setMode + IModelEditor.activate). Created before the editors so their
         * viewport controls can anchor to it. */
        this.renderer = new UIModelEditorRenderer();
        this.renderer.relative(this.sidebar).x(1F).wTo(this.editor.area, 1F).h(1F);

        this.configView = new UIModelConfigEditor(this);
        this.configView.relative(this.sidebar).w(1F).h(1F);
        this.modelView = new UIModelModeEditor(this);
        this.modelView.relative(this.sidebar).w(1F).h(1F);
        this.animationView = new UIModelAnimationEditor(this);
        this.animationView.relative(this.sidebar).w(1F).h(1F);
        this.sidebar.add(this.configView, this.modelView, this.animationView);

        this.draggable = new UIDraggable((context) ->
        {
            float w = MathUtils.clamp((context.mouseX - this.editor.area.x) / (float) this.editor.area.w, 0.1F, 0.5F);

            sidebarWidth = w;
            this.sidebar.w(w);
            this.editor.resize();
        });
        this.draggable.cursors(GLFW.GLFW_HRESIZE_CURSOR, GLFW.GLFW_HRESIZE_CURSOR);
        this.draggable.relative(this.sidebar).x(1F).y(0.5F).w(6).h(40).anchor(0.5F, 0.5F);

        /* Assemble the editor area's layers. The controls floating over the
         * viewport belong to their editor (which drives their visibility, layout
         * and rendering); the panel only orders them here — the UV sidebar before
         * the renderer so the viewport's width can resolve from its edge, the
         * overlays after it so they draw on top, the draggables last. */
        this.editor.add(
            this.sidebar,
            this.modelView.getUVSidebar(),
            this.renderer,
            this.animationView.getKeyframeEditor(),
            this.animationView.getPlayIcon(),
            this.modelView.getViewportToolsLayer(),
            this.modelView.getViewportTools(),
            this.draggable,
            this.modelView.getUVDraggable()
        );

        this.splash = new UISplashScreen(this, Icons.POSE, UIKeys.SPLASH_OPEN_MODELS, UIKeys.SPLASH_RECENT_MODELS, ContentType::getRecentModels)
            .banner(Link.assets("textures/banners/bg_model_editor.png"));
        this.splash.relative(this).y(UIDataTabs.TABS_HEIGHT_PX).wTo(this.iconBar.area).h(1F, -UIDataTabs.TABS_HEIGHT_PX);
        this.add(this.splash);

        this.overlay.namesList.setFileIcon(Icons.POSE);

        /* Common CRUD actions live in the task bar strip instead of the sidebar */
        this.iconBar.remove(this.openOverlay);
        this.iconBar.remove(this.saveIcon);

        this.configModeIcon = new UIIcon(Icons.GEAR, (b) -> this.setMode(Mode.CONFIGURATION));
        this.modelModeIcon = new UIIcon(Icons.LIMB, (b) -> this.setMode(Mode.MODEL));
        this.animationModeIcon = new UIIcon(Icons.CURVES, (b) -> this.setMode(Mode.ANIMATION));

        this.configModeIcon.wh(TOP_BAR_BUTTON_SIZE, TOP_BAR_BUTTON_SIZE).tooltip(UIKeys.MODEL_EDITOR_MODES_CONFIGURATION, Direction.TOP);
        this.modelModeIcon.wh(TOP_BAR_BUTTON_SIZE, TOP_BAR_BUTTON_SIZE).tooltip(UIKeys.MODEL_EDITOR_MODES_MODEL, Direction.TOP);
        this.animationModeIcon.wh(TOP_BAR_BUTTON_SIZE, TOP_BAR_BUTTON_SIZE).tooltip(UIKeys.MODEL_EDITOR_MODES_ANIMATION, Direction.TOP);
        this.openOverlay.wh(TOP_BAR_BUTTON_SIZE, TOP_BAR_BUTTON_SIZE).tooltip(UIKeys.PANELS_KEYS_OPEN_DATA_MANAGER, Direction.TOP);
        this.saveIcon.wh(TOP_BAR_BUTTON_SIZE, TOP_BAR_BUTTON_SIZE).tooltip(UIKeys.GENERAL_SAVE, Direction.TOP);

        this.topBarSeparator = new UIElement();
        this.topBarSeparator.wh(TOP_BAR_SEPARATOR_WIDTH, UIDataTabs.TABS_HEIGHT_PX);

        int actionsWidth = 4 * TOP_BAR_BUTTON_SIZE + TOP_BAR_SEPARATOR_WIDTH + TOP_BAR_BUTTON_SIZE;

        this.topBarActions = new UIElement();
        this.topBarActions.relative(this.dashboard.getPanels().taskBar).x(1F).y(0.5F).anchor(1F, 0.5F).wh(actionsWidth, TOP_BAR_BUTTON_SIZE).row(0).resize();
        this.topBarActions.add(new UIRenderable(this::renderTopBarActions), this.configModeIcon, this.modelModeIcon, this.animationModeIcon, this.topBarSeparator, this.saveIcon, this.openOverlay);

        /* Ctrl+Z / Ctrl+Y over everything, focus-independent (mirrors the film editor) */
        this.add(new UIModelEditorUndoKeys(this).full(this));

        this.fill(null);
    }

    public Mode getMode()
    {
        return this.mode;
    }

    /**
     * The shared sidebar host — the three mode editors stack inside it. Animation
     * mode shrinks its height (via this accessor) to make room for the dope sheet.
     */
    public UIElement getSidebar()
    {
        return this.sidebar;
    }

    /**
     * The panel's editor area — the layer host for the viewport and the editors'
     * floating controls. The editors use it to lay out and re-flow those controls.
     */
    public UIElement getEditorArea()
    {
        return this.editor;
    }

    /* Edit chokepoints — the mode editors route their edits here so the shared
     * undo history and dirty state stay in one place. */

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
            this.pushSnapshot(ModelEditorData.Scope.CONFIG);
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
            this.renderer.markPickingDirty();
            this.pushSnapshot(ModelEditorData.Scope.GEOMETRY);
        }
    }

    /**
     * An animation edit came in (a keyframe, a pose, the duration or the
     * animation list): flag unsaved changes and capture an animation undo
     * snapshot. The animation sidebar and dope sheet route their edits here.
     */
    public void animationChanged()
    {
        if (this.data != null)
        {
            this.markDirty();
            this.pushSnapshot(ModelEditorData.Scope.ANIMATION);
        }
    }

    /**
     * A model edit that changes serialized geometry but needs no buffer rebuild
     * — a group's pivot, rotation or scale (its transform, not its shape). Flags
     * unsaved changes and captures a geometry undo snapshot.
     */
    public void modelChanged()
    {
        if (this.data != null)
        {
            this.markDirty();
            this.pushSnapshot(ModelEditorData.Scope.GEOMETRY);
        }
    }

    /**
     * A structural edit that spans several slices at once — a group rename
     * rewrites the group id (geometry), the config's bone references and the
     * animation part keys. Captures one compound undo step covering all of
     * them, so a single undo reverts the whole rename atomically.
     */
    public void documentChanged()
    {
        if (this.data == null)
        {
            return;
        }

        this.markDirty();

        if (this.applyingUndo || this.undoManager == null)
        {
            return;
        }

        List<IUndo<ModelEditorData>> undos = new ArrayList<>();

        for (ModelEditorData.Scope scope : ModelEditorData.Scope.values())
        {
            MapType after = this.data.snapshot(scope);

            if (after != null)
            {
                undos.add(new ModelEditorSnapshotUndo(scope, this.committed.get(scope), after));
                this.committed.put(scope, after);
            }
        }

        if (!undos.isEmpty())
        {
            /* discrete op — don't let it merge with an adjacent gesture either way */
            this.undoManager.markLastUndoNoMerging();
            this.undoManager.pushUndo(new CompoundUndo<>(undos).noMerging());
            this.lastEditScope = null;
        }
    }

    /**
     * Capture an undo step for one slice of the document: a snapshot of its
     * current state paired against the last committed one. A rapid burst of
     * same-slice edits (a gizmo drag, a value scrub) folds into a single step;
     * a pause longer than {@link #UNDO_MERGE_WINDOW} or a switch to another
     * slice starts a new one.
     */
    private void pushSnapshot(ModelEditorData.Scope scope)
    {
        if (this.data == null || this.applyingUndo || this.undoManager == null)
        {
            return;
        }

        MapType before = this.committed.get(scope);
        MapType after = this.data.snapshot(scope);

        if (after == null)
        {
            return;
        }

        long now = System.currentTimeMillis();

        if (this.lastEditScope != scope || now - this.lastEditTime > UNDO_MERGE_WINDOW)
        {
            /* close off the previous gesture so this edit can't merge into it */
            this.undoManager.markLastUndoNoMerging();
        }

        this.undoManager.pushUndo(new ModelEditorSnapshotUndo(scope, before, after));
        this.committed.put(scope, after);
        this.lastEditScope = scope;
        this.lastEditTime = now;
    }

    public void undo()
    {
        if (this.data != null && this.undoManager != null && this.undoManager.undo(this.data))
        {
            /* the next edit must not merge into the entry we just stepped back onto */
            this.undoManager.markLastUndoNoMerging();
        }
    }

    public void redo()
    {
        if (this.data != null && this.undoManager != null && this.undoManager.redo(this.data))
        {
            this.undoManager.markLastUndoNoMerging();
        }
    }

    /**
     * Apply the UI side of an undo/redo: the manager has already restored the
     * document slice, so sync the committed baseline and refresh whatever the
     * restored slice drives (config fields, the outliner + buffers, or the
     * animation list + dope sheet).
     */
    private void handleUndo(IUndo<ModelEditorData> undo, boolean redo)
    {
        if (this.data == null)
        {
            return;
        }

        /* the manager already restored the data slice(s); gather which ones so
         * we refresh their UI and re-sync the committed baseline (a compound —
         * e.g. a rename — restores several at once) */
        EnumSet<ModelEditorData.Scope> scopes = EnumSet.noneOf(ModelEditorData.Scope.class);

        this.collectUndoScopes(undo, redo, scopes);

        if (scopes.isEmpty())
        {
            return;
        }

        this.lastEditScope = null;
        this.applyingUndo = true;

        try
        {
            /* geometry first (rebuilds the model the others read), then config,
             * then animation (its dope sheet mirrors the restored hierarchy) */
            if (scopes.contains(ModelEditorData.Scope.GEOMETRY))
            {
                this.data.rebuildBuffers();
                this.renderer.markPickingDirty();
                this.modelView.fill(this.data);
            }

            if (scopes.contains(ModelEditorData.Scope.CONFIG))
            {
                this.configView.fill(this.data);
            }

            if (scopes.contains(ModelEditorData.Scope.ANIMATION))
            {
                this.animationView.refreshAfterUndo();
            }
        }
        finally
        {
            this.applyingUndo = false;
        }

        this.markDirty();
    }

    /** Walk an undo (possibly a compound), collecting the slices it restored and re-syncing their baselines. */
    private void collectUndoScopes(IUndo<ModelEditorData> undo, boolean redo, EnumSet<ModelEditorData.Scope> scopes)
    {
        if (undo instanceof ModelEditorSnapshotUndo snapshot)
        {
            ModelEditorData.Scope scope = snapshot.getScope();

            this.committed.put(scope, snapshot.getState(redo));
            scopes.add(scope);
        }
        else if (undo instanceof CompoundUndo)
        {
            for (IUndo<ModelEditorData> child : ((CompoundUndo<ModelEditorData>) undo).getUndos())
            {
                this.collectUndoScopes(child, redo, scopes);
            }
        }
    }

    /**
     * Reset the undo history for a freshly loaded (or cleared) document and
     * capture the starting snapshot of each slice as the baseline the first
     * edit diffs against.
     */
    private void resetUndo()
    {
        this.undoManager = new UndoManager<>(UNDO_HISTORY_LIMIT);
        this.undoManager.setCallback(this::handleUndo);
        this.committed.clear();
        this.lastEditScope = null;

        if (this.data != null)
        {
            for (ModelEditorData.Scope scope : ModelEditorData.Scope.values())
            {
                MapType snapshot = this.data.snapshot(scope);

                if (snapshot != null)
                {
                    this.committed.put(scope, snapshot);
                }
            }
        }
    }

    @Override
    public void update()
    {
        super.update();

        if (this.activeEditor != null)
        {
            this.activeEditor.tick();
        }
    }

    /**
     * Switch the active mode: deactivate the current editor, clear the shared
     * viewport's interactions, then activate the new one — which shows its
     * controls, installs its own viewport configuration and applies its layout.
     * Falls back to configuration mode when the requested one isn't available
     * for this model's format.
     */
    public void setMode(Mode mode)
    {
        if (!this.isModeAvailable(mode))
        {
            mode = Mode.CONFIGURATION;
        }

        this.mode = mode;

        IModelEditor next = this.editorFor(mode);

        if (this.activeEditor != null && this.activeEditor != next)
        {
            this.activeEditor.deactivate();
        }

        this.activeEditor = next;

        this.renderer.resetInteractions();
        next.activate();

        this.editor.resize();
    }

    private IModelEditor editorFor(Mode mode)
    {
        return switch (mode)
        {
            case MODEL -> this.modelView;
            case ANIMATION -> this.animationView;
            default -> this.configView;
        };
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
        this.animationView.fill(data);
        this.setMode(Mode.CONFIGURATION);

        this.resetUndo();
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
        this.renderTopBarButton(context, this.openOverlay, false);
    }

    @Override
    public void resize()
    {
        int top = this.getContentTopOffsetPx();

        this.splash.y(top).h(1F, -top);

        super.resize();
    }

    @Override
    public void render(UIContext context)
    {
        /* Fill the editor region behind everything so the sidebar, viewport
         * and dope sheet don't float over a transparent panel; the viewport
         * gets a darker tint on top, mirroring the film editor's preview */
        if (this.data != null)
        {
            this.editor.area.render(context.batcher, BBSColors.a50());
            /* the sidebar drops to a deeper surface so its a100 sections (and
             * the a25 inputs inside them) read as raised rather than blending in
             * (model mode's UV sidebar paints its own matching surface) */
            this.sidebar.area.render(context.batcher, BBSColors.a25());
        }

        super.render(context);
    }
}
