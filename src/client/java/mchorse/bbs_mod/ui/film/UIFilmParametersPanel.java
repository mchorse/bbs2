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

/**
 * Unified parameters panel of the film editor — a single dockable cell hosting every
 * property editor as tabs. The tab set adapts to the editor mode and selection:
 *
 * <ul>
 *     <li><b>Film</b> — film-wide properties, always present.</li>
 *     <li><b>Replay</b> — the selected replay's properties (replay mode).</li>
 *     <li><b>Form</b> — the selected replay's form, edited inline against the film
 *     preview viewport (replay mode).</li>
 *     <li><b>Clip</b> — the picked clip's fields (camera clip in camera mode, action
 *     clip in replay mode).</li>
 * </ul>
 *
 * Rebuilding the tab set preserves the active tab when it's still present; otherwise
 * the rebuild's preferred tab (the reason the set changed — a freshly picked replay or
 * clip) gets activated, falling back to Film.
 */
public class UIFilmParametersPanel extends UIElement
{
    private final UIFilmPanel filmPanel;

    public UIPanelBase<UIElement> tabs;

    public UIFilmPropertiesPanel filmProperties;
    public UIReplayPropertiesPanel replayProperties;
    public UIFilmFormEditor formEditor;

    private Replay replay;
    private boolean replayMode;
    private UIClip clipPanel;

    public UIFilmParametersPanel(UIFilmPanel filmPanel, UIFilmPropertiesPanel filmProperties, UIReplayPropertiesPanel replayProperties)
    {
        this.filmPanel = filmPanel;
        this.filmProperties = filmProperties;
        this.replayProperties = replayProperties;
        this.formEditor = new UIFilmFormEditor(filmPanel);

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

    /** Which sub-editor is active; drives the Replay and Form tabs' presence. */
    public void setReplayMode(boolean replayMode)
    {
        if (this.replayMode != replayMode)
        {
            this.replayMode = replayMode;
            this.rebuildTabs(null);
        }
    }

    public void setReplay(Replay replay)
    {
        boolean changed = this.replay != replay;
        UIElement preferred = null;

        /* A freshly picked replay brings its properties up, unless the user is already
         * on a replay-scoped tab (Replay/Form) — those stay put and just re-target. */
        if (changed && replay != null && this.tabs.view != this.formEditor)
        {
            preferred = this.replayProperties;
        }

        this.replay = replay;
        this.formEditor.setReplay(replay);
        this.rebuildTabs(preferred);
    }

    /** Host the clip panel built by the clip timeline for the picked clip; null clears the Clip tab. */
    public void setClip(UIClip clipPanel)
    {
        boolean changed = this.clipPanel != clipPanel;

        if (this.clipPanel != null && changed)
        {
            this.clipPanel.removeFromParent();
        }

        this.clipPanel = clipPanel;
        this.rebuildTabs(changed && clipPanel != null ? clipPanel : null);
    }

    public UIClip getClipPanel()
    {
        return this.clipPanel;
    }

    /**
     * Bring the Form tab up (the replay properties' edit-form button, the replay
     * list's edit keybind): switches into replay mode when needed and surfaces this
     * panel's dock cell in case it's tucked behind a stack tab.
     */
    public void focusFormTab()
    {
        if (this.replay == null)
        {
            return;
        }

        if (!this.replayMode)
        {
            this.filmPanel.showPanel(this.filmPanel.replayEditor);
        }

        if (this.hasFormTab())
        {
            this.filmPanel.activatePropertiesPanel();
            this.tabs.setPanel(this.formEditor);
            this.resize();
        }
    }

    /**
     * The inline form editor when the Form tab is the active one (and this panel is
     * actually on screen), null otherwise — the film viewport consults this to decide
     * whether its gizmo and picking route to the Form tab.
     */
    public UIFilmFormEditor getActiveFormEditor()
    {
        return this.isVisible() && this.tabs.view == this.formEditor ? this.formEditor : null;
    }

    private boolean hasFormTab()
    {
        return this.replayMode && this.replay != null;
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

        if (this.hasFormTab())
        {
            this.tabs.registerPanel(this.replayProperties, UIKeys.FILM_PROPERTIES_TAB_REPLAY, Icons.PROPERTIES);
            this.tabs.registerPanel(this.formEditor, UIKeys.FILM_PROPERTIES_TAB_FORM, Icons.POSE);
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
