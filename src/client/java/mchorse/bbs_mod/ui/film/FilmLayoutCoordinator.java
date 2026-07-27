package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.ui.EditorLayoutNode;
import mchorse.bbs_mod.settings.values.ui.ValueEditorLayout;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.layout.ILayoutSource;
import mchorse.bbs_mod.ui.framework.elements.layout.UIDockLayout;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.presets.UICopyPasteController;
import mchorse.bbs_mod.utils.presets.PresetManager;

import java.util.HashSet;
import java.util.List;

/**
 * Owns the film editor's {@link UIDockLayout} and everything about the dock's
 * layout tree: the two-layout {@link ILayoutSource} binding (the camera and
 * replay sub-editors each keep their own arrangement, switched live by
 * {@link #getCurrentFilmLayoutEditor()}), the required-panel {@code ensure} for
 * older saved layouts, layout presets, the separate-layouts toggle, and the
 * lock/unlock button with its context menu.
 *
 * <p>The panel keeps the higher-level concerns the dock only triggers — which
 * sub-editor is shown ({@code showPanel}/mode), sub-editor visibility, splash
 * and the per-film timeline view/scroll persistence — and reaches in here for
 * the dock operations it needs (relayout, activate a panel, is the clip editor
 * up). The dock's {@code onChanged}/{@code onSplitterDragEnd}/{@code gate}
 * callbacks route back to the panel, which owns that follow-up state.</p>
 */
public class FilmLayoutCoordinator
{
    private static final String PANEL_PREVIEW_ID = "preview";
    private static final String PANEL_CLIP_EDITOR_ID = "clipEditor";
    private static final String PANEL_DOPESHEET_ID = "dopesheet";
    private static final String PANEL_REPLAYS_LIST_ID = "replaysList";
    private static final String PANEL_PROPERTIES_ID = "properties";

    private final UIFilmPanel panel;
    private final UIDockLayout dock;
    private final UICopyPasteController layoutPresetsController;

    /* Layout control: click toggles the lock, right-click opens presets/bind/reset */
    private final UIIcon layoutLock;

    public FilmLayoutCoordinator(UIFilmPanel panel, UIElement clipEditorCell)
    {
        this.panel = panel;

        /* Dockable layout shared with the particle editor. The film supplies the two-layout source
         * (camera/replay with binding), the preview, the required-panel ensure for older
         * layouts, and follow-ups that re-sync sub-editor visibility and preview sizing.
         * Built before the lock button below, whose callbacks capture the dock. */
        this.dock = new UIDockLayout();
        this.dock.full(panel.editor);
        this.dock.source(this.createFilmLayoutSource())
            .gate(panel::hasFilmInCurrentTab)
            .ensure(this::ensureFilmLayoutPanels)
            .onChanged(panel::onDockLayoutChanged)
            .onSplitterDragEnd(panel::applyPreviewSizeToBBS);
        this.dock.addPanel(PANEL_PREVIEW_ID, panel.preview, Icons.VIDEO_CAMERA, UIKeys.FILM_PANEL_PREVIEW);
        this.dock.addPanel(PANEL_CLIP_EDITOR_ID, clipEditorCell, Icons.FILM, UIKeys.FILM_PANEL_CLIP_EDITOR);
        this.dock.addPanel(PANEL_DOPESHEET_ID, panel.replayEditor, Icons.CURVES, UIKeys.FILM_PANEL_DOPESHEET);
        this.dock.addPanel(PANEL_REPLAYS_LIST_ID, panel.replayEditor.replaysList, Icons.LIST, UIKeys.FILM_PANEL_REPLAYS);
        this.dock.addPanel(PANEL_PROPERTIES_ID, panel.parameters, Icons.PROPERTIES, UIKeys.FILM_PANEL_PROPERTIES);

        this.layoutPresetsController = new UICopyPasteController(PresetManager.LAYOUTS, "_CopyFilmLayout")
            .supplier(this::getFilmLayoutPresetData)
            .consumer(this::applyFilmLayoutFromPreset);

        this.layoutLock = new UIIcon(() -> this.dock.isLocked() ? Icons.LOCKED : Icons.UNLOCKED, (b) -> this.dock.toggleLock());
        this.layoutLock.context(this::fillLayoutContextMenu);
    }

    /**
     * Build the dock's element tree and attach it to the panel's editor area. Called
     * after the panel has stored this coordinator, because {@link UIDockLayout#mount()}
     * eagerly fires the {@code onChanged} callback, which routes back through the panel
     * into {@link #isClipEditorActive()} — the coordinator reference must already be set.
     */
    public void mount()
    {
        this.dock.mount();
        this.panel.editor.add(this.dock);
    }

    /** The lock/unlock top-bar button (also opens the presets/bind/reset menu). */
    public UIIcon getLayoutLock()
    {
        return this.layoutLock;
    }

    public boolean isLocked()
    {
        return this.dock.isLocked();
    }

    /** Recompute the dock flex tree (after a resize, layout switch or film load). */
    public void relayout()
    {
        this.dock.setupFlex(true);
    }

    public boolean cycleDockStackTab(int direction)
    {
        return this.dock.cycleDockStackTab(direction);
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

    /** Whether the clip editor cell is the active panel in its stack. */
    public boolean isClipEditorActive()
    {
        return this.dock.isPanelActive(PANEL_CLIP_EDITOR_ID);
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
                return FilmLayoutCoordinator.this.getFilmLayoutSettings();
            }

            @Override
            public EditorLayoutNode getRoot()
            {
                return FilmLayoutCoordinator.this.getCurrentLayoutRoot();
            }

            @Override
            public void setRoot(EditorLayoutNode root)
            {
                FilmLayoutCoordinator.this.setCurrentLayoutRoot(root);
            }

            @Override
            public List<EditorLayoutNode.SplitterNode> getSplitters()
            {
                return FilmLayoutCoordinator.this.getCurrentFilmSplitters();
            }

            @Override
            public List<EditorLayoutNode.SplitterNode> getSplittersForWrite()
            {
                return FilmLayoutCoordinator.this.getCurrentFilmSplittersForWrite();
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
        return this.panel.getEditorState().isReplayMode() ? ValueEditorLayout.FilmEditor.REPLAY : ValueEditorLayout.FilmEditor.CAMERA;
    }

    private ValueEditorLayout getFilmLayoutSettings()
    {
        return BBSSettings.editorLayoutSettings;
    }

    /** The active sub-editor's saved layout root (camera or replay); used to detect layout swaps. */
    public EditorLayoutNode getCurrentLayoutRoot()
    {
        return this.getFilmLayoutSettings().getFilmLayoutRoot(this.getCurrentFilmLayoutEditor());
    }

    private void setCurrentLayoutRoot(EditorLayoutNode root)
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
        /* Insert any required panel missing from the saved layout (for instance a panel
         * added after the layout was last saved) so every editor cell stays reachable. */
        EditorLayoutNode out = root;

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
        UIContext context = this.panel.getContext();

        this.layoutPresetsController.openPresets(context, context.mouseX, context.mouseY);
    }
}
