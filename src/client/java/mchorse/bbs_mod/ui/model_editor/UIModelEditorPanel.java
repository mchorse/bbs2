package mchorse.bbs_mod.ui.model_editor;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.data.animation.Animation;
import mchorse.bbs_mod.cubic.data.animation.AnimationPart;
import mchorse.bbs_mod.cubic.data.animation.MolangVector;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.editor.ModelEditorData;
import mchorse.bbs_mod.cubic.editor.ModelEditorSnapshotUndo;
import mchorse.bbs_mod.cubic.editor.ModelFormat;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.ContentType;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.dashboard.panels.UIDashboardPanels;
import mchorse.bbs_mod.ui.dashboard.panels.UIDataDashboardPanel;
import mchorse.bbs_mod.ui.dashboard.panels.UISplashScreen;
import mchorse.bbs_mod.ui.dashboard.panels.overlay.UICRUDOverlayPanel;
import mchorse.bbs_mod.ui.dashboard.panels.tabs.DataTab;
import mchorse.bbs_mod.ui.dashboard.panels.tabs.UIDataTabs;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.UIGizmoTransformEditor;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeEditor;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeGroup;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.graphs.UIKeyframeDopeSheet;
import mchorse.bbs_mod.ui.framework.elements.utils.UIDraggable;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.Timer;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.KeyframeSegment;
import mchorse.bbs_mod.utils.undo.CompoundUndo;
import mchorse.bbs_mod.utils.undo.IUndo;
import mchorse.bbs_mod.utils.undo.UndoManager;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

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

    /** Right UV sidebar width as a fraction of the editor area (model mode), persists per-session. */
    private static float uvSidebarWidth = 0.22F;

    /** Height fraction of the sidebar + viewport while the full-width dope sheet sits below them. */
    private static final float ANIMATION_VIEWPORT_HEIGHT = 0.65F;

    /** Track colors for the dope sheet's translate/scale/rotate channels. */
    private static final int[] CHANNEL_COLORS = {0xFF5555, 0x55FF55, 0x5599FF};

    public UIModelEditorRenderer renderer;
    public UISplashScreen splash;
    public UIKeyframeEditor keyframeEditor;

    private UIElement sidebar;
    private UIDraggable draggable;
    private UIElement uvSidebar;
    private UIModelUVEditor uvEditor;
    private UIDraggable uvDraggable;
    /** Whether the right UV sidebar is currently shown (so layout only re-flows on a change). */
    private boolean uvSidebarShown;
    private UIIcon playIcon;
    private UIIcon translateToolIcon;
    private UIIcon pivotToolIcon;
    private UIModelConfigEditor configView;
    private UIModelModeEditor modelView;
    private UIModelAnimationEditor animationView;

    private UIElement topBarActions;
    private UIElement topBarSeparator;
    private UIIcon configModeIcon;
    private UIIcon modelModeIcon;
    private UIIcon animationModeIcon;
    private UIIcon openModelMenu;

    private Mode mode = Mode.CONFIGURATION;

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

        this.configView = new UIModelConfigEditor(this);
        this.configView.relative(this.sidebar).w(1F).h(1F);
        this.modelView = new UIModelModeEditor(this);
        this.modelView.relative(this.sidebar).w(1F).h(1F);
        this.animationView = new UIModelAnimationEditor(this);
        this.animationView.relative(this.sidebar).w(1F).h(1F);
        this.sidebar.add(this.configView, this.modelView, this.animationView);

        this.renderer = new UIModelEditorRenderer();
        this.renderer.relative(this.sidebar).x(1F).wTo(this.editor.area, 1F).h(1F);
        this.renderer.setPosePreparer(this::prepareModelPose);
        this.renderer.setupGizmo(
            /* Picking (bone hover highlight + name) runs in every mode; the gizmo itself
             * stays gated on there being a target group, so it only shows once a bone or
             * element is selected — model, animation, or the sneaking pose config tab */
            () -> this.data != null,
            this::getGizmoGroup,
            this::getGizmoTransform,
            this::pickBone,
            /* Model mode edits the rest transform (moveToGroupPivot, no sign flip);
             * animation and the sneaking pose both edit an offset applied onto current
             * via translateGroup, which negates X — so both run in channel space. */
            () -> this.mode != Mode.MODEL
        );
        this.renderer.setGizmoElement(() -> this.mode == Mode.MODEL && this.modelView.isPivotedElementSelected());
        /* Configuration mode's armor / held-items tabs drive the gizmo onto the selected
         * slot's transform (positioned where the sample gear renders); the second flag
         * marks a held-item slot so the gizmo picks up the item-specific placement frame */
        this.renderer.setupArmorSlotGizmo(
            () -> this.mode == Mode.CONFIGURATION && this.configView.isSlotGizmoActive(),
            () -> this.mode == Mode.CONFIGURATION && this.configView.isItemsSelected()
        );
        this.renderer.setupElementPicking(() -> this.mode == Mode.MODEL, this::pickElement);

        /* Preview sample armor / held items on the model while their config tabs are open */
        this.renderer.setupEquipmentPreview(
            () -> this.mode == Mode.CONFIGURATION && this.configView.isArmorSelected(),
            () -> this.mode == Mode.CONFIGURATION && this.configView.isItemsSelected()
        );

        /* The first-person tab replaces the orbit viewport with a first-person view of
         * the configured arm for the hand currently selected in that tab */
        this.renderer.setupFirstPersonPreview(
            () -> this.mode == Mode.CONFIGURATION && this.configView.isFirstPersonSelected(),
            () -> this.configView.getFirstPersonSlot(),
            () -> this.configView.isFirstPersonMainHand()
        );

        /* The dope sheet spans the full editor width along the bottom; the
         * sidebar and viewport shrink to sit above it (see setMode) */
        this.keyframeEditor = new UIKeyframeEditor((consumer) -> new UIModelEditorKeyframes(this.animationView, consumer));
        this.keyframeEditor.relative(this.editor).x(0F).y(ANIMATION_VIEWPORT_HEIGHT).w(1F).h(1F - ANIMATION_VIEWPORT_HEIGHT);
        this.keyframeEditor.view.duration(() ->
        {
            Animation animation = this.animationView.getSelectedAnimation();

            return animation == null ? 0 : animation.getLengthInTicks();
        });
        this.keyframeEditor.setVisible(false);

        /* Playback toggle anchored to the viewport's bottom-left corner (over
         * the 3D preview, above the dope sheet), shown only in animation mode */
        this.playIcon = new UIIcon(() -> this.animationView.isPlaying() ? Icons.PAUSE : Icons.PLAY, (b) -> this.animationView.togglePlaying());
        this.playIcon.tooltip(UIKeys.CAMERA_EDITOR_KEYS_EDITOR_PLAUSE, Direction.RIGHT);
        this.playIcon.relative(this.renderer).x(6).y(1F, -6).anchor(0F, 1F);
        this.playIcon.setVisible(false);

        /* Gizmo tool switch in the viewport's top-left corner (model mode only):
         * Translate moves the whole construction, Pivot moves only the pivot point */
        this.translateToolIcon = new UIIcon(Icons.ALL_DIRECTIONS, (b) -> this.modelView.setTool(UIModelModeEditor.GizmoTool.TRANSLATE));
        this.pivotToolIcon = new UIIcon(Icons.ANCHOR, (b) -> this.modelView.setTool(UIModelModeEditor.GizmoTool.PIVOT));
        this.translateToolIcon.tooltip(UIKeys.MODEL_EDITOR_TOOL_TRANSLATE, Direction.RIGHT);
        this.pivotToolIcon.tooltip(UIKeys.MODEL_EDITOR_TOOL_PIVOT, Direction.RIGHT);
        this.translateToolIcon.wh(20, 20).relative(this.renderer).x(6).y(6);
        this.pivotToolIcon.wh(20, 20).relative(this.renderer).x(26).y(6);
        this.translateToolIcon.setVisible(false);
        this.pivotToolIcon.setVisible(false);

        /* Right UV sidebar (model mode): holds the UV editor, shown only while a cube
         * is selected. Like the texture painter's preview host, the viewport's width is
         * computed from this sidebar's left edge (see updateUVSidebar), so it must be
         * added to the editor before the renderer for its area to resolve first. */
        this.uvSidebar = new UIElement();
        this.uvSidebar.relative(this.editor).x(1F).anchor(1F, 0F).w(uvSidebarWidth).minW(180).h(1F);
        this.uvSidebar.setVisible(false);

        this.uvEditor = new UIModelUVEditor(this);

        UIScrollView uvContent = new UIScrollView();
        uvContent.relative(this.uvSidebar).w(1F).h(1F);
        uvContent.column(UIConstants.MARGIN).vertical().stretch().scroll().padding(UIConstants.SCROLL_PADDING);
        uvContent.scroll.cancelScrolling().opposite();
        uvContent.add(this.uvEditor);
        this.uvSidebar.add(uvContent);

        this.uvDraggable = new UIDraggable((context) ->
        {
            float w = MathUtils.clamp((this.editor.area.ex() - context.mouseX) / (float) this.editor.area.w, 0.15F, 0.5F);

            uvSidebarWidth = w;
            this.uvSidebar.w(w);
            this.editor.resize();
        });
        this.uvDraggable.cursors(GLFW.GLFW_HRESIZE_CURSOR, GLFW.GLFW_HRESIZE_CURSOR);
        this.uvDraggable.relative(this.uvSidebar).x(0F).y(0.5F).w(6).h(40).anchor(0.5F, 0.5F);
        this.uvDraggable.setVisible(false);

        this.draggable = new UIDraggable((context) ->
        {
            float w = MathUtils.clamp((context.mouseX - this.editor.area.x) / (float) this.editor.area.w, 0.1F, 0.5F);

            sidebarWidth = w;
            this.sidebar.w(w);
            this.editor.resize();
        });
        this.draggable.cursors(GLFW.GLFW_HRESIZE_CURSOR, GLFW.GLFW_HRESIZE_CURSOR);
        this.draggable.relative(this.sidebar).x(1F).y(0.5F).w(6).h(40).anchor(0.5F, 0.5F);

        this.editor.add(this.sidebar, this.uvSidebar, this.renderer, this.keyframeEditor, this.playIcon, new UIRenderable(this::renderViewportTools), this.translateToolIcon, this.pivotToolIcon, this.draggable, this.uvDraggable);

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

        /* Playhead keybinds, mirroring the film/audio editors: space toggles
         * playback, the arrows step the playhead (±1 tick, or ±editorJump). */
        Supplier<Boolean> animationActive = () -> this.data != null && this.mode == Mode.ANIMATION && this.animationView.getSelectedAnimation() != null;
        IKey category = UIKeys.MODEL_EDITOR_TITLE;

        this.keys().register(Keys.PLAUSE, () -> this.animationView.togglePlaying()).active(animationActive).category(category);
        this.keys().register(Keys.NEXT, () -> this.animationView.setTick(this.animationView.getTick() + 1)).active(animationActive).category(category);
        this.keys().register(Keys.PREV, () -> this.animationView.setTick(this.animationView.getTick() - 1)).active(animationActive).category(category);
        this.keys().register(Keys.JUMP_FORWARD, () -> this.animationView.setTick(this.animationView.getTick() + BBSSettings.editorJump.get())).active(animationActive).category(category);
        this.keys().register(Keys.JUMP_BACKWARD, () -> this.animationView.setTick(this.animationView.getTick() - BBSSettings.editorJump.get())).active(animationActive).category(category);

        /* Ctrl+Z / Ctrl+Y over everything, focus-independent (mirrors the film editor) */
        this.add(new UIModelEditorUndoKeys(this).full(this));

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

    /**
     * Pose the viewport's model for this frame: the sneaking pose while the
     * sneaking pose config tab is open, the playing animation in animation mode,
     * the plain bind pose otherwise.
     */
    private void prepareModelPose(ModelInstance model)
    {
        if (this.data == null)
        {
            return;
        }

        if (this.mode == Mode.CONFIGURATION && this.configView.isSneakingPoseSelected())
        {
            model.getModel().applyPose(this.data.config.sneakingPose.get());
        }
        else if (this.mode == Mode.ANIMATION)
        {
            this.animationView.applyPlayback(model);
        }
    }

    /**
     * A bone was clicked in the viewport: route the selection to whichever
     * mode is active.
     */
    private void pickBone(String bone)
    {
        if (this.mode == Mode.MODEL)
        {
            this.modelView.selectGroup(bone);
        }
        else if (this.mode == Mode.ANIMATION)
        {
            this.animationView.selectGroup(bone);
            this.selectBoneKeyframes(bone);
        }
        else if (this.mode == Mode.CONFIGURATION)
        {
            /* on the armor/held-items tabs a bone click attaches the active slot to it
             * (so the gizmo has somewhere to hang); elsewhere it picks the pose bone */
            if (this.configView.isArmorSelected() || this.configView.isItemsSelected())
            {
                this.configView.selectSlotBone(bone);
            }
            else
            {
                this.configView.selectPoseBone(bone);
            }
        }
    }

    /**
     * A cube or mesh was clicked in the model viewport: select that individual
     * element's row in the outliner (a plain click drills into elements, holding
     * shift selects the group instead — see the renderer's picking).
     */
    private void pickElement(UIModelEditorRenderer.PickedElement pick)
    {
        this.modelView.selectElement(pick.cube(), pick.mesh());
    }

    /**
     * Clicking a bone in the animation viewport selects, in the dope sheet, the
     * single keyframe nearest the playhead across all of the bone's transform
     * tracks (translate, scale or rotate — whichever has the closest one).
     */
    private void selectBoneKeyframes(String bone)
    {
        if (bone == null || bone.isEmpty())
        {
            return;
        }

        UIKeyframeDopeSheet dope = this.keyframeEditor.view.getDopeSheet();
        int tick = Math.round(this.animationView.getTick());

        UIKeyframeSheet bestSheet = null;
        Keyframe best = null;
        float bestDistance = Float.MAX_VALUE;

        for (UIKeyframeSheet sheet : dope.getSheets())
        {
            if (sheet.id == null || !this.sheetBone(sheet).equals(bone))
            {
                continue;
            }

            /* findSegment already returns a fully set-up segment */
            KeyframeSegment segment = sheet.channel.findSegment(tick);
            Keyframe closest = segment == null ? null : segment.getClosest();

            if (closest != null)
            {
                float distance = Math.abs(closest.getTick() - tick);

                if (distance < bestDistance)
                {
                    bestDistance = distance;
                    best = closest;
                    bestSheet = sheet;
                }
            }
        }

        this.selectSingleKeyframe(dope, bestSheet, best);
    }

    /**
     * Posing a bone with the gizmo selects, in the dope sheet, the keyframe it
     * just wrote on the matching channel ({@code translate}/{@code scale}/{@code
     * rotate}), so the value fields track the transform being edited.
     */
    public void selectChannelKeyframe(String bone, String channelId, int tick)
    {
        UIKeyframeDopeSheet dope = this.keyframeEditor.view.getDopeSheet();
        UIKeyframeSheet sheet = dope.getSheet(bone + "/" + channelId);
        Keyframe keyframe = null;

        if (sheet != null)
        {
            /* findSegment already returns a fully set-up segment */
            KeyframeSegment segment = sheet.channel.findSegment(tick);

            keyframe = segment == null ? null : segment.getClosest();
        }

        this.selectSingleKeyframe(dope, sheet, keyframe);
    }

    /** The bone id a dope sheet track belongs to (its id is {@code bone/channel}). */
    private String sheetBone(UIKeyframeSheet sheet)
    {
        int slash = sheet.id.lastIndexOf('/');

        return slash >= 0 ? sheet.id.substring(0, slash) : sheet.id;
    }

    /** Replace the dope sheet's selection with a single keyframe (or clear it if none). */
    private void selectSingleKeyframe(UIKeyframeDopeSheet dope, UIKeyframeSheet sheet, Keyframe keyframe)
    {
        dope.clearSelection();

        if (sheet != null && keyframe != null)
        {
            sheet.selection.add(keyframe);
            dope.reveal(sheet);
        }

        dope.pickSelected();
    }

    /**
     * The gizmo's target group: model mode's outliner selection, or the bone
     * picked for posing in animation mode.
     */
    private ModelGroup getGizmoGroup()
    {
        if (this.mode == Mode.MODEL)
        {
            /* the owning group of a selected cube (so the cube gizmo can walk to
             * its frame), or the selected group itself */
            return this.modelView.getGizmoOwnerGroup();
        }
        else if (this.mode == Mode.ANIMATION)
        {
            return this.animationView.getSelectedGroup();
        }
        else if (this.mode == Mode.CONFIGURATION)
        {
            /* the armor/held-items slot's bone (its gizmo edits the slot transform),
             * else the sneaking pose bone — whichever config tab is open */
            ModelGroup slotGroup = this.configView.getSlotGizmoGroup();

            return slotGroup != null ? slotGroup : this.configView.getPoseGizmoGroup();
        }

        return null;
    }

    /**
     * The transform editor the viewport gizmo drives, by mode: the posed bone in
     * animation mode, the sneaking pose bone on the configuration tab, or the
     * selected group/cube/mesh in model mode.
     */
    private UIGizmoTransformEditor getGizmoTransform()
    {
        return switch (this.mode)
        {
            case ANIMATION -> this.animationView.getPoseTransform();
            case CONFIGURATION -> this.configView.isSlotGizmoActive() ? this.configView.getSlotGizmo() : this.configView.getPoseGizmo();
            default -> this.modelView.getActiveTransform();
        };
    }

    /**
     * The keyframe currently selected in the dope sheet, or null. The animation
     * sidebar's value fields mirror it.
     */
    public Keyframe getSelectedKeyframe()
    {
        return this.keyframeEditor.view.getGraph().getSelected();
    }

    /**
     * The selected animation changed (or its parts did) — rebuild the dope
     * sheet: one collapsible group per animated bone with its three transform
     * channels (translate, scale, rotate).
     */
    public void animationPicked(Animation animation)
    {
        UIKeyframes view = this.keyframeEditor.view;

        view.removeAllSheets();

        this.playIcon.setEnabled(animation != null);

        if (animation != null && this.data != null && this.data.getModelInstance().getModel() instanceof Model model)
        {
            for (String key : model.getGroupKeysInHierarchyOrder())
            {
                AnimationPart part = animation.parts.get(key);

                /* every bone gets a track by default, so the whole rig shows in
                 * the dope sheet; empty parts are skipped on save */
                if (part == null)
                {
                    part = new AnimationPart(animation.parser);
                    animation.parts.put(key, part);
                }

                UIKeyframeGroup group = new UIKeyframeGroup(IKey.raw(key), Colors.WHITE);

                group.rememberAs("model_editor_animation_" + key);

                for (int i = 0; i < part.channels.size(); i++)
                {
                    KeyframeChannel<MolangVector> channel = part.channels.get(i);

                    group.add(new UIKeyframeSheet(key + "/" + channel.getId(), this.channelLabel(channel.getId()), CHANNEL_COLORS[i % CHANNEL_COLORS.length], false, channel, null));
                }

                view.addElement(group);
            }
        }

        view.resetView();
    }

    /**
     * A friendly label for a transform channel's dope sheet track.
     */
    private IKey channelLabel(String id)
    {
        return switch (id)
        {
            case "translate" -> UIKeys.TRANSFORMS_TRANSLATE;
            case "scale" -> UIKeys.TRANSFORMS_SCALE;
            case "rotate" -> UIKeys.TRANSFORMS_ROTATE;
            default -> IKey.raw(id);
        };
    }

    @Override
    public void update()
    {
        super.update();

        if (this.mode == Mode.ANIMATION)
        {
            this.animationView.updatePlayback();
        }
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

        /* in animation mode the dope sheet takes the full-width bottom, so the
         * sidebar (and the viewport that follows its height) shrink to sit above it */
        this.sidebar.h(mode == Mode.ANIMATION ? ANIMATION_VIEWPORT_HEIGHT : 1F);
        this.keyframeEditor.setVisible(mode == Mode.ANIMATION);
        this.playIcon.setVisible(mode == Mode.ANIMATION);
        this.translateToolIcon.setVisible(mode == Mode.MODEL);
        this.pivotToolIcon.setVisible(mode == Mode.MODEL);
        this.editor.resize();

        if (mode == Mode.ANIMATION)
        {
            /* rebuild the dope sheet so it matches the current bone hierarchy
             * and names — the model may have changed in model mode meanwhile */
            this.animationPicked(this.animationView.getSelectedAnimation());
        }
        else
        {
            this.animationView.stop();
        }

        /* the right UV sidebar only belongs to model mode */
        this.updateUVSidebar();
    }

    /** Re-read the UV editor's fields — used after model-mode box UV relayouts. */
    public void refreshUVEditor()
    {
        if (this.uvEditor != null)
        {
            this.uvEditor.refreshFaces();
        }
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
        boolean show = this.mode == Mode.MODEL;

        this.uvEditor.setCube(show ? this.modelView.getSelectedCube() : null);

        if (show == this.uvSidebarShown)
        {
            return;
        }

        this.uvSidebarShown = show;
        this.uvSidebar.setVisible(show);
        this.uvDraggable.setVisible(show);

        if (show)
        {
            this.uvSidebar.w(uvSidebarWidth);
            this.renderer.wTo(this.uvSidebar.area, 0F, -UIConstants.MARGIN);
        }
        else
        {
            this.uvSidebar.w(0F);
            this.renderer.wTo(this.editor.area, 1F);
        }

        this.editor.resize();

        /* the map can only fit itself once its area is laid out (i.e. after this resize) */
        if (show)
        {
            this.uvEditor.fitCanvas();
        }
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
        this.renderTopBarButton(context, this.openModelMenu, false);
    }

    /**
     * Paint the two viewport tool icons' backdrops (so they read over the 3D
     * preview) and mark the active one — the accent bar mirrors the mode icons.
     */
    private void renderViewportTools(UIContext context)
    {
        if (this.data == null || this.mode != Mode.MODEL)
        {
            return;
        }

        UIModelModeEditor.GizmoTool tool = this.modelView.getTool();

        this.renderToolButton(context, this.translateToolIcon, tool == UIModelModeEditor.GizmoTool.TRANSLATE);
        this.renderToolButton(context, this.pivotToolIcon, tool == UIModelModeEditor.GizmoTool.PIVOT);
    }

    private void renderToolButton(UIContext context, UIIcon icon, boolean active)
    {
        icon.area.render(context.batcher, active ? BBSColors.a75() : Colors.A50);

        if (active)
        {
            UIDashboardPanels.renderHighlight(context.batcher, icon.area, Direction.BOTTOM);
        }

        icon.active(active);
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
             * the a25 inputs inside them) read as raised rather than blending in */
            this.sidebar.area.render(context.batcher, BBSColors.a25());

            /* the right UV sidebar shares the same deeper surface when shown */
            if (this.uvSidebarShown)
            {
                this.uvSidebar.area.render(context.batcher, BBSColors.a25());
            }
        }

        super.render(context);
    }

    @Override
    public void resize()
    {
        int top = this.getContentTopOffsetPx();

        this.splash.y(top).h(1F, -top);

        super.resize();
    }
}