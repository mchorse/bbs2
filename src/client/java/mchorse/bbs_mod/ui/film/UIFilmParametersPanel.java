package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.film.clips.UIClip;
import mchorse.bbs_mod.ui.film.replays.UIFilmFormEditor;
import mchorse.bbs_mod.ui.film.replays.UIReplayEntityProperties;
import mchorse.bbs_mod.ui.film.replays.UIReplayPropertiesPanel;
import mchorse.bbs_mod.ui.forms.editors.UIForms;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.forms.editors.panels.UIFormPanel;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIPanelBase;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.clips.Clip;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Unified parameters panel of the film editor — a single dockable cell hosting every
 * property editor as tabs. The tab set adapts to the editor mode and selection:
 *
 * <ul>
 *     <li><b>Film</b> — film-wide properties, always present.</li>
 *     <li><b>Replay</b> — the selected replay's properties (replay mode).</li>
 *     <li><b>Form categories</b> — one tab per category panel of the selected
 *     replay's form (Pose · IK · Physics · Constraints · Actions · General — the
 *     set depends on the form type), each presenting the panel's options column
 *     under the standalone editor's exact label and icon (replay mode).</li>
 *     <li><b>Clip</b> — the picked clip's fields (camera clip in camera mode, action
 *     clip in replay mode). This panel owns building the clip's fields panel from the
 *     state; the timelines only report picks.</li>
 * </ul>
 *
 * Nothing pushes updates here: the panel reconciles against {@link FilmEditorContext}
 * (mode, replay, active clip, the form editor's panel set) once per frame — and on
 * demand through {@link #getClipPanel()}, so e.g. flight editing keeps working while
 * this dock cell is hidden. Rebuilding the tab set preserves the active tab when it's
 * still present (form tabs match by panel class across form switches); otherwise the
 * freshly picked selection's tab gets activated, falling back to Film.
 */
public class UIFilmParametersPanel extends UIElement
{
    private final UIFilmPanel filmPanel;

    public UIPanelBase<UIElement> tabs;

    public UIFilmPropertiesPanel filmProperties;
    public UIReplayPropertiesPanel replayProperties;
    public UIReplayEntityProperties entityProperties;
    public UIFilmFormEditor formEditor;

    /** Body-part hierarchy navigator (surfaces as a tab when the form has parts). */
    private final UIForms partsList;
    /** After a body-part switch through the navigator, jump to the new form's default category tab. */
    private boolean pendingFormFocus;

    /* Reconciliation key: what the tab set was last built for */
    private Replay replay;
    private boolean replayMode;
    private Clip clip;
    private UIClip clipPanel;
    private UIForm builtFormEditor;

    /* Tab page (a panel's options column) → the category panel it belongs to */
    private final Map<UIElement, UIFormPanel<?>> formTabs = new LinkedHashMap<>();

    /* The tab each mode was last left on, so switching editors comes back to it */
    private final TabMemory replayTabs = new TabMemory();
    private final TabMemory cameraTabs = new TabMemory();

    public UIFilmParametersPanel(UIFilmPanel filmPanel, UIFilmPropertiesPanel filmProperties, UIReplayPropertiesPanel replayProperties)
    {
        this.filmPanel = filmPanel;
        this.filmProperties = filmProperties;
        this.replayProperties = replayProperties;
        this.entityProperties = new UIReplayEntityProperties(filmPanel);
        this.formEditor = new UIFilmFormEditor(filmPanel);
        this.partsList = new UIForms((entries) ->
        {
            if (entries.isEmpty())
            {
                return;
            }

            Form form = entries.get(0).getForm();

            if (form != null)
            {
                this.formEditor.editForm(form);
                this.pendingFormFocus = true;
            }
        });

        this.tabs = new UIPanelBase<>(Direction.TOP)
        {
            @Override
            protected void renderBackground(UIContext context, int x, int y, int w, int h)
            {
                context.batcher.box(x, y, x + w, y + h, BBSColors.a75());
            }
        };

        this.tabs.full(this);
        this.add(this.tabs);
        this.rebuildTabs(null, null, null);
    }

    /**
     * Reconcile the tab set (and the Clip tab's fields panel) against the editor
     * state. Cheap identity compares when nothing changed — the form editor's
     * {@link UIForm} identity covers replay switches, form swaps and sub-form
     * picks, all of which change the category tab set.
     */
    private void reconcile()
    {
        FilmEditorContext state = this.filmPanel.getEditorState();
        boolean replayMode = state.isReplayMode();
        Replay replay = state.getReplay();
        Clip clip = state.getActiveClip();
        UIForm formEditorUI = null;

        if (replayMode && replay != null)
        {
            this.formEditor.syncEditor();
            formEditorUI = this.formEditor.editor;
        }

        if (replayMode == this.replayMode && replay == this.replay && clip == this.clip && formEditorUI == this.builtFormEditor)
        {
            return;
        }

        boolean replayPicked = replay != this.replay && replay != null;
        boolean clipPicked = clip != this.clip && clip != null;
        boolean clipChanged = clip != this.clip;

        /* Read while the clip tab's page is still the one on screen — it is replaced just
         * below, and afterwards nothing identifies the old element as having been that tab */
        boolean activeIsClip = this.tabs.view != null && this.tabs.view == this.clipPanel;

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

        /* A form editor rebuild replaces the tab pages; carry the active category
         * over by panel class (startEdit's preferred-panel idiom) */
        UIFormPanel<?> activeFormPanel = this.formTabs.get(this.tabs.view);
        Class<?> preferredFormPanel = activeFormPanel == null ? null : activeFormPanel.getClass();
        UIElement active = this.tabs.view;

        /* A fresh pick brings its tab up; otherwise the active tab is preserved */
        UIElement preferred = clipPicked && this.clipPanel != null ? this.clipPanel : replayPicked ? this.replayProperties : null;

        /* Each mode keeps its own tab. Camera mode can't show the replay's tabs (form
         * categories, Replay, Entity, Parts), so a switch would otherwise strand the user
         * on Film and, on the way back, keep him there — the tab on screen is always a
         * valid one to stay on. Park the mode being left and seed from the one entered. */
        if (replayMode != this.replayMode)
        {
            TabMemory outgoing = this.replayMode ? this.replayTabs : this.cameraTabs;
            TabMemory incoming = replayMode ? this.replayTabs : this.cameraTabs;

            outgoing.panel = active;
            outgoing.formPanel = preferredFormPanel;
            outgoing.clip = activeIsClip;

            active = incoming.panel;
            preferredFormPanel = incoming.formPanel;

            /* The clip tab's page is a fresh UIClip for every clip, so a remembered element
             * is already dead by now — the tab can only be recovered through the current one */
            if (incoming.clip)
            {
                active = this.clipPanel;
            }

            /* The clip pick a mode switch reports is only getActiveClip() changing source
             * (action clip in replay mode, camera clip in camera mode), not the user choosing
             * one, so it must not outrank a tab this mode was already left on. With nothing
             * remembered — the first visit — it still decides. */
            if (active != null || preferredFormPanel != null)
            {
                preferred = null;
            }
        }

        this.replayMode = replayMode;
        this.replay = replay;
        this.clip = clip;
        this.builtFormEditor = formEditorUI;

        this.rebuildTabs(active, preferred, preferredFormPanel);

        if (clipChanged && this.clipPanel != null)
        {
            this.clipPanel.fillData();
            this.clipPanel.restoreScroll();
        }
    }

    /**
     * The form category panel behind the active tab, or null when a non-form tab
     * (Film / Replay / Entity / Body parts / Clip) is up. Lets the form editor route
     * the viewport gizmo to the panel-specific transform (e.g. the anchor tab).
     */
    public UIFormPanel<?> getActiveFormPanel()
    {
        return this.formTabs.get(this.tabs.view);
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
     * Bring a form category tab up — by its panel class, or the form's default
     * category when null. Viewport bone picking and the edit-form button land here:
     * switches into replay mode when needed and surfaces this panel's dock cell.
     */
    public void focusFormTab(Class<?> panelClass)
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

        /* The category tabs must exist before one can be activated */
        this.reconcile();
        this.filmPanel.activatePropertiesPanel();

        if (panelClass == null && this.builtFormEditor != null && this.builtFormEditor.defaultPanel != null)
        {
            panelClass = this.builtFormEditor.defaultPanel.getClass();
        }

        for (Map.Entry<UIElement, UIFormPanel<?>> entry : this.formTabs.entrySet())
        {
            if (entry.getValue().getClass() == panelClass)
            {
                this.tabs.setPanel(entry.getKey());

                break;
            }
        }

        this.resize();
    }

    /**
     * Bring up the property tab that edits the given dope sheet track. A form track
     * routes to the inline form editor's category tab (pose/anchor/IK/physics/model/
     * general); a replay-level track routes to the Replay tab for display properties
     * (name tag, shadow) or the Entity tab for the entity cluster (position, rotation,
     * equipment, velocity, state, input). Clicking a keyframe in the dope sheet lands here.
     */
    public void focusSheet(UIKeyframeSheet sheet)
    {
        /* Property-backed tracks resolve their form from the leaf; property-less tracks
         * (IK/physics controls, material) carry it on the sheet. Replay-level tracks
         * (entity cluster, display props) have no owning form. */
        Form form = sheet.property != null ? FormUtils.getForm(sheet.property) : sheet.form;

        if (form != null)
        {
            this.formEditor.focusSheet(sheet);

            return;
        }

        FilmEditorContext state = this.filmPanel.getEditorState();
        Replay replay = state.getReplay();

        if (replay == null)
        {
            return;
        }

        if (!state.isReplayMode())
        {
            this.filmPanel.showPanel(this.filmPanel.replayEditor);
        }

        this.reconcile();
        this.filmPanel.activatePropertiesPanel();

        this.tabs.setPanel(replay.getDisplayProperties().contains(sheet.property) ? this.replayProperties : this.entityProperties);
        this.resize();
    }

    /**
     * The inline form editor while replay mode is active, null otherwise — the film
     * viewport consults this to decide whether its gizmo and picking route to the
     * form editor. Its category panels live on this panel's tabs, but the gizmo
     * works regardless of which tab (or dock cell) is on screen, like any viewport
     * tool.
     */
    public UIFilmFormEditor getActiveFormEditor()
    {
        FilmEditorContext state = this.filmPanel.getEditorState();

        return state.isReplayMode() && state.getReplay() != null ? this.formEditor : null;
    }

    /**
     * Whether the Entity properties tab is the one currently up, so the film viewport
     * gizmo drives the replay's own placement (position + yaw) instead of the form/bone
     * transform. Unlike {@link #getActiveFormEditor} this IS gated on the visible tab —
     * the entity gizmo replaces the form gizmo only while its tab is the active one.
     */
    public boolean isEntityTabActive()
    {
        return this.tabs.view == this.entityProperties;
    }

    @Override
    public void render(UIContext context)
    {
        this.reconcile();

        /* A body-part pick switched the edited form (reconcile above rebuilt its tabs);
         * land the user on an editable category instead of leaving them on the navigator */
        if (this.pendingFormFocus)
        {
            this.pendingFormFocus = false;
            this.activateDefaultFormTab();
        }

        super.render(context);
    }

    /** Bring the current form's default category tab up (after a body-part switch). */
    private void activateDefaultFormTab()
    {
        if (this.builtFormEditor == null || this.builtFormEditor.defaultPanel == null)
        {
            return;
        }

        Class<?> defaultPanel = this.builtFormEditor.defaultPanel.getClass();

        for (Map.Entry<UIElement, UIFormPanel<?>> entry : this.formTabs.entrySet())
        {
            if (entry.getValue().getClass() == defaultPanel)
            {
                this.tabs.setPanel(entry.getKey());

                return;
            }
        }
    }

    /**
     * Recompute the tab set from the current mode and selection. {@code active} stays
     * active when still present; a rebuilt form editor's category tab matches by
     * {@code preferredFormPanel} class; otherwise {@code preferred} (when present) or
     * Film wins. {@code active} is passed in rather than read off the tabs because a mode
     * switch seeds it from the entered mode's memory instead of the tab on screen, which
     * belongs to the mode being left.
     */
    private void rebuildTabs(UIElement active, UIElement preferred, Class<?> preferredFormPanel)
    {
        this.tabs.clearPanels();
        this.formTabs.clear();

        this.tabs.registerPanel(this.filmProperties, UIKeys.FILM_PROPERTIES_TAB_FILM, Icons.FILM);

        if (this.replayMode && this.replay != null)
        {
            this.tabs.registerPanel(this.replayProperties, UIKeys.FILM_PROPERTIES_TAB_REPLAY, Icons.PROPERTIES);
            this.tabs.registerPanel(this.entityProperties, UIKeys.FILM_PROPERTIES_TAB_ENTITY, Icons.PLAYER);

            /* Body-part navigator: the form hierarchy as a tab, so any sub-form can be
             * dived into (viewport picking only reaches visible, pickable geometry) */
            Form root = this.filmPanel.getEditorState().getForm();

            if (root != null && !root.parts.getAllTyped().isEmpty())
            {
                this.partsList.setForm(root);
                this.partsList.setCurrentForm(this.formEditor.editor == null ? null : this.formEditor.editor.form);
                this.tabs.registerPanel(this.partsList, UIKeys.FILM_PROPERTIES_TAB_PARTS, Icons.LIMB);
            }

            if (this.builtFormEditor != null)
            {
                /* One tab per category panel, under the standalone editor's exact
                 * label and icon; the page is the panel's own options column
                 * (full-size, scrolling on its own), detached from the headless
                 * panel it was constructed in */
                for (Object object : this.builtFormEditor.panels)
                {
                    UIFormPanel<?> panel = (UIFormPanel<?>) object;

                    /* Rigging/setup categories (IK, physics, constraints) are hidden from the
                     * inline property tabs to reduce clutter; they stay in the form editor */
                    if (panel.isAdvancedFormPanel())
                    {
                        continue;
                    }

                    panel.options.removeFromParent();
                    this.tabs.registerPanel(panel.options, this.builtFormEditor.getPanelTooltip(panel), this.builtFormEditor.getPanelIcon(panel));
                    this.formTabs.put(panel.options, panel);
                }
            }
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
        else if (preferredFormPanel != null)
        {
            for (Map.Entry<UIElement, UIFormPanel<?>> entry : this.formTabs.entrySet())
            {
                if (entry.getValue().getClass() == preferredFormPanel)
                {
                    panel = entry.getKey();

                    break;
                }
            }
        }

        if (preferred != null && this.tabs.panels.contains(preferred))
        {
            panel = preferred;
        }

        this.tabs.setPanel(panel);
        this.resize();
    }

    /**
     * A mode's remembered tab. Three fields because the tabs keep their identity in three
     * different ways: the fixed pages (Film, Replay, Entity, Parts) are long-lived instances,
     * a form category page is replaced whenever the form editor rebuilds and is only
     * recognisable by its panel class afterwards, and the clip page is a fresh {@link UIClip}
     * per clip — so nothing about it survives except the fact that it was the tab.
     */
    private static class TabMemory
    {
        private UIElement panel;
        private Class<?> formPanel;
        private boolean clip;
    }
}
