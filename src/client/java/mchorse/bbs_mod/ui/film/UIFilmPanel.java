package mchorse.bbs_mod.ui.film;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.actions.ActionState;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.clips.overwrite.MovementClip;
import mchorse.bbs_mod.camera.controller.CameraController;
import mchorse.bbs_mod.camera.controller.RunnerCameraController;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.renderer.MorphRenderer;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.Recorder;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayLayer;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.network.ClientNetwork;
import mchorse.bbs_mod.settings.values.IValueListener;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.ui.EditorLayoutNode;
import mchorse.bbs_mod.settings.values.ui.ValueEditorLayout;
import mchorse.bbs_mod.ui.ContentType;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.dashboard.panels.IFlightSupported;
import mchorse.bbs_mod.ui.dashboard.panels.UIDataDashboardPanel;
import mchorse.bbs_mod.ui.dashboard.panels.UISplashScreen;
import mchorse.bbs_mod.ui.dashboard.panels.overlay.UICRUDOverlayPanel;
import mchorse.bbs_mod.ui.dashboard.panels.tabs.DataTab;
import mchorse.bbs_mod.ui.dashboard.panels.tabs.UIDataTabs;
import mchorse.bbs_mod.ui.dashboard.utils.IUIOrbitKeysHandler;
import mchorse.bbs_mod.ui.film.audio.UIAudioRecorder;
import mchorse.bbs_mod.ui.film.controller.UIFilmController;
import mchorse.bbs_mod.ui.film.replays.UIFilmFormEditor;
import mchorse.bbs_mod.ui.film.replays.UIReplaysEditor;
import mchorse.bbs_mod.ui.film.utils.UIFilmUndoHandler;
import mchorse.bbs_mod.ui.film.utils.undo.UIUndoHistoryOverlay;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.layout.ILayoutSource;
import mchorse.bbs_mod.ui.framework.elements.layout.UIDockLayout;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIMessageOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIPromptOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.presets.UICopyPasteController;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.PlayerUtils;
import mchorse.bbs_mod.utils.Timer;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.joml.Vectors;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;
import mchorse.bbs_mod.utils.presets.PresetManager;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector2i;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

public class UIFilmPanel extends UIDataDashboardPanel<Film> implements IFlightSupported, IUIOrbitKeysHandler, ICursor
{
    private static final int PREVIEW_MODE_EXPORT = 0;
    private static final int PREVIEW_MODE_CUSTOM = 1;

    private RunnerCameraController runner;
    private boolean lastRunning;
    private final Position position = new Position(0, 0, 0, 0, 0);
    private final Position lastPosition = new Position(0, 0, 0, 0, 0);

    public UISplashScreen splash;

    public UIFilmRecorder recorder;
    public UIFilmPreview preview;
    public UIFilmPropertiesPanel filmProperties;
    public UIFilmParametersPanel parameters;

    public UIIcon duplicateFilm;

    /* Main editors */
    public UIClipsPanel cameraEditor;
    public UIReplaysEditor replayEditor;
    public UIClipsPanel actionEditor;

    /* Icon bar buttons */
    public UIIcon openFilmMenu;
    public UIIcon openHistory;
    public UIIcon openCameraEditor;
    public UIIcon openReplayEditor;
    public UIIcon loopToggle;

    /* Layout control: click toggles the lock, right-click opens presets/bind/reset */
    public UIIcon layoutLock;

    private UICopyPasteController layoutPresetsController;

    private Camera camera = new Camera();
    private boolean entered;
    public boolean playerToCamera;

    /* Entity control */
    private UIFilmController controller = new UIFilmController(this);
    private UIFilmUndoHandler undoHandler;

    public final Matrix4f lastView = new Matrix4f();
    public final Matrix4f lastProjection = new Matrix4f();

    private Timer flightEditTime = new Timer(100);
    private long lastTime;
    private double timeSpentActiveAccumulator;
    private final FilmEditorUserActivity filmUserActivity = new FilmEditorUserActivity();

    private List<UIElement> panels = new ArrayList<>();
    private UIElement secretPlay;

    private boolean newFilm;
    private double timelineXMin = Double.NaN;
    private double timelineXMax = Double.NaN;
    /** Vertical timeline scroll per film, so switching film tabs restores where each one was left. */
    private final Map<String, FilmTimelineScroll> timelineScrollByFilm = new HashMap<>();

    private FilmQueueExporter queueExporter;

    /* Dockable layout, shared with the particle editor (see UIDockLayout). It owns the panels,
     * splitters, drag-to-dock and tab stacks; this panel only wires in the film-specific bits
     * (two-layout binding, the swappable main editor, the preview and preview sizing). */
    private UIDockLayout dock;
    private static final String PANEL_PREVIEW_ID = "preview";
    private static final String PANEL_CLIP_EDITOR_ID = "clipEditor";
    private static final String PANEL_DOPESHEET_ID = "dopesheet";
    private static final String PANEL_REPLAYS_LIST_ID = "replaysList";
    private static final String PANEL_PROPERTIES_ID = "properties";
    /* Legacy panel ids (pre unified properties panel and the dedicated clip
     * editor/dopesheet cells), migrated in ensureFilmLayoutPanels() */
    private static final String LEGACY_PANEL_MAIN_ID = "main";
    private static final String LEGACY_PANEL_EDIT_AREA_ID = "editArea";
    private static final String LEGACY_PANEL_REPLAY_PROPS_ID = "replayProps";
    private static final String LEGACY_PANEL_FILM_PROPS_ID = "filmProps";
    /** Top offset (px) for parameters panels when layout is unlocked (space for drag icon). Used for lock button size too. */
    public static final int EDIT_PANEL_TOP_OFFSET_PX = 20;
    /** Plain container cell hosting the mode-appropriate clip timeline (camera/action). */
    private UIElement clipEditorCell;
    /** Single source of truth for the editing state; panels reconcile against it per frame. */
    private final FilmEditorContext state = new FilmEditorContext();
    /** Auto-key mode (runtime, session-only, off by default): when on, editing any bound field keyframes it at the playhead. */
    private boolean autoKey;
    private UIElement topBarActions;
    private UIElement topBarSeparator;
    /** Every icon shown in the top bar; the bar's width is derived from this rather than a fixed count. */
    private final List<UIIcon> topBarIcons = new ArrayList<>();

    /**
     * Initialize the camera editor with a camera profile.
     */
    public UIFilmPanel(UIDashboard dashboard)
    {
        super(dashboard);
        this.enableTabs();
        this.playerToCamera = BBSSettings.editorPlayerFollowsCamera.get();

        this.runner = new RunnerCameraController(this, (playing) ->
        {
            this.notifyServer(playing ? ActionState.PLAY : ActionState.PAUSE);
        });
        this.runner.getContext().captureSnapshots();

        this.recorder = new UIFilmRecorder(this);

        this.preview = new UIFilmPreview(this);

        /* Editors. The clip editor cell hosts the mode-appropriate clip timeline:
         * camera clips in camera mode, the replay's action clips in replay mode. */
        this.clipEditorCell = new UIElement();
        this.cameraEditor = new UIClipsPanel(this, BBSMod.getFactoryCameraClips());
        this.cameraEditor.full(this.clipEditorCell);

        this.cameraEditor.clips.context((menu) ->
        {
            UIAudioRecorder.addOption(this, menu);
        });

        this.replayEditor = new UIReplaysEditor(this);
        this.actionEditor = new UIClipsPanel(this, BBSMod.getFactoryActionClips());
        this.actionEditor.full(this.clipEditorCell).setVisible(false);
        this.clipEditorCell.add(this.cameraEditor, this.actionEditor);

        this.filmProperties = new UIFilmPropertiesPanel();
        this.parameters = new UIFilmParametersPanel(this, this.filmProperties, this.replayEditor.replayProperties);

        /* Each timeline derives its clips source from the state and owns one pick slot */
        this.cameraEditor.wire(() -> this.state.getFilm() == null ? null : this.state.getFilm().camera, this.state::getCameraClip, this.state::setCameraClip);
        this.actionEditor.wire(() -> this.state.getReplay() == null ? null : this.state.getReplay().actions, this.state::getActionClip, this.state::setActionClip);

        /* Action clips play within the film's span, so their timeline's ruler and out-of-range
         * shading follow the camera-profile length rather than the actions' own duration. */
        this.actionEditor.clips.duration(() -> this.state.getFilm() == null ? 0 : this.state.getFilm().camera.calculateDuration());

        /* Help entries (see UIHelp) */
        this.cameraEditor.clips.helpKey("film.timeline.camera");
        this.actionEditor.clips.helpKey("film.timeline.actions");
        this.replayEditor.replaysList.helpKey("film.replays_list");
        this.replayEditor.replayProperties.helpKey("film.replay_properties");
        this.preview.helpKey("film.preview");
        this.filmProperties.helpKey("film.properties");

        /* Film panel keeps common CRUD actions inside film settings menu instead of the sidebar. */
        this.iconBar.remove(this.openOverlay);
        this.iconBar.remove(this.saveIcon);

        /* Icon bar buttons */
        this.openFilmMenu = new UIIcon(Icons.MORE, (b) -> this.openListOverlay());
        this.openHistory = new UIIcon(Icons.LIST, (b) ->
        {
            if (this.data != null)
            {
                UIOverlay.addOverlay(this.getContext(), new UIUndoHistoryOverlay(this));
            }
        });
        this.openCameraEditor = new UIIcon(Icons.FRUSTUM, (b) -> this.showPanel(this.cameraEditor));
        this.openReplayEditor = new UIIcon(Icons.SCENE, (b) -> this.showPanel(this.replayEditor));
        this.loopToggle = new UIIcon(Icons.REFRESH, (b) -> BBSSettings.editorLoop.set(!BBSSettings.editorLoop.get()));

        this.layoutPresetsController = new UICopyPasteController(PresetManager.LAYOUTS, "_CopyFilmLayout")
            .supplier(this::getFilmLayoutPresetData)
            .consumer(this::applyFilmLayoutFromPreset);

        this.layoutLock = new UIIcon(() -> this.dock.isLocked() ? Icons.LOCKED : Icons.UNLOCKED, (b) -> this.toggleLayoutLock());
        this.layoutLock.context(this::fillLayoutContextMenu);

        this.openFilmMenu.wh(TOP_BAR_BUTTON_SIZE, TOP_BAR_BUTTON_SIZE).tooltip(UIKeys.PANELS_KEYS_OPEN_DATA_MANAGER, Direction.TOP);
        this.openHistory.wh(TOP_BAR_BUTTON_SIZE, TOP_BAR_BUTTON_SIZE).tooltip(UIKeys.FILM_OPEN_HISTORY, Direction.TOP);
        this.openCameraEditor.wh(TOP_BAR_BUTTON_SIZE, TOP_BAR_BUTTON_SIZE).tooltip(UIKeys.FILM_OPEN_CAMERA_EDITOR, Direction.TOP);
        this.openReplayEditor.wh(TOP_BAR_BUTTON_SIZE, TOP_BAR_BUTTON_SIZE).tooltip(UIKeys.FILM_OPEN_REPLAY_EDITOR, Direction.TOP);
        this.loopToggle.wh(TOP_BAR_BUTTON_SIZE, TOP_BAR_BUTTON_SIZE).tooltip(UIKeys.CAMERA_EDITOR_KEYS_MODES_LOOPING, Direction.TOP);
        this.layoutLock.wh(TOP_BAR_BUTTON_SIZE, TOP_BAR_BUTTON_SIZE).tooltip(() -> (this.dock.isLocked() ? UIKeys.FILM_LAYOUT_UNLOCK : UIKeys.FILM_LAYOUT_LOCK).get(), Direction.TOP);
        this.saveIcon.wh(TOP_BAR_BUTTON_SIZE, TOP_BAR_BUTTON_SIZE).tooltip(UIKeys.GENERAL_SAVE, Direction.TOP);

        this.topBarSeparator = new UIElement();
        this.topBarSeparator.wh(TOP_BAR_SEPARATOR_WIDTH, UIDataTabs.TABS_HEIGHT_PX);

        this.topBarIcons.add(this.openCameraEditor);
        this.topBarIcons.add(this.openReplayEditor);
        this.topBarIcons.add(this.openHistory);
        this.topBarIcons.add(this.loopToggle);
        this.topBarIcons.add(this.layoutLock);
        this.topBarIcons.add(this.saveIcon);
        this.topBarIcons.add(this.openFilmMenu);

        int actionsWidth = this.getTopBarActionsWidth();

        /* The action strip is docked into the dashboard's bottom task bar (right end), away from
         * the window's close button. It's added to/removed from the task bar by UIDashboardPanels
         * as this panel is shown/hidden (see getTaskbarActions), so it's only visible while active. */
        this.topBarActions = new UIElement();
        this.topBarActions.relative(this.dashboard.getPanels().taskBar).x(1F).y(0.5F).anchor(1F, 0.5F).wh(actionsWidth, TOP_BAR_BUTTON_SIZE).row(0).resize();
        this.topBarActions.add(new UIRenderable(this::renderTopBarActions), this.openCameraEditor, this.openReplayEditor, this.topBarSeparator, this.openHistory, this.loopToggle, this.layoutLock, this.saveIcon, this.openFilmMenu);

        /* Setup elements */

        /* Dockable layout shared with the particle editor. The film supplies the two-layout source
         * (camera/replay with binding), the preview, the required-panel ensure for older
         * layouts, and follow-ups that re-sync sub-editor visibility and preview sizing. */
        this.dock = new UIDockLayout();
        this.dock.relative(this.editor).w(1F).h(1F);
        this.dock.source(this.createFilmLayoutSource())
            .gate(this::hasFilmInCurrentTab)
            .ensure(this::ensureFilmLayoutPanels)
            .onChanged(this::onDockLayoutChanged)
            .onSplitterDragEnd(this::applyPreviewSizeToBBS);
        this.dock.addPanel(PANEL_PREVIEW_ID, this.preview, Icons.VIDEO_CAMERA, UIKeys.FILM_PANEL_PREVIEW);
        this.dock.addPanel(PANEL_CLIP_EDITOR_ID, this.clipEditorCell, Icons.FILM, UIKeys.FILM_PANEL_CLIP_EDITOR);
        this.dock.addPanel(PANEL_DOPESHEET_ID, this.replayEditor, Icons.CURVES, UIKeys.FILM_PANEL_DOPESHEET);
        this.dock.addPanel(PANEL_REPLAYS_LIST_ID, this.replayEditor.replaysList, Icons.LIST, UIKeys.FILM_PANEL_REPLAYS);
        this.dock.addPanel(PANEL_PROPERTIES_ID, this.parameters, Icons.PROPERTIES, UIKeys.FILM_PANEL_PROPERTIES);
        this.dock.mount();
        this.editor.add(this.dock);

        this.add(this.controller);
        this.overlay.namesList.setFileIcon(Icons.FILM);

        /* Register keybinds */
        IKey modes = UIKeys.CAMERA_EDITOR_KEYS_MODES_TITLE;
        IKey editor = UIKeys.CAMERA_EDITOR_KEYS_EDITOR_TITLE;
        IKey looping = UIKeys.CAMERA_EDITOR_KEYS_LOOPING_TITLE;
        Supplier<Boolean> active = () -> !this.isFlying();

        this.keys().register(Keys.PLAUSE, () -> this.preview.plause.clickItself()).active(active).category(editor);
        this.keys().register(Keys.NEXT_CLIP, () -> this.setCursor(this.data.camera.findNextTick(this.getCursor()))).active(active).category(editor);
        this.keys().register(Keys.PREV_CLIP, () -> this.setCursor(this.data.camera.findPreviousTick(this.getCursor()))).active(active).category(editor);
        this.keys().register(Keys.NEXT, () -> this.setCursor(this.getCursor() + 1)).active(active).category(editor);
        this.keys().register(Keys.PREV, () -> this.setCursor(this.getCursor() - 1)).active(active).category(editor);
        this.keys().register(Keys.UNDO, this::undo).category(editor);
        this.keys().register(Keys.REDO, this::redo).category(editor);
        this.keys().register(Keys.FLIGHT, this::toggleFlight).active(() -> this.data != null).category(modes);
        this.keys().register(Keys.LOOPING, () -> this.loopToggle.clickItself()).active(active).category(looping);
        this.keys().register(Keys.LOOPING_SET_MIN, () -> this.cameraEditor.clips.setLoopMin()).active(active).category(looping);
        this.keys().register(Keys.LOOPING_SET_MAX, () -> this.cameraEditor.clips.setLoopMax()).active(active).category(looping);
        this.keys().register(Keys.JUMP_FORWARD, () -> this.setCursor(this.getCursor() + BBSSettings.editorJump.get())).active(active).category(editor);
        this.keys().register(Keys.JUMP_BACKWARD, () -> this.setCursor(this.getCursor() - BBSSettings.editorJump.get())).active(active).category(editor);
        this.keys().register(Keys.FILM_CONTROLLER_CYCLE_EDITORS, () ->
        {
            this.showPanel(MathUtils.cycler(this.getPanelIndex() + (Window.isShiftPressed() ? -1 : 1), this.panels));
            UIUtils.playClick();
        }).category(editor);
        this.keys().register(Keys.FILM_CONTROLLER_CYCLE_TABS, () ->
        {
            if (this.dock.cycleDockStackTab(Window.isShiftPressed() ? -1 : 1))
            {
                UIUtils.playClick();
            }
        }).active(active).category(editor);

        this.splash = new UISplashScreen(this, Icons.FILM, UIKeys.SPLASH_OPEN_FILMS, UIKeys.SPLASH_RECENT_FILMS, ContentType::getRecentFilms);

        this.fill(null);

        this.flightEditTime.mark();

        this.panels.add(this.cameraEditor);
        this.panels.add(this.replayEditor);

        this.secretPlay = new UIElement();
        this.secretPlay.keys().register(Keys.PLAUSE, () -> this.preview.plause.clickItself()).active(() -> !this.isFlying() && !this.canBeSeen() && this.data != null).category(editor);

        this.setUndoId("film_panel");
        this.cameraEditor.setUndoId("camera_editor");
        this.replayEditor.setUndoId("replay_editor");
        this.actionEditor.setUndoId("action_editor");

        UIElement element = new UIElement()
        {
            @Override
            protected boolean subMouseScrolled(UIContext context)
            {
                if (Window.isCtrlPressed() && !UIFilmPanel.this.isFlying() && UIFilmPanel.this.isCursorOverTimeline(context))
                {
                    int magnitude = Window.isShiftPressed() ? BBSSettings.editorJump.get() : 1;
                    int newCursor = UIFilmPanel.this.getCursor() + (int) Math.copySign(magnitude, context.mouseWheel);

                    UIFilmPanel.this.setCursor(newCursor);

                    return true;
                }

                return super.subMouseScrolled(context);
            }
        };

        this.add(element);
        this.add(new UIFilmPanelUndoKeys(this).full(this));

        IValueListener refreshPreviewOnVideoResolution = (v, f) ->
        {
            if (this.isVisible()) this.applyPreviewSizeToBBS();
        };
        BBSSettings.videoWidth.postCallback(refreshPreviewOnVideoResolution);
        BBSSettings.videoHeight.postCallback(refreshPreviewOnVideoResolution);
        BBSSettings.editorPreviewSizeMode.postCallback(refreshPreviewOnVideoResolution);
        BBSSettings.editorPreviewCustomWidth.postCallback(refreshPreviewOnVideoResolution);
        BBSSettings.editorPreviewCustomHeight.postCallback(refreshPreviewOnVideoResolution);
        BBSSettings.editorPreviewResolutionScale.postCallback(refreshPreviewOnVideoResolution);

        this.splash.relative(this).y(UIDataTabs.TABS_HEIGHT_PX).wTo(this.iconBar.area).h(1F, -UIDataTabs.TABS_HEIGHT_PX);
        this.add(this.splash);
    }

    private boolean isCursorOverTimeline(UIContext context)
    {
        return this.isCursorOverClipsTimeline(this.cameraEditor, context)
            || this.isCursorOverClipsTimeline(this.actionEditor, context)
            || this.isCursorOverReplayTimeline(context);
    }

    private boolean isCursorOverClipsTimeline(UIClipsPanel panel, UIContext context)
    {
        return panel != null
            && panel.isVisible()
            && panel.clips != null
            && panel.clips.isVisible()
            && panel.clips.area.isInside(context);
    }

    private boolean isCursorOverReplayTimeline(UIContext context)
    {
        return this.replayEditor != null
            && this.replayEditor.isVisible()
            && this.replayEditor.keyframeEditor != null
            && this.replayEditor.keyframeEditor.view != null
            && this.replayEditor.keyframeEditor.view.isVisible()
            && this.replayEditor.keyframeEditor.view.area.isInside(context);
    }

    /**
     * Top offset (px) for parameters panels; 0 when layout locked. Sub-panels ask
     * for this from their constructors, which run before the dock is created —
     * they get the locked default and are re-synced by {@link #onDockLayoutChanged}.
     */
    public int getEditPanelTopOffsetPx()
    {
        return this.dock == null || this.dock.isLocked() ? 0 : EDIT_PANEL_TOP_OFFSET_PX;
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

    /** Width of the task bar action strip: every icon plus the single divider, so it grows with the icons. */
    private int getTopBarActionsWidth()
    {
        return this.topBarIcons.size() * TOP_BAR_BUTTON_SIZE + TOP_BAR_SEPARATOR_WIDTH;
    }

    @Override
    public IKey getNewTabLabel()
    {
        return UIKeys.FILM_TABS_NEW_TAB;
    }

    @Override
    public Icon getTabIcon(DataTab tab)
    {
        return tab != null && tab.dataId == null ? Icons.SEARCH : Icons.FILM;
    }

    /**
     * Dock follow-up (runs after every layout rebuild): re-sync which clip timeline is
     * visible in the clip editor cell and toggle the splash screen on whether the current
     * tab holds a film. The dock has already shown/hidden the individual panels per the
     * active tab of each stack and per its data gate.
     */
    private void onDockLayoutChanged()
    {
        boolean hasFilm = this.hasFilmInCurrentTab();

        this.updateMainEditorVisibility(hasFilm);

        /* Sub-panels computed their offset in their constructors, before the dock
         * (and its loaded lock state) existed — re-sync on every rebuild. */
        this.refreshEditPanelOffsets();

        if (this.splash != null)
        {
            this.splash.setVisible(!hasFilm);
        }
    }

    private boolean hasFilmInCurrentTab()
    {
        DataTab tab = this.getCurrentDataTab();

        return tab != null && tab.dataId != null;
    }

    private void updateMainEditorVisibility(boolean hasFilm)
    {
        boolean replayMode = this.isReplayMode();
        boolean clipCellActive = this.dock.isPanelActive(PANEL_CLIP_EDITOR_ID);

        this.cameraEditor.setVisible(hasFilm && clipCellActive && !replayMode);
        this.actionEditor.setVisible(hasFilm && clipCellActive && replayMode);
    }

    /** The film editor's editing state (mode, selections); panels reconcile against it. */
    public FilmEditorContext getEditorState()
    {
        return this.state;
    }

    @Override
    public boolean isAutoKey()
    {
        return this.autoKey;
    }

    public void toggleAutoKey()
    {
        this.autoKey = !this.autoKey;
    }

    @Override
    public void markTracksChanged()
    {
        this.state.markTracksChanged();
    }

    /** Whether the film editor is in replay mode (as opposed to camera mode). */
    public boolean isReplayMode()
    {
        return this.state.isReplayMode();
    }

    /** Bring the dopesheet dock panel forward when it's tucked behind a stack tab. */
    public void activateDopesheetPanel()
    {
        this.dock.activatePanel(PANEL_DOPESHEET_ID);
    }

    /** Bring the properties dock panel forward when it's tucked behind a stack tab. */
    public void activatePropertiesPanel()
    {
        this.dock.activatePanel(PANEL_PROPERTIES_ID);
    }

    /** The clip timeline the current mode edits: camera clips or the replay's action clips. */
    public UIClipsPanel getActiveClipsPanel()
    {
        return this.isReplayMode() ? this.actionEditor : this.cameraEditor;
    }

    private void toggleLayoutLock()
    {
        this.dock.toggleLock();
        this.refreshEditPanelOffsets();
    }

    private void refreshEditPanelOffsets()
    {
        this.replayEditor.refreshEditPanelOffset();
        this.parameters.refreshEditPanelOffset();
    }

    /**
     * The film's layout source for the shared dock. Both sub-editors (camera and replay) keep their
     * own layout tree in {@link ValueEditorLayout}; which one is read/written is decided live by
     * {@link #getCurrentFilmLayoutEditor()}, so switching sub-editors swaps the layout and the
     * camera/replay binding stays transparent to the dock.
     */
    private ILayoutSource createFilmLayoutSource()
    {
        return new ILayoutSource()
        {
            @Override
            public BaseValue value()
            {
                return UIFilmPanel.this.getFilmLayoutSettings();
            }

            @Override
            public EditorLayoutNode getRoot()
            {
                return UIFilmPanel.this.getCurrentFilmLayoutRoot();
            }

            @Override
            public void setRoot(EditorLayoutNode root)
            {
                UIFilmPanel.this.setCurrentFilmLayoutRoot(root);
            }

            @Override
            public List<EditorLayoutNode.SplitterNode> getSplitters()
            {
                return UIFilmPanel.this.getCurrentFilmSplitters();
            }

            @Override
            public List<EditorLayoutNode.SplitterNode> getSplittersForWrite()
            {
                return UIFilmPanel.this.getCurrentFilmSplittersForWrite();
            }

            @Override
            public EditorLayoutNode getDefault()
            {
                return EditorLayoutNode.defaultFilmLayout();
            }
        };
    }

    private ValueEditorLayout.FilmEditor getCurrentFilmLayoutEditor()
    {
        return this.state.isReplayMode() ? ValueEditorLayout.FilmEditor.REPLAY : ValueEditorLayout.FilmEditor.CAMERA;
    }

    private ValueEditorLayout getFilmLayoutSettings()
    {
        return BBSSettings.editorLayoutSettings;
    }

    private EditorLayoutNode getCurrentFilmLayoutRoot()
    {
        return this.getFilmLayoutSettings().getFilmLayoutRoot(this.getCurrentFilmLayoutEditor());
    }

    private void setCurrentFilmLayoutRoot(EditorLayoutNode root)
    {
        this.getFilmLayoutSettings().setFilmLayoutRoot(this.getCurrentFilmLayoutEditor(), root);
    }

    private List<EditorLayoutNode.SplitterNode> getCurrentFilmSplitters()
    {
        return this.getFilmLayoutSettings().getFilmSplitters(this.getCurrentFilmLayoutEditor());
    }

    private List<EditorLayoutNode.SplitterNode> getCurrentFilmSplittersForWrite()
    {
        return this.getFilmLayoutSettings().getFilmSplittersForWrite(this.getCurrentFilmLayoutEditor());
    }

    private boolean areFilmLayoutsSeparate()
    {
        return this.getFilmLayoutSettings().isFilmLayoutsSeparate();
    }

    private void toggleFilmLayoutsSeparate()
    {
        ValueEditorLayout layout = this.getFilmLayoutSettings();

        layout.setFilmLayoutsSeparate(!layout.isFilmLayoutsSeparate(), this.getCurrentFilmLayoutEditor());
        this.dock.refresh();
    }

    private MapType getFilmLayoutPresetData()
    {
        return this.getFilmLayoutSettings().toFilmLayoutData();
    }

    private void applyFilmLayoutFromPreset(MapType data, int mouseX, int mouseY)
    {
        this.getFilmLayoutSettings().applyFilmLayoutData(data);
        this.dock.refresh();
    }

    private void resetFilmLayout()
    {
        this.getFilmLayoutSettings().resetFilmLayoutToDefault();
        this.dock.refresh();
    }

    private EditorLayoutNode ensureFilmLayoutPanels(EditorLayoutNode root)
    {
        boolean replayLayout = this.getCurrentFilmLayoutEditor() == ValueEditorLayout.FilmEditor.REPLAY;

        /* Saved layouts from before the unified properties panel and the dedicated
         * clip editor/dopesheet cells hold the legacy panel ids. Both properties
         * panels collapse into the unified cell (the second rename merges). The main
         * cell hosted the mode's timeline — camera clips in the camera layout, the
         * dope sheet in the replay layout — so each tree maps it accordingly, and
         * the editArea (parameters) cell takes the counterpart. */
        EditorLayoutNode out = EditorLayoutNode.copyWithRenamedPanel(root, LEGACY_PANEL_REPLAY_PROPS_ID, PANEL_PROPERTIES_ID);
        out = EditorLayoutNode.copyWithRenamedPanel(out, LEGACY_PANEL_FILM_PROPS_ID, PANEL_PROPERTIES_ID);
        out = EditorLayoutNode.copyWithRenamedPanel(out, LEGACY_PANEL_MAIN_ID, replayLayout ? PANEL_DOPESHEET_ID : PANEL_CLIP_EDITOR_ID);
        out = EditorLayoutNode.copyWithRenamedPanel(out, LEGACY_PANEL_EDIT_AREA_ID, replayLayout ? PANEL_CLIP_EDITOR_ID : PANEL_DOPESHEET_ID);

        HashSet<String> ids = new HashSet<>();
        this.collectPanelIds(out, ids);

        if (!ids.contains(PANEL_PROPERTIES_ID))
        {
            out = EditorLayoutNode.copyWithInsertSplitAt(out, PANEL_PREVIEW_ID, PANEL_PROPERTIES_ID, EditorLayoutNode.EDGE_LEFT);
        }

        if (!ids.contains(PANEL_REPLAYS_LIST_ID))
        {
            out = EditorLayoutNode.copyWithInsertSplitAt(out, PANEL_PROPERTIES_ID, PANEL_REPLAYS_LIST_ID, EditorLayoutNode.EDGE_BOTTOM);
        }

        if (!ids.contains(PANEL_CLIP_EDITOR_ID))
        {
            out = EditorLayoutNode.copyWithInsertSplitAt(out, PANEL_PREVIEW_ID, PANEL_CLIP_EDITOR_ID, EditorLayoutNode.EDGE_BOTTOM);
        }

        if (!ids.contains(PANEL_DOPESHEET_ID))
        {
            out = EditorLayoutNode.copyWithInsertStackAt(out, PANEL_CLIP_EDITOR_ID, PANEL_DOPESHEET_ID);
        }

        return out;
    }

    private void collectPanelIds(EditorLayoutNode node, HashSet<String> out)
    {
        if (node instanceof EditorLayoutNode.PanelNode)
        {
            out.add(((EditorLayoutNode.PanelNode) node).getPanelId());
        }
        else if (node instanceof EditorLayoutNode.StackNode)
        {
            out.addAll(((EditorLayoutNode.StackNode) node).getPanelIds());
        }
        else if (node instanceof EditorLayoutNode.SplitterNode)
        {
            EditorLayoutNode.SplitterNode s = (EditorLayoutNode.SplitterNode) node;
            this.collectPanelIds(s.getFirst(), out);
            this.collectPanelIds(s.getSecond(), out);
        }
    }

    /**
     * The lock/unlock button's context menu: the remaining layout actions
     * (presets, editor binding, reset) live here instead of as their own icons.
     */
    private void fillLayoutContextMenu(ContextMenuManager menu)
    {
        menu.action(Icons.LAYOUT, UIKeys.FILM_LAYOUT_PRESETS, this::openLayoutPresetsMenu);
        menu.action(Icons.LINK, UIKeys.FILM_LAYOUT_SEPARATE, this.areFilmLayoutsSeparate(), this::toggleFilmLayoutsSeparate);
        menu.action(Icons.REFRESH, UIKeys.FILM_LAYOUT_RESET, this::resetFilmLayout);
    }

    private void openLayoutPresetsMenu()
    {
        UIContext context = this.getContext();

        this.layoutPresetsController.openPresets(context, context.mouseX, context.mouseY);
    }

    @Override
    protected boolean shouldAutoOpenListOnFirstResize()
    {
        return false;
    }

    @Override
    public void resize()
    {
        int top = this.getContentTopOffsetPx();
        this.splash.y(top).h(1F, -top);

        super.resize();

        if (this.dock != null)
        {
            this.dock.setupFlex(true);
        }

        if (!this.recorder.isExporting() && this.preview.area.w >= 2 && this.preview.area.h >= 2)
        {
            this.applyPreviewSizeToBBS();
        }
    }

    /**
     * Builds a queue exporter from all currently-open film tabs and starts it.
     * If a single-film export is already in progress, or no tabs hold a film,
     * the call is a no-op and notifies the user.
     */
    public void startQueueExportFromOpenTabs()
    {
        UIContext context = this.getContext();

        if (this.recorder.isExporting() || this.queueExporter != null)
        {
            return;
        }

        FilmQueueExporter exporter = FilmQueueExporter.fromOpenTabs(this);

        if (exporter == null)
        {
            if (context != null)
            {
                context.notifyError(UIKeys.FILM_RENDER_QUEUE_EMPTY);
            }

            return;
        }

        this.queueExporter = exporter;

        if (context != null)
        {
            context.notifyInfo(UIKeys.FILM_RENDER_QUEUE_STARTED.format(exporter.totalCount()));
        }

        exporter.start();
    }

    /**
     * Invoked by {@link FilmQueueExporter} once it has fully shut down.
     * Guarded so a stale exporter cannot clear a newer one.
     */
    public void clearQueueExporter(FilmQueueExporter exporter)
    {
        if (this.queueExporter == exporter)
        {
            this.queueExporter = null;
        }
    }

    /**
     * Sets BBS fake window size to export resolution (from video settings).
     * Use when starting record, or when entering F1 fullscreen in film panel.
     */
    public static void applyExportSizeToBBS()
    {
        int w = Math.max(2, BBSSettings.videoWidth.get());
        int h = Math.max(2, BBSSettings.videoHeight.get());
        if (w % 2 != 0) w++;
        if (h % 2 != 0) h++;
        BBSRendering.setCustomSize(true, w, h);
    }

    /**
     * Restores BBS fake window size to the preview block size. Call after recording
     * ends so the preview is no longer at export resolution.
     */
    public void restorePreviewSize()
    {
        this.applyPreviewSizeToBBS();
    }

    /**
     * Applies the preview or export size to BBSRendering. When the camera editor is
     * visible, uses export resolution so the preview matches export proportions.
     * Otherwise uses the UI preview area size. Called when the user finishes resizing
     * the preview, when the panel is laid out, and when switching to/from camera editor.
     */
    private void applyPreviewSizeToBBS()
    {
        if (this.recorder.isExporting())
        {
            return;
        }

        int w;
        int h;

        int previewMode = BBSSettings.editorPreviewSizeMode.get();

        if (previewMode == PREVIEW_MODE_EXPORT)
        {
            w = Math.max(2, BBSSettings.videoWidth.get());
            h = Math.max(2, BBSSettings.videoHeight.get());
        }
        else if (previewMode == PREVIEW_MODE_CUSTOM)
        {
            w = Math.max(2, BBSSettings.editorPreviewCustomWidth.get());
            h = Math.max(2, BBSSettings.editorPreviewCustomHeight.get());
        }
        else
        {
            float scale = BBSSettings.editorPreviewResolutionScale.get();

            if (this.cameraEditor.isVisible())
            {
                int previewW = Math.max(2, this.preview.area.w);
                int previewH = Math.max(2, this.preview.area.h);
                int exportW = Math.max(2, BBSSettings.videoWidth.get());
                int exportH = Math.max(2, BBSSettings.videoHeight.get());
                Vector2i resized = Vectors.resize(exportW / (float) exportH, previewW, previewH);

                w = Math.max(2, (int) (resized.x * scale));
                h = Math.max(2, (int) (resized.y * scale));
            }
            else
            {
                int previewW = this.preview.area.w;
                int previewH = this.preview.area.h;
                w = Math.max(2, (int) (previewW * scale));
                h = Math.max(2, (int) (previewH * scale));
            }
        }

        if (w % 2 != 0) w++;
        if (h % 2 != 0) h++;

        boolean applied = w != BBSRendering.getVideoWidth() || h != BBSRendering.getVideoHeight();

        if (applied)
        {
            BBSRendering.setCustomSize(true, w, h);
        }
    }

    public int getPanelIndex()
    {
        return this.state.isReplayMode() ? 1 : 0;
    }

    public void showPanel(int index)
    {
        if (index >= 0 && index < this.panels.size())
        {
            this.showPanel(this.panels.get(index));
        }
    }

    public void showPanel(UIElement element)
    {
        EditorLayoutNode previousRoot = this.getCurrentFilmLayoutRoot();
        int index = this.getPanelIndex();

        if (index >= 0)
        {
            this.captureTimelineViewport(this.panels.get(index));
        }

        /* Everything downstream (parameters tabs, Clip tab, dopesheet, timeline
         * visibility) reconciles against the state on its own. The dopesheet gets an
         * eager reconcile because the viewport hand-off below must land on the NEW
         * mode's freshly built editor, not on the outgoing one. */
        this.state.setMode(element == this.replayEditor ? FilmEditorContext.Mode.REPLAY : FilmEditorContext.Mode.CAMERA);
        this.replayEditor.reconcile();

        if (previousRoot != this.getCurrentFilmLayoutRoot())
        {
            this.dock.setupFlex(true);
        }
        else
        {
            this.updateMainEditorVisibility(this.hasFilmInCurrentTab());
        }

        this.applyTimelineViewport(element);
        this.applyPreviewSizeToBBS();

        if (this.isFlying())
        {
            this.toggleFlight();
        }
    }

    private void captureTimelineViewport(UIElement panel)
    {
        if (panel == this.cameraEditor)
        {
            this.timelineXMin = this.cameraEditor.clips.scale.getMinValue();
            this.timelineXMax = this.cameraEditor.clips.scale.getMaxValue();
        }
        else if (panel == this.replayEditor && this.replayEditor.keyframeEditor != null)
        {
            this.timelineXMin = this.replayEditor.keyframeEditor.view.getXAxis().getMinValue();
            this.timelineXMax = this.replayEditor.keyframeEditor.view.getXAxis().getMaxValue();
        }
    }

    private void applyTimelineViewport(UIElement panel)
    {
        if (Double.isNaN(this.timelineXMin) || Double.isNaN(this.timelineXMax) || this.timelineXMin >= this.timelineXMax)
        {
            return;
        }

        if (panel == this.cameraEditor)
        {
            this.cameraEditor.clips.scale.view(this.timelineXMin, this.timelineXMax);
        }
        else if (panel == this.replayEditor && this.replayEditor.keyframeEditor != null)
        {
            this.replayEditor.keyframeEditor.view.getXAxis().view(this.timelineXMin, this.timelineXMax);
        }
    }

    private void captureTimelineScroll()
    {
        if (this.data == null || this.data.getId() == null)
        {
            return;
        }

        FilmTimelineScroll scroll = this.timelineScrollByFilm.computeIfAbsent(this.data.getId(), (id) -> new FilmTimelineScroll());

        scroll.camera = this.cameraEditor.clips.vertical.getScroll();
        scroll.action = this.actionEditor.clips.vertical.getScroll();

        if (this.replayEditor.keyframeEditor != null)
        {
            scroll.replay = this.replayEditor.keyframeEditor.view.getDopeSheet().getYAxis().getScroll();
        }
    }

    private void restoreTimelineScroll()
    {
        if (this.data == null || this.data.getId() == null)
        {
            return;
        }

        FilmTimelineScroll scroll = this.timelineScrollByFilm.get(this.data.getId());

        if (scroll == null)
        {
            return;
        }

        this.restoreClipsScroll(this.cameraEditor.clips, scroll.camera);
        this.restoreClipsScroll(this.actionEditor.clips, scroll.action);

        if (this.replayEditor.keyframeEditor != null)
        {
            this.replayEditor.keyframeEditor.view.getDopeSheet().getYAxis().setScroll(scroll.replay);
        }
    }

    private void restoreClipsScroll(UIClips clips, double scroll)
    {
        if (clips.getClips() == null)
        {
            return;
        }

        /* Scroll size depends on the freshly loaded clips, so recompute it before clamping the restored scroll. */
        clips.updateScrollSize();
        clips.vertical.setScroll(scroll);
    }

    private static class FilmTimelineScroll
    {
        public double camera;
        public double action;
        public double replay;
    }

    /**
     * The inline form editor (the sections below the replay properties) while replay
     * mode is active — the film viewport's gizmo and picking route to it.
     */
    public UIFilmFormEditor getActiveFormEditor()
    {
        return this.parameters.getActiveFormEditor();
    }

    public UIFilmController getController()
    {
        return this.controller;
    }

    public UIFilmUndoHandler getUndoHandler()
    {
        return this.undoHandler;
    }

    public RunnerCameraController getRunner()
    {
        return this.runner;
    }

    @Override
    protected UICRUDOverlayPanel createOverlayPanel()
    {
        UIFilmOverlayPanel crudPanel = new UIFilmOverlayPanel(this.getTitle(), this, this::pickData);

        this.duplicateFilm = new UIIcon(Icons.SCENE, (b) ->
        {
            UIPromptOverlayPanel panel = new UIPromptOverlayPanel(
                UIKeys.GENERAL_DUPE,
                UIKeys.PANELS_MODALS_DUPE,
                (str) -> this.dupeData(crudPanel.namesList.getPath(str).toString())
            );

            panel.text.setText(crudPanel.namesList.getCurrentFirst().getLast());
            panel.text.filename();

            UIOverlay.addOverlay(this.getContext(), panel);
        });

        crudPanel.icons.add(this.duplicateFilm);

        return crudPanel;
    }

    private void dupeData(String name)
    {
        if (this.getData() != null && !this.overlay.namesList.hasInHierarchy(name))
        {
            this.save();
            this.overlay.namesList.addFile(name);

            Film data = this.createDuplicateFilm(name, this.data);

            this.fill(data);
            this.save();
        }
    }

    private Film createDuplicateFilm(String name, Film source)
    {
        Film data = new Film();
        Position position = new Position();
        MovementClip idle = new MovementClip();
        int tick = this.getCursor();

        /* Keep the source film's relative coordinates so the copied replay
         * keyframes (stored relative to them) stay at the same world position */
        data.relativeCoordinates.get().set(source.relativeCoordinates.get());

        position.set(this.getCamera());
        position.point.subtract(data.relativeCoordinates.get());
        idle.duration.set(BBSSettings.getDefaultDuration());
        idle.set(position);
        data.camera.addClip(idle);
        data.setId(name);
        data.stampCreationTimeNow();

        for (Replay replay : source.replays.getList())
        {
            Replay copy = new Replay(replay.getId());

            copy.form.set(FormUtils.copy(replay.form.get()));

            for (BaseKeyframeFactoryValue<?> property : replay.props.getProperties())
            {
                this.freezeProperty((BaseKeyframeFactoryValue) copy.props.get(property.getId()), property, tick);
            }

            /* Freeze the source replay's form animation into the copy's static
             * form (a still snapshot at the tick); the copy keeps no animation */
            if (copy.form.get() != null)
            {
                for (Map.Entry<String, KeyframeChannel> entry : replay.animation.channels.entrySet())
                {
                    if (FormUtils.getValue(copy.form.get(), entry.getKey()) instanceof BaseKeyframeFactoryValue<?> leaf)
                    {
                        this.freezeChannel((BaseKeyframeFactoryValue) leaf, (KeyframeChannel) entry.getValue(), tick);
                    }
                }

                /* Fold each unmuted additive layer's offset on top of the frozen base pose */
                for (ReplayLayer layer : replay.layers.getList())
                {
                    if (layer.isMuted())
                    {
                        continue;
                    }

                    for (Map.Entry<String, KeyframeChannel> entry : layer.keyframes.channels.entrySet())
                    {
                        if (FormUtils.getValue(copy.form.get(), entry.getKey()) instanceof BaseKeyframeFactoryValue<?> leaf)
                        {
                            this.freezeLayer((BaseKeyframeFactoryValue) leaf, (KeyframeChannel) entry.getValue(), tick, layer.getWeight());
                        }
                    }
                }
            }

            data.replays.add(copy);
        }

        return data;
    }

    /**
     * Freeze a source replay property at given tick into the target property's
     * static value (animated properties get sampled, static ones just copied).
     */
    private <T> void freezeChannel(BaseKeyframeFactoryValue<T> target, KeyframeChannel<T> channel, float tick)
    {
        if (!channel.isEmpty())
        {
            target.set(channel.getFactory().copy(channel.interpolate(tick, target.getOriginalValue())));
        }
    }

    /** Fold an additive layer channel's offset at {@code tick} onto the already-frozen static value. */
    private <T> void freezeLayer(BaseKeyframeFactoryValue<T> target, KeyframeChannel<T> channel, float tick, float weight)
    {
        IKeyframeFactory<T> factory = target.getFactory();

        if (channel.isEmpty() || !factory.additive())
        {
            return;
        }

        T delta = channel.interpolate(tick, factory.createEmpty());

        target.set(factory.add(factory.copy(target.getOriginalValue()), delta, weight));
    }

    private <T> void freezeProperty(BaseKeyframeFactoryValue<T> target, BaseKeyframeFactoryValue<T> source, float tick)
    {
        target.set(source.getFactory().copy(source.evaluateAt(tick)));
    }

    @Override
    public void open()
    {
        super.open();

        Recorder recorder = BBSModClient.getFilms().stopRecording();

        if (recorder == null || recorder.hasNotStarted())
        {
            this.notifyServer(ActionState.RESTART);

            return;
        }

        this.applyRecordedKeyframes(recorder, this.data);
    }

    public void receiveActions(String filmId, int replayId, int tick, BaseType clips)
    {
        Film film = this.data;

        if (film != null && film.getId().equals(filmId) && CollectionUtils.inRange(film.replays.getList(), replayId))
        {
            BaseValue.edit(film.replays.getList().get(replayId), IValueListener.FLAG_UNMERGEABLE, (replay) ->
            {
                Clips newClips = new Clips("", BBSMod.getFactoryActionClips());

                newClips.fromData(clips);
                replay.actions.copyOver(newClips, tick);
            });
        }

        this.save();
    }

    public void applyRecordedKeyframes(Recorder recorder, Film film)
    {
        int replayId = recorder.exception;
        Replay rp = CollectionUtils.getSafe(film.replays.getList(), replayId);

        if (rp != null)
        {
            BaseValue.edit(film, (f) ->
            {
                rp.props.copyOver(recorder.props, 0);

                f.inventory.fromData(recorder.inventory.toData());
                f.hp.set(recorder.hp);
                f.hunger.set(recorder.hunger);
                f.xpLevel.set(recorder.xpLevel);
                f.xpProgress.set(recorder.xpProgress);
            });
        }

        this.applyRecordedMobs(recorder, film);

        /* Recording creates tracks, so their rows must (re)appear */
        this.state.markTracksChanged();
    }

    /**
     * Turn every mob captured during recording into its own replay (with a mob form
     * and the recorded position/rotation keyframes), then refresh the replay list.
     */
    private void applyRecordedMobs(Recorder recorder, Film film)
    {
        if (recorder.mobs.isEmpty())
        {
            return;
        }

        BaseValue.edit(film, (f) ->
        {
            for (Recorder.RecordedMob mob : recorder.mobs)
            {
                Replay replay = f.replays.addReplay();

                replay.category.set("");
                replay.form.set(mob.form);
                replay.props.copyOver(mob.props, 0);
            }
        });

        this.replayEditor.replaysList.replays.refreshReplayList();
        this.controller.createEntities();
    }

    @Override
    public void appear()
    {
        super.appear();

        /* appear() also fires while the dashboard is being lazily constructed (the
         * teleport/record keybinds create it on first use), at which point there's no
         * context and the editor isn't actually shown. Running the side effects below
         * there leaks editor state into the plain world — most importantly it adds the
         * film camera controller (runner) to the GLOBAL camera controller, which then
         * hijacks the world view and is never removed (the screen is never closed),
         * freezing the screen until another BBS screen resets the camera controller.
         * So only do this once the panel is genuinely on screen. */
        if (this.getContext() == null)
        {
            return;
        }

        BBSRendering.setCustomSize(true);
        MorphRenderer.hidePlayer = true;

        CameraController cameraController = this.getCameraController();

        this.fillData();
        this.setFlight(false);
        cameraController.add(this.runner);

        this.getContext().menu.getRoot().add(this.secretPlay);
    }

    @Override
    public void close()
    {
        if (this.queueExporter != null)
        {
            this.queueExporter.cancel();
        }

        super.close();

        BBSRendering.setCustomSize(false);
        MorphRenderer.hidePlayer = false;

        CameraController cameraController = this.getCameraController();

        this.setFlight(false);
        cameraController.remove(this.runner);

        this.disableContext();
        this.replayEditor.close();

        this.notifyServer(ActionState.STOP);
    }

    @Override
    public void disappear()
    {
        super.disappear();

        BBSRendering.setCustomSize(false);
        MorphRenderer.hidePlayer = false;

        this.setFlight(false);
        this.getCameraController().remove(this.runner);

        this.disableContext();
        this.secretPlay.removeFromParent();
    }

    private void disableContext()
    {
        this.runner.getContext().shutdown();
    }

    @Override
    public boolean needsBackground()
    {
        return true;
    }

    @Override
    public boolean canPause()
    {
        return false;
    }

    @Override
    public boolean canRefresh()
    {
        return false;
    }

    @Override
    public ContentType getType()
    {
        return ContentType.FILMS;
    }

    @Override
    public IKey getTitle()
    {
        return UIKeys.FILM_TITLE;
    }

    @Override
    public void fillDefaultData(Film data)
    {
        super.fillDefaultData(data);

        MovementClip clip = new MovementClip();
        Camera camera = new Camera();
        MinecraftClient mc = MinecraftClient.getInstance();

        /* New films get their relative coordinates seeded with the player's rounded
         * position, so all of the film's data is stored relative to where it was shot */
        if (mc.player != null)
        {
            data.relativeCoordinates.get().set(
                Math.round(mc.player.getX()),
                Math.round(mc.player.getY()),
                Math.round(mc.player.getZ())
            );
        }

        camera.set(mc.player, MathUtils.toRad(mc.options.getFov().getValue()));

        clip.layer.set(8);
        clip.duration.set(BBSSettings.getDefaultDuration() * 10);
        clip.fromCamera(camera);

        Point relative = data.relativeCoordinates.get();

        clip.shift(-relative.x, -relative.y, -relative.z);
        data.camera.addClip(clip);

        data.stampCreationTimeNow();

        this.newFilm = true;
    }

    @Override
    public void fill(Film data)
    {
        this.notifyServer(ActionState.STOP);
        this.captureTimelineScroll();
        super.fill(data);
        this.restoreTimelineScroll();
        this.notifyServer(ActionState.RESTART);
    }

    @Override
    protected void fillData(Film data)
    {
        if (this.data != null)
        {
            this.disableContext();
        }

        if (data != null)
        {
            this.undoHandler = new UIFilmUndoHandler(this);

            data.preCallback(this.undoHandler::handlePreValues);
        }
        else
        {
            this.undoHandler = null;
        }

        this.openFilmMenu.setEnabled(true);
        this.openHistory.setEnabled(data != null);
        this.openCameraEditor.setEnabled(data != null);
        this.openReplayEditor.setEnabled(data != null);
        this.duplicateFilm.setEnabled(data != null);
        this.layoutLock.setEnabled(data != null);

        /* Clears the replay/clip selections too; timelines re-derive their clips
         * sources from the state (eagerly here, because the code right below operates
         * on the freshly loaded clips) */
        this.state.setFilm(data);

        this.runner.setWork(data == null ? null : data.camera);
        this.replayEditor.setFilm(data);
        this.filmProperties.setFilm(data);
        this.cameraEditor.reconcileSource();
        this.actionEditor.reconcileSource();

        this.fillData();
        this.controller.createEntities();

        if (this.newFilm)
        {
            Clip main = this.data.camera.get(0);

            this.cameraEditor.clips.setSelected(main);
            this.cameraEditor.pickClip(main);
        }

        this.entered = data != null;
        this.newFilm = false;

        if (data != null)
        {
            this.filmUserActivity.onFilmOpened();
        }
        else
        {
            this.filmUserActivity.reset();
        }

        this.dock.setupFlex(true);
    }

    public void undo()
    {
        if (this.data != null && this.undoHandler.getUndoManager().undo(this.data))
        {
            /* Undo can attach/remove tracks or swap forms — let track consumers reconcile */
            this.state.markTracksChanged();
            this.markDirty();
            UIUtils.playClick();
        }
    }

    public void redo()
    {
        if (this.data != null && this.undoHandler.getUndoManager().redo(this.data))
        {
            this.state.markTracksChanged();
            this.markDirty();
            UIUtils.playClick();
        }
    }

    public boolean isFlying()
    {
        return this.dashboard.orbitUI.canControl();
    }

    public void toggleFlight()
    {
        this.setFlight(!this.isFlying());
    }

    /**
     * Set flight mode
     */
    public void setFlight(boolean flight)
    {
        if (flight)
        {
            this.controller.stopGizmoInteraction();
        }

        if (!this.isRunning() || !flight)
        {
            if (!flight)
            {
                this.persistFlightFov();
                if (this.undoHandler != null)
                {
                    this.undoHandler.getUndoManager().markLastUndoNoMerging();
                }
                else
                {
                    this.lastPosition.set(Position.ZERO);
                }
            }
            else
            {
                this.lastPosition.set(Position.ZERO);
            }

            this.runner.setManual(flight ? this.position : null);
            this.dashboard.orbitUI.setControl(flight);
        }
    }

    private void persistFlightFov()
    {
        if (BBSSettings.fov != null)
        {
            BBSSettings.fov.set(this.position.angle.fov);
        }
    }

    public Vector2i getLoopingRange()
    {
        Clip clip = this.cameraEditor.getClip();

        int min = -1;
        int max = -1;

        if (clip != null)
        {
            min = clip.tick.get();
            max = min + clip.duration.get();
        }

        UIClips clips = this.cameraEditor.clips;

        if (clips.loopMin != clips.loopMax && clips.loopMin >= 0 && clips.loopMin < clips.loopMax)
        {
            min = clips.loopMin;
            max = clips.loopMax;
        }

        max = Math.min(max, this.data.camera.calculateDuration());

        return new Vector2i(min, max);
    }

    @Override
    public void update()
    {
        if (this.getContext() != null && this.secretPlay.getParent() == null)
        {
            this.getContext().menu.getRoot().add(this.secretPlay);
        }

        this.playerToCamera = BBSSettings.editorPlayerFollowsCamera.get();
        this.controller.update();

        if (this.playerToCamera && this.data != null && !this.controller.isControlling())
        {
            this.teleportToCamera();
        }

        super.update();
    }

    /* Rendering code */

    @Override
    public void renderPanelBackground(UIContext context)
    {
        super.renderPanelBackground(context);

        Texture texture = BBSRendering.getTexture();

        if (texture != null)
        {
            context.batcher.box(0, 0, context.menu.width, context.menu.height, Colors.A100);

            int w = context.menu.width;
            int h = context.menu.height;
            Vector2i resize = Vectors.resize(texture.width / (float) texture.height, w, h);
            Area area = new Area();

            area.setSize(resize.x, resize.y);
            area.setPos((w - area.w) / 2, (h - area.h) / 2);

            context.batcher.texturedBox(texture.id, Colors.WHITE, area.x, area.y, area.w, area.h, 0, texture.height, texture.width, 0, texture.width, texture.height);
        }

        this.updateLogic(context);
    }

    private void renderTopBarActions(UIContext context)
    {
        if (this.topBarActions == null || !this.topBarActions.isVisible())
        {
            return;
        }

        this.renderTopBarButton(context, this.openCameraEditor, !this.isReplayMode());
        this.renderTopBarButton(context, this.openReplayEditor, this.isReplayMode());
        this.renderTopBarSeparator(context, this.topBarSeparator);
        this.renderTopBarButton(context, this.openHistory, false);
        this.renderTopBarButton(context, this.loopToggle, BBSSettings.editorLoop.get());
        this.renderTopBarButton(context, this.layoutLock, false);
        this.renderSaveFlash(context);
        this.renderTopBarButton(context, this.saveIcon, false);
        this.renderTopBarButton(context, this.openFilmMenu, false);
    }

    /**
     * Draw everything on the screen
     */
    @Override
    public void render(UIContext context)
    {
        if (this.lastTime == 0)
        {
            this.lastTime = System.currentTimeMillis();
        }

        long now = System.currentTimeMillis();
        long diff = now - this.lastTime;

        this.lastTime = now;

        if (this.getData() != null)
        {
            MinecraftClient mc = MinecraftClient.getInstance();

            if (this.filmUserActivity.shouldAccumulateActiveTime(mc, context, now))
            {
                this.timeSpentActiveAccumulator += diff;
            }

            /* Batch updates to once per second to avoid undo history pollution
             * and reduce set() overhead; display already refreshes every 1s */
            if (this.timeSpentActiveAccumulator >= 1000)
            {
                long ticks = (long) (this.timeSpentActiveAccumulator / 50);

                this.getData().timeSpentActive.set(this.getData().timeSpentActive.get() + ticks);
                this.timeSpentActiveAccumulator -= ticks * 50;
            }
        }

        if (this.controller.isControlling())
        {
            context.mouseX = context.mouseY = -1;
        }

        this.controller.orbit.update(context);

        if (this.undoHandler != null)
        {
            this.undoHandler.submitUndo();
        }

        if (this.queueExporter != null)
        {
            this.queueExporter.tick(context);
        }

        this.updateLogic(context);

        this.area.render(context.batcher, BBSColors.a50());

        if (this.editor.isVisible())
        {
            this.preview.area.render(context.batcher, Colors.A75);
        }

        if (this.getData() == null)
        {
            this.openOverlay.area.copy(this.openFilmMenu.area);
        }

        BBSColors.lightInputs = true;

        try
        {
            super.render(context);
        }
        finally
        {
            BBSColors.lightInputs = false;
        }

        if (this.entered)
        {
            ClientPlayerEntity player = MinecraftClient.getInstance().player;
            Vec3d pos = player.getPos();
            Vector3d cameraPos = this.camera.position;
            double distance = cameraPos.distance(pos.x, pos.y, pos.z);
            int value = MinecraftClient.getInstance().options.getViewDistance().getValue();

            if (distance > value * 12)
            {
                this.getContext().notifyError(UIKeys.FILM_TELEPORT_DESCRIPTION);
            }

            this.entered = false;
        }
    }

    /**
     * Update logic for such components as repeat fixture, minema recording,
     * sync mode, flight mode, etc.
     */
    private void updateLogic(UIContext context)
    {
        /* Loop fixture */
        if (BBSSettings.editorLoop.get() && this.isRunning())
        {
            Vector2i loop = this.getLoopingRange();
            int min = loop.x;
            int max = loop.y;
            int ticks = this.getCursor();

            if (!this.recorder.isRecording() && !this.controller.isRecording() && min >= 0 && max >= 0 && min < max && (ticks >= max - 1 || ticks < min))
            {
                this.setCursor(min);
            }
        }

        /* Animate flight mode */
        if (this.dashboard.orbitUI.canControl())
        {
            this.dashboard.orbit.apply(this.position);

            Position current = new Position(this.getCamera());
            boolean check = this.flightEditTime.check();

            if (this.cameraEditor.getClip() != null && this.cameraEditor.isVisible() && this.controller.getPovMode() != UIFilmController.CAMERA_MODE_FREE)
            {
                if (!this.lastPosition.equals(current) && check)
                {
                    this.cameraEditor.editClip(current);
                }
            }

            if (check)
            {
                this.lastPosition.set(current);
            }
        }
        else
        {
            this.dashboard.orbit.setup(this.getCamera());
        }

        /* Rewind playback back to 0 */
        if (this.lastRunning && !this.isRunning())
        {
            this.lastRunning = this.runner.isRunning();

            if (BBSSettings.editorRewind.get())
            {
                this.setCursor(0);
                this.notifyServer(ActionState.RESTART);
            }
        }
    }

    @Override
    public void startRenderFrame(float tickDelta)
    {
        super.startRenderFrame(tickDelta);

        this.controller.startRenderFrame(tickDelta);
    }

    @Override
    public void renderInWorld(WorldRenderContext context)
    {
        super.renderInWorld(context);

        if (!BBSRendering.isIrisShadowPass())
        {
            this.lastProjection.set(RenderSystem.getProjectionMatrix());
            this.lastView.set(context.matrixStack().peek().getPositionMatrix());
        }

        this.controller.renderFrame(context);
    }

    /* IUICameraWorkDelegate implementation */

    public void notifyServer(ActionState state)
    {
        if (this.data == null || !ClientNetwork.isIsBBSModOnServer())
        {
            return;
        }

        String id = this.data.getId();
        int tick = this.getCursor();

        ClientNetwork.sendActionState(id, state, tick);
    }

    public Camera getCamera()
    {
        return this.camera;
    }

    public Camera getWorldCamera()
    {
        return BBSModClient.getCameraController().camera;
    }

    public CameraController getCameraController()
    {
        return BBSModClient.getCameraController();
    }

    @Override
    public int getCursor()
    {
        return this.runner.ticks;
    }

    @Override
    public void setCursor(int value)
    {
        this.flightEditTime.mark();
        this.lastPosition.set(Position.ZERO);

        this.runner.ticks = Math.max(0, value);

        this.notifyServer(ActionState.SEEK);
    }

    public boolean isRunning()
    {
        return this.runner.isRunning();
    }

    public void togglePlayback()
    {
        this.setFlight(false);

        this.runner.toggle(this.getCursor());
        this.lastRunning = this.runner.isRunning();

        if (this.runner.isRunning())
        {
            this.cameraEditor.clips.scale.shiftIntoMiddle(this.getCursor());
            this.replayEditor.shiftDopesheetIntoMiddle(this.getCursor());
        }
    }

    public boolean canUseKeybinds()
    {
        return !this.isFlying();
    }

    public void fillData()
    {
        this.cameraEditor.fillData();
        this.actionEditor.fillData();
    }

    public void teleportToCamera()
    {
        Camera camera = this.getCamera();
        Vector3d cameraPos = camera.position;
        double x = cameraPos.x;
        double y = cameraPos.y;
        double z = cameraPos.z;

        PlayerUtils.teleport(x, y, z, MathUtils.toDeg(camera.rotation.y) - 180F, MathUtils.toDeg(camera.rotation.x));
    }

    public void setPlayerToCamera(boolean value)
    {
        this.playerToCamera = value;
        BBSSettings.editorPlayerFollowsCamera.set(value);
    }

    public boolean checkShowNoCamera()
    {
        boolean noCamera = this.getData().camera.calculateDuration() <= 0;

        if (noCamera)
        {
            UIOverlay.addOverlay(this.getContext(), new UIMessageOverlayPanel(
                UIKeys.FILM_NO_CAMERA_TITLE,
                UIKeys.FILM_NO_CAMERA_DESCRIPTION
            ));
        }

        return noCamera;
    }

    public void updateActors(String filmId, Map<String, Integer> actors)
    {
        if (this.data != null && this.data.getId().equals(filmId))
        {
            this.controller.updateActors(actors);
        }
    }

    @Override
    public boolean handleKeyPressed(UIContext context)
    {
        return this.controller.orbit.keyPressed(context, this.preview.area);
    }

    @Override
    public void applyUndoData(MapType data)
    {
        super.applyUndoData(data);

        /* Re-read the film-wide property fields (player stats, relative coordinates,
         * description): they aren't self-syncing like the keyframable clip/replay
         * fields, so undo/redo would otherwise restore the data but leave them stale */
        this.filmProperties.refresh();

        /* This panel is visited first (pre-order), so sync the inline form editor
         * eagerly: undo may have swapped the replay's form instance and the category
         * tab widgets receive their own undo data right after this */
        this.parameters.formEditor.syncEditor();

        this.showPanel(data.getInt("panel"));
        this.setCursor(data.getInt("tick"));
        this.controller.createEntities();
    }

    @Override
    public void collectUndoData(MapType data)
    {
        super.collectUndoData(data);

        data.putInt("panel", this.getPanelIndex());
        data.putInt("tick", this.getCursor());
    }

    @Override
    protected boolean canSave(UIContext context)
    {
        return !this.recorder.isRecording();
    }
}
