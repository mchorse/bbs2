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
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.utils.UIDraggable;
import mchorse.bbs_mod.ui.model_editor.animation.UIModelAnimationEditor;
import mchorse.bbs_mod.ui.model_editor.config.UIModelConfigEditor;
import mchorse.bbs_mod.ui.model_editor.model.UIModelModeEditor;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.undo.IUIUndoProvider;
import mchorse.bbs_mod.ui.utils.undo.UIUndoKeys;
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
public class UIModelEditorPanel extends UIDataDashboardPanel<ModelEditorData> implements IUIUndoProvider
{
    public enum Mode
    {
        CONFIGURATION, MODEL, ANIMATION
    }

    /** Sidebar width as a fraction of the editor area, persists per-session. */
    private static float sidebarWidth = 0.25F;

    public UIModelEditorRenderer renderer;

    private UIElement sidebar;
    private UIDraggable draggable;
    private UIModelConfigEditor configView;
    private UIModelModeEditor modelView;
    private UIModelAnimationEditor animationView;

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

    /**
     * The UI focus (mode + selection) as of the last committed snapshot — the
     * "before" focus the next edit's undo step restores. Each snapshot pairs this
     * against the focus captured at edit time (see {@link #pushSnapshot}), so
     * undo/redo returns the editor to where the edit was made.
     */
    private ModelEditorUIState committedUI;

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
        this.configView.full(this.sidebar);
        this.modelView = new UIModelModeEditor(this);
        this.modelView.full(this.sidebar);
        this.animationView = new UIModelAnimationEditor(this);
        this.animationView.full(this.sidebar);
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
            this.modelView.getViewportTools(),
            this.draggable,
            this.modelView.getUVDraggable()
        );

        this.setupSplash(new UISplashScreen(this, Icons.POSE, UIKeys.SPLASH_OPEN_MODELS, UIKeys.SPLASH_RECENT_MODELS, ContentType::getRecentModels)
            .banner(Link.assets("textures/banners/bg_model_editor.png")));

        this.overlay.namesList.setFileIcon(Icons.POSE);

        /* Common CRUD actions live in the task bar strip instead of the sidebar */
        this.detachSidebarCrudIconsForTopBar();

        this.configModeIcon = new UIIcon(Icons.GEAR, (b) -> this.setMode(Mode.CONFIGURATION));
        this.modelModeIcon = new UIIcon(Icons.LIMB, (b) -> this.setMode(Mode.MODEL));
        this.animationModeIcon = new UIIcon(Icons.CURVES, (b) -> this.setMode(Mode.ANIMATION));

        this.topBarIcon(this.configModeIcon, UIKeys.MODEL_EDITOR_MODES_CONFIGURATION);
        this.topBarIcon(this.modelModeIcon, UIKeys.MODEL_EDITOR_MODES_MODEL);
        this.topBarIcon(this.animationModeIcon, UIKeys.MODEL_EDITOR_MODES_ANIMATION);

        /* Highlight the icon of the currently active mode (only once a model is loaded) */
        this.configModeIcon.highlight(() -> this.data != null && this.mode == Mode.CONFIGURATION ? Direction.BOTTOM : null);
        this.modelModeIcon.highlight(() -> this.data != null && this.mode == Mode.MODEL ? Direction.BOTTOM : null);
        this.animationModeIcon.highlight(() -> this.data != null && this.mode == Mode.ANIMATION ? Direction.BOTTOM : null);

        this.setupTopBarActions(this.configModeIcon, this.modelModeIcon, this.animationModeIcon, this.topBarSeparator, this.saveIcon, this.openOverlay);

        /* Ctrl+Z / Ctrl+Y over everything, focus-independent (mirrors the film editor) */
        this.add(new UIUndoKeys(this, UIKeys.MODEL_EDITOR_TITLE).full(this));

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

        ModelEditorUIState beforeUI = this.committedUI;
        ModelEditorUIState afterUI = this.captureUIState();
        List<IUndo<ModelEditorData>> undos = new ArrayList<>();

        for (ModelEditorData.Scope scope : ModelEditorData.Scope.values())
        {
            MapType after = this.data.snapshot(scope);

            if (after != null)
            {
                undos.add(new ModelEditorSnapshotUndo(scope, this.committed.get(scope), after, beforeUI, afterUI));
                this.committed.put(scope, after);
            }
        }

        if (!undos.isEmpty())
        {
            /* discrete op — don't let it merge with an adjacent gesture either way */
            this.undoManager.markLastUndoNoMerging();
            this.undoManager.pushUndo(new CompoundUndo<>(undos).noMerging());
            this.committedUI = afterUI;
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

        ModelEditorUIState beforeUI = this.committedUI;
        ModelEditorUIState afterUI = this.captureUIState();

        long now = System.currentTimeMillis();

        if (this.lastEditScope != scope || now - this.lastEditTime > UNDO_MERGE_WINDOW)
        {
            /* close off the previous gesture so this edit can't merge into it */
            this.undoManager.markLastUndoNoMerging();
        }

        this.undoManager.pushUndo(new ModelEditorSnapshotUndo(scope, before, after, beforeUI, afterUI));
        this.committed.put(scope, after);
        this.committedUI = afterUI;
        this.lastEditScope = scope;
        this.lastEditTime = now;
    }

    @Override
    public void undo()
    {
        if (this.data != null && this.undoManager != null && this.undoManager.undo(this.data))
        {
            /* the next edit must not merge into the entry we just stepped back onto */
            this.undoManager.markLastUndoNoMerging();
            UIUtils.playClick();
        }
    }

    @Override
    public void redo()
    {
        if (this.data != null && this.undoManager != null && this.undoManager.redo(this.data))
        {
            this.undoManager.markLastUndoNoMerging();
            UIUtils.playClick();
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

            /* return to the mode and selection the edit was made in, so it is
             * visible what the step changed (especially across modes) */
            ModelEditorUIState state = this.findUIState(undo, redo);

            if (state != null)
            {
                this.applyUIState(state);
                this.committedUI = state;
            }
        }
        finally
        {
            this.applyingUndo = false;
        }

        this.markDirty();
    }

    /** Find the UI focus an undo (possibly a compound) restores in the given direction. */
    private ModelEditorUIState findUIState(IUndo<ModelEditorData> undo, boolean redo)
    {
        if (undo instanceof ModelEditorSnapshotUndo snapshot)
        {
            return snapshot.getUIState(redo) instanceof ModelEditorUIState state ? state : null;
        }
        else if (undo instanceof CompoundUndo)
        {
            /* every child of a compound was captured in the same UI state, so the first is enough */
            for (IUndo<ModelEditorData> child : ((CompoundUndo<ModelEditorData>) undo).getUndos())
            {
                ModelEditorUIState state = this.findUIState(child, redo);

                if (state != null)
                {
                    return state;
                }
            }
        }

        return null;
    }

    /** Capture the current UI focus: the active mode and its selection. */
    private ModelEditorUIState captureUIState()
    {
        return new ModelEditorUIState(
            this.mode,
            this.configView.getSelectedPanel(),
            this.modelView.getSelectedGroup(),
            this.modelView.getSelectedCubeIndex(),
            this.modelView.getSelectedMeshIndex(),
            this.animationView.getSelectedAnimationId(),
            this.animationView.getSelectedGroupId()
        );
    }

    /** Restore a captured UI focus: switch to its mode and re-select what it held. */
    private void applyUIState(ModelEditorUIState state)
    {
        this.setMode(state.mode);
        this.configView.selectPanel(state.configPanel);
        this.modelView.restoreSelection(state.modelGroup, state.modelCube, state.modelMesh);
        this.animationView.restoreSelection(state.animation, state.animationGroup);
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
        this.committedUI = this.captureUIState();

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
        this.updateSplashVisibility();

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
