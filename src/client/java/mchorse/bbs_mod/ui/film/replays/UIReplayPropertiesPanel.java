package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.FilmEditorContext;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.forms.UINestedEdit;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.UIAnchorKeyframeFactory;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;

import java.util.function.Consumer;

public class UIReplayPropertiesPanel extends UIElement
{
    private final UIFilmPanel filmPanel;

    public UIElement properties;
    public UINestedEdit pickEdit;
    public UIToggle enabled;
    public UITextbox label;
    public UITextbox nameTag;
    public UIToggle shadow;
    public UITrackpad shadowSize;
    public UIToggle shadowFollow;
    public UITrackpad shadowOffsetX;
    public UITrackpad shadowOffsetY;
    public UITrackpad shadowOffsetZ;
    public UITrackpad looping;
    public UIToggle actor;
    public UIToggle fp;
    public UIToggle relative;
    public UITrackpad relativeOffsetX;
    public UITrackpad relativeOffsetY;
    public UITrackpad relativeOffsetZ;
    public UIToggle axesPreview;
    public UIButton pickAxesPreviewBone;
    public UIReplayEntityProperties entityProperties;
    public UIFilmFormEditor formEditor;

    private UIReplayList list;
    private Replay replay;
    /* Reconciliation key parts alongside the replay itself */
    private Form builtForm;
    private int builtTracksRevision = -1;

    public UIReplayPropertiesPanel(UIFilmPanel filmPanel)
    {
        this.filmPanel = filmPanel;

        this.pickEdit = new UINestedEdit((editing) ->
        {
            if (this.list == null)
            {
                return;
            }

            Replay r = this.list.getSelectedReplayFirst();

            if (r == null)
            {
                return;
            }

            /* Editing happens inline below (the form editor's sections); picking still
             * opens the form library */
            if (editing)
            {
                filmPanel.parameters.focusReplayTab();
            }
            else
            {
                this.list.openFormEditor(r.form, false, this.pickEdit::setForm);
            }
        });
        this.pickEdit.pick.tooltip(UIKeys.SCENE_REPLAYS_CONTEXT_PICK_FORM);
        this.pickEdit.edit.tooltip(UIKeys.SCENE_REPLAYS_CONTEXT_EDIT_FORM);
        this.enabled = new UIToggle(UIKeys.CAMERA_PANELS_ENABLED, (b) ->
        {
            this.edit((replay) -> replay.enabled.set(b.getValue()));
            filmPanel.getController().createEntities();
        });
        this.label = new UITextbox(1000, (s) -> this.edit((replay) -> replay.label.set(s)));
        this.label.textbox.setPlaceholder(UIKeys.FILM_REPLAY_LABEL);
        /* Animatable display properties: edits go through the UIFieldBinding
         * choke point (auto-key at the playhead when the property is animated),
         * and each field's right-click menu manages the property's track */
        this.nameTag = new UITextbox(1000, (s) -> this.edit((replay) -> UIFieldBinding.set(filmPanel, replay.nameTag, s)));
        this.nameTag.textbox.setPlaceholder(UIKeys.FILM_REPLAY_NAME_TAG);
        UIFieldBinding.replayMenu(this.nameTag, filmPanel, () -> this.replay == null ? null : this.replay.nameTag);
        this.shadow = new UIToggle(UIKeys.CAMERA_PANELS_ENABLED, (b) -> this.edit((replay) -> UIFieldBinding.set(filmPanel, replay.shadow, b.getValue())));
        UIFieldBinding.replayMenu(this.shadow, filmPanel, () -> this.replay == null ? null : this.replay.shadow);
        this.shadowSize = new UITrackpad((v) -> this.edit((replay) -> UIFieldBinding.set(filmPanel, replay.shadowSize, v.floatValue())));
        this.shadowSize.tooltip(UIKeys.FILM_REPLAY_SHADOW_SIZE);
        UIFieldBinding.replayMenu(this.shadowSize, filmPanel, () -> this.replay == null ? null : this.replay.shadowSize);
        this.shadowFollow = new UIToggle(UIKeys.FILM_REPLAY_SHADOW_FOLLOW, (b) -> this.edit((replay) -> replay.shadowFollow.set(b.getValue())));
        this.shadowFollow.tooltip(UIKeys.FILM_REPLAY_SHADOW_FOLLOW_TOOLTIP);
        this.shadowOffsetX = new UITrackpad((v) -> this.edit((replay) -> UIFieldBinding.edit(filmPanel, replay.shadowOffset, (value) -> value.x = v)));
        this.shadowOffsetX.tooltip(UIKeys.FILM_REPLAY_SHADOW_OFFSET);
        UIFieldBinding.replayMenu(this.shadowOffsetX, filmPanel, () -> this.replay == null ? null : this.replay.shadowOffset);
        this.shadowOffsetY = new UITrackpad((v) -> this.edit((replay) -> UIFieldBinding.edit(filmPanel, replay.shadowOffset, (value) -> value.y = v)));
        this.shadowOffsetY.tooltip(UIKeys.FILM_REPLAY_SHADOW_OFFSET);
        UIFieldBinding.replayMenu(this.shadowOffsetY, filmPanel, () -> this.replay == null ? null : this.replay.shadowOffset);
        this.shadowOffsetZ = new UITrackpad((v) -> this.edit((replay) -> UIFieldBinding.edit(filmPanel, replay.shadowOffset, (value) -> value.z = v)));
        this.shadowOffsetZ.tooltip(UIKeys.FILM_REPLAY_SHADOW_OFFSET);
        UIFieldBinding.replayMenu(this.shadowOffsetZ, filmPanel, () -> this.replay == null ? null : this.replay.shadowOffset);
        this.looping = new UITrackpad((v) -> this.edit((replay) -> replay.looping.set(v.intValue())));
        this.looping.limit(0).integer().tooltip(UIKeys.FILM_REPLAY_LOOPING_TOOLTIP);
        this.actor = new UIToggle(UIKeys.FILM_REPLAY_ACTOR, (b) -> this.edit((replay) -> replay.actor.set(b.getValue())));
        this.actor.tooltip(UIKeys.FILM_REPLAY_ACTOR_TOOLTIP);
        this.fp = new UIToggle(UIKeys.FILM_REPLAY_FP, (b) ->
        {
            if (filmPanel.getData() != null)
            {
                for (Replay replay : filmPanel.getData().replays.getList())
                {
                    if (replay.fp.get())
                    {
                        replay.fp.set(false);
                    }
                }
            }

            Replay first = this.list == null ? null : this.list.getSelectedReplayFirst();

            if (first != null)
            {
                first.fp.set(b.getValue());
            }
        });
        this.relative = new UIToggle(UIKeys.CAMERA_PANELS_RELATIVE, (b) -> this.edit((replay) -> replay.relative.set(b.getValue())));
        this.relative.tooltip(UIKeys.FILM_REPLAY_RELATIVE_TOOLTIP);
        this.relativeOffsetX = new UITrackpad((v) -> this.edit((replay) -> BaseValue.edit(replay.relativeOffset, (value) -> value.get().x = v)));
        this.relativeOffsetY = new UITrackpad((v) -> this.edit((replay) -> BaseValue.edit(replay.relativeOffset, (value) -> value.get().y = v)));
        this.relativeOffsetZ = new UITrackpad((v) -> this.edit((replay) -> BaseValue.edit(replay.relativeOffset, (value) -> value.get().z = v)));
        this.axesPreview = new UIToggle(UIKeys.FILM_REPLAY_AXES_PREVIEW, (b) -> this.edit((replay) -> replay.axesPreview.set(b.getValue())));
        this.pickAxesPreviewBone = new UIButton(UIKeys.FILM_REPLAY_PICK_AXES_PREVIEW, (b) ->
        {
            Replay replay = filmPanel.replayEditor.getReplay();

            if (replay != null && filmPanel.getData() != null)
            {
                UIAnchorKeyframeFactory.displayAttachments(filmPanel, filmPanel.getData().replays.getList().indexOf(replay), replay.axesPreviewBone.get(), (s) ->
                {
                    this.edit((r) -> r.axesPreviewBone.set(s));
                });
            }
        });

        this.entityProperties = new UIReplayEntityProperties(filmPanel);
        this.formEditor = new UIFilmFormEditor(filmPanel);

        UISection shadowSection = new UISection(UIKeys.FILM_REPLAY_SHADOW);

        shadowSection.fields.add(
            this.shadow, this.shadowSize,
            this.shadowFollow, UI.row(this.shadowOffsetX, this.shadowOffsetY, this.shadowOffsetZ)
        );

        UISection other = new UISection(UIKeys.FILM_REPLAY_SECTION_OTHER);

        other.fields.add(
            this.looping, this.actor, this.fp,
            this.relative, UI.row(this.relativeOffsetX, this.relativeOffsetY, this.relativeOffsetZ),
            this.axesPreview, this.pickAxesPreviewBone
        );

        shadowSection.setExpanded(false);
        other.setExpanded(false);

        this.properties = UI.scrollView(UIConstants.MARGIN, UIConstants.SCROLL_PADDING,
            this.pickEdit, this.enabled, this.label, this.nameTag,
            this.entityProperties,
            shadowSection,
            other,
            this.formEditor
        );
        this.properties.full(this);

        this.add(this.properties);
        this.fill(null);
    }

    public void attachReplayList(UIReplayList list)
    {
        this.list = list;
    }

    public Consumer<Form> getFormConsumer()
    {
        return this.pickEdit::setForm;
    }

    private void edit(Consumer<Replay> consumer)
    {
        if (consumer != null && this.list != null)
        {
            for (Replay replay : this.list.getSelectedReplays())
            {
                consumer.accept(replay);
            }
        }
    }

    /** Fill every field for the given replay (reconciliation rebuild, not a push API). */
    private void fill(Replay replay)
    {
        this.replay = replay;
        this.properties.setVisible(replay != null);
        this.entityProperties.setReplay(replay);

        if (replay != null)
        {
            this.pickEdit.setForm(replay.form.get());
            this.enabled.setValue(replay.enabled.get());
            this.label.setText(replay.label.get());
            this.nameTag.setText(replay.nameTag.get());
            this.shadow.setValue(replay.shadow.get());
            this.shadowSize.setValue(replay.shadowSize.get());
            this.shadowFollow.setValue(replay.shadowFollow.get());
            this.shadowOffsetX.setValue(replay.shadowOffset.get().x);
            this.shadowOffsetY.setValue(replay.shadowOffset.get().y);
            this.shadowOffsetZ.setValue(replay.shadowOffset.get().z);
            this.looping.setValue(replay.looping.get());
            this.actor.setValue(replay.actor.get());
            this.fp.setValue(replay.fp.get());
            this.relative.setValue(replay.relative.get());
            this.relativeOffsetX.setValue(replay.relativeOffset.get().x);
            this.relativeOffsetY.setValue(replay.relativeOffset.get().y);
            this.relativeOffsetZ.setValue(replay.relativeOffset.get().z);
            this.axesPreview.setValue(replay.axesPreview.get());
        }
    }

    /**
     * Re-read the animatable display fields from their properties (the
     * evaluated value at the playhead for animated ones). Fields being
     * interacted with are skipped so the refresh doesn't fight the user.
     */
    private void refreshDisplayFields()
    {
        int cursor = this.filmPanel.getCursor();

        if (!this.nameTag.textbox.isFocused())
        {
            this.nameTag.setText(this.replay.nameTag.evaluateAt(cursor));
        }

        this.shadow.setValue(this.replay.shadow.evaluateAt(cursor));

        if (!this.shadowSize.isDragging() && !this.shadowSize.textbox.isFocused())
        {
            this.shadowSize.setValue(this.replay.shadowSize.evaluateAt(cursor));
        }

        Point offset = this.replay.shadowOffset.evaluateAt(cursor);

        if (!this.shadowOffsetX.isDragging() && !this.shadowOffsetX.textbox.isFocused())
        {
            this.shadowOffsetX.setValue(offset.x);
        }

        if (!this.shadowOffsetY.isDragging() && !this.shadowOffsetY.textbox.isFocused())
        {
            this.shadowOffsetY.setValue(offset.y);
        }

        if (!this.shadowOffsetZ.isDragging() && !this.shadowOffsetZ.textbox.isFocused())
        {
            this.shadowOffsetZ.setValue(offset.z);
        }
    }

    @Override
    public void render(UIContext context)
    {
        /* Reconcile against the editor state (see FilmEditorContext). The form
         * instance and the tracks revision are part of the key so undo/redo and
         * recording (which swap the form / bump the revision) refill the fields
         * for the SAME replay too. */
        FilmEditorContext state = this.filmPanel.getEditorState();
        Replay replay = state.getReplay();
        Form form = state.getForm();
        int tracks = state.tracksRevision();

        if (replay != this.replay || form != this.builtForm || tracks != this.builtTracksRevision)
        {
            this.builtForm = form;
            this.builtTracksRevision = tracks;
            this.fill(replay);
        }

        /* Keep the animatable display fields in sync every frame — not only the
         * playhead moves them, edits from other panels change them too (fields being
         * interacted with are skipped) */
        if (this.replay != null)
        {
            this.refreshDisplayFields();
        }

        super.render(context);
    }
}
