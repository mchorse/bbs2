package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.film.clips.UIClip;
import mchorse.bbs_mod.ui.film.replays.UIFilmFormEditor;
import mchorse.bbs_mod.ui.film.replays.UIReplayAnchorPanel;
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
public class UIFilmParametersPanel extends UIElement
{
    private final UIFilmPanel filmPanel;

    public UIPanelBase<UIElement> tabs;

    public UIFilmPropertiesPanel filmProperties;
    public UIReplayPropertiesPanel replayProperties;
    public UIReplayAnchorPanel anchorProperties;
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
        this.anchorProperties = new UIReplayAnchorPanel(filmPanel);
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
        if (replayMode != this.replayMode)
        {
            TabMemory outgoing = this.replayMode ? this.replayTabs : this.cameraTabs;
            TabMemory incoming = replayMode ? this.replayTabs : this.cameraTabs;

            outgoing.panel = active;
            outgoing.formPanel = preferredFormPanel;
            outgoing.clip = activeIsClip;

            active = incoming.panel;
            preferredFormPanel = incoming.formPanel;
            if (incoming.clip)
            {
                active = this.clipPanel;
            }
            if (active != null || preferredFormPanel != null)
            {
                preferred = null;
            }
        }

        this.replayMode = replayMode;
        this.replay = replay;
        this.clip = clip;
        this.builtFormEditor = formEditorUI;
        this.anchorProperties.setReplay(replayMode ? replay : null);

        this.rebuildTabs(active, preferred, preferredFormPanel);

        if (clipChanged && this.clipPanel != null)
        {
            this.clipPanel.fillData();
            this.clipPanel.restoreScroll();
        }
    }

    public UIFormPanel<?> getActiveFormPanel()
    {
        return this.formTabs.get(this.tabs.view);
    }

    public UIClip getClipPanel()
    {
        this.reconcile();

        return this.clipPanel;
    }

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

    public void focusSheet(UIKeyframeSheet sheet)
    {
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

        if (sheet.property == replay.nameTag)
        {
            return;
        }

        this.reconcile();
        this.filmPanel.activatePropertiesPanel();

        this.tabs.setPanel(sheet.property == replay.anchor ? this.anchorProperties : this.replayProperties);
        this.resize();
    }

    public UIFilmFormEditor getActiveFormEditor()
    {
        FilmEditorContext state = this.filmPanel.getEditorState();

        return state.isReplayMode() && state.getReplay() != null ? this.formEditor : null;
    }

    public boolean isEntityTabActive()
    {
        return this.tabs.view == this.replayProperties;
    }

    public boolean isAnchorTabActive()
    {
        return this.tabs.view == this.anchorProperties;
    }

    public BaseKeyframeFactoryValue<?> getEditedProperty()
    {
        Replay replay = this.filmPanel.getEditorState().getReplay();

        if (!this.filmPanel.isReplayMode() || replay == null)
        {
            return null;
        }

        return this.isAnchorTabActive() ? replay.anchor : this.formEditor.getEditedProperty();
    }

    public void holdEditedGizmoPose()
    {
        if (this.isAnchorTabActive())
        {
            this.anchorProperties.holdEditedGizmoPose();
        }
        else if (this.getActiveFormEditor() != null)
        {
            this.formEditor.holdEditedGizmoPose();
        }
    }

    @Override
    public void render(UIContext context)
    {
        this.reconcile();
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

        if (this.replayMode && this.replay != null)
        {
            this.tabs.registerPanel(this.anchorProperties, UIKeys.FILM_PROPERTIES_TAB_ANCHOR, Icons.ANCHOR);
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

    private static class TabMemory
    {
        private UIElement panel;
        private Class<?> formPanel;
        private boolean clip;
    }
}
