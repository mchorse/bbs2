package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.clips.UIClip;
import mchorse.bbs_mod.ui.film.replays.UIFilmFormEditor;
import mchorse.bbs_mod.ui.film.replays.UIReplayPropertiesPanel;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIPanelBase;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.clips.Clip;

/**
 * Unified parameters panel of the film editor — a single dockable cell hosting every
 * property editor as tabs. The tab set adapts to the editor mode and selection:
 *
 * <ul>
 *     <li><b>Film</b> — film-wide properties, always present.</li>
 *     <li><b>Replay</b> — the selected replay's properties, with the inline form
 *     editor's category sections stacked below them (replay mode).</li>
 *     <li><b>Clip</b> — the picked clip's fields (camera clip in camera mode, action
 *     clip in replay mode). This panel owns building the clip's fields panel from the
 *     state; the timelines only report picks.</li>
 * </ul>
 *
 * Nothing pushes updates here: the panel reconciles against {@link FilmEditorContext}
 * (mode, replay, active clip) once per frame — and on demand through
 * {@link #getClipPanel()}, so e.g. flight editing keeps working while this dock cell
 * is hidden. Rebuilding the tab set preserves the active tab when it's still present;
 * otherwise the freshly picked selection's tab gets activated, falling back to Film.
 */
public class UIFilmParametersPanel extends UIElement
{
    private final UIFilmPanel filmPanel;

    public UIPanelBase<UIElement> tabs;

    public UIFilmPropertiesPanel filmProperties;
    public UIReplayPropertiesPanel replayProperties;

    /* Reconciliation key: what the tab set was last built for */
    private Replay replay;
    private boolean replayMode;
    private Clip clip;
    private UIClip clipPanel;

    public UIFilmParametersPanel(UIFilmPanel filmPanel, UIFilmPropertiesPanel filmProperties, UIReplayPropertiesPanel replayProperties)
    {
        this.filmPanel = filmPanel;
        this.filmProperties = filmProperties;
        this.replayProperties = replayProperties;

        this.tabs = new UIPanelBase<>(Direction.TOP)
        {
            @Override
            protected void renderBackground(UIContext context, int x, int y, int w, int h)
            {
                context.batcher.box(x, y, x + w, y + h, BBSColors.chromeSurface());
            }
        };

        this.refreshEditPanelOffset();
        this.add(this.tabs);
        this.rebuildTabs(null);
    }

    /** Reposition the tab host, leaving room for the panel drag handle when the layout is unlocked. */
    public void refreshEditPanelOffset()
    {
        int top = this.filmPanel.getEditPanelTopOffsetPx();

        this.tabs.relative(this).x(0).y(0, top).w(1F).h(1F, -top);
        this.resize();
    }

    /**
     * Reconcile the tab set (and the Clip tab's fields panel) against the editor
     * state. Cheap identity compares when nothing changed.
     */
    private void reconcile()
    {
        FilmEditorContext state = this.filmPanel.getEditorState();
        boolean replayMode = state.isReplayMode();
        Replay replay = state.getReplay();
        Clip clip = state.getActiveClip();

        if (replayMode == this.replayMode && replay == this.replay && clip == this.clip)
        {
            return;
        }

        boolean replayPicked = replay != this.replay && replay != null;
        boolean clipPicked = clip != this.clip && clip != null;
        boolean clipChanged = clip != this.clip;

        if (clipChanged)
        {
            UIClip.saveScroll(this.clipPanel);

            this.clipPanel = null;

            if (clip != null)
            {
                try
                {
                    this.clipPanel = UIClip.createPanel(clip, this.filmPanel.getActiveClipsPanel());
                    this.clipPanel.setUndoId("clip_panel");
                }
                catch (Exception e)
                {
                    e.printStackTrace();
                }
            }
        }

        this.replayMode = replayMode;
        this.replay = replay;
        this.clip = clip;

        /* A fresh pick brings its tab up; otherwise the active tab is preserved */
        this.rebuildTabs(clipPicked && this.clipPanel != null ? this.clipPanel : replayPicked ? this.replayProperties : null);

        if (clipChanged && this.clipPanel != null)
        {
            this.clipPanel.fillData();
            this.clipPanel.restoreScroll();
        }
    }

    /**
     * The picked clip's fields panel (reconciled on demand, so it's current even
     * while this dock cell is hidden — flight editing relies on that).
     */
    public UIClip getClipPanel()
    {
        this.reconcile();

        return this.clipPanel;
    }

    /**
     * Bring the Replay tab (which hosts the inline form editor's sections) up — the
     * replay properties' edit-form button and the replay list's edit keybind land
     * here: switches into replay mode when needed and surfaces this panel's dock
     * cell in case it's tucked behind a stack tab.
     */
    public void focusReplayTab()
    {
        FilmEditorContext state = this.filmPanel.getEditorState();

        if (state.getReplay() == null)
        {
            return;
        }

        if (!state.isReplayMode())
        {
            this.filmPanel.showPanel(this.filmPanel.replayEditor);
        }

        /* The Replay tab must exist before it can be activated */
        this.reconcile();
        this.filmPanel.activatePropertiesPanel();
        this.tabs.setPanel(this.replayProperties);
        this.resize();
    }

    /**
     * The inline form editor while replay mode is active, null otherwise — the film
     * viewport consults this to decide whether its gizmo and picking route to the
     * form editor. Its fields live on the Replay tab, but the gizmo works regardless
     * of which tab (or dock cell) is on screen, like any viewport tool.
     */
    public UIFilmFormEditor getActiveFormEditor()
    {
        FilmEditorContext state = this.filmPanel.getEditorState();

        return state.isReplayMode() && state.getReplay() != null ? this.replayProperties.formEditor : null;
    }

    @Override
    public void render(UIContext context)
    {
        this.reconcile();

        super.render(context);
    }

    /**
     * Recompute the tab set from the current mode and selection. The active tab stays
     * active when still present; otherwise {@code preferred} (when present) or Film wins.
     */
    private void rebuildTabs(UIElement preferred)
    {
        UIElement active = this.tabs.view;

        this.tabs.clearPanels();

        this.tabs.registerPanel(this.filmProperties, UIKeys.FILM_PROPERTIES_TAB_FILM, Icons.FILM);

        if (this.replayMode && this.replay != null)
        {
            this.tabs.registerPanel(this.replayProperties, UIKeys.FILM_PROPERTIES_TAB_REPLAY, Icons.PROPERTIES);
        }

        if (this.clipPanel != null)
        {
            this.tabs.registerPanel(this.clipPanel, UIKeys.FILM_PROPERTIES_TAB_CLIP, Icons.EDITOR);
        }

        UIElement panel = this.filmProperties;

        if (active != null && this.tabs.panels.contains(active))
        {
            panel = active;
        }

        if (preferred != null && this.tabs.panels.contains(preferred))
        {
            panel = preferred;
        }

        this.tabs.setPanel(panel);
        this.resize();
    }
}
