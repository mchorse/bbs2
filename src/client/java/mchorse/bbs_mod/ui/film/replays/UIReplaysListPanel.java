package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.FilmEditorContext;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.forms.UINestedEdit;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.utils.UIConstants;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

public class UIReplaysListPanel extends UIElement
{
    /** Plain wrapper the dock layout can reset the flex of, see UIDockLayout. */
    public final UIElement content = new UIElement();

    public final UIReplayList replays;
    public final UISection options;
    public UINestedEdit pickEdit;
    public UIToggle enabled;
    public UITextbox label;
    public UITextbox nameTag;
    public UIToggle actor;

    private final UIFilmPanel filmPanel;
    private Replay replay;
    private Form builtForm;
    private int builtTracksRevision = -1;

    public UIReplaysListPanel(UIFilmPanel panel, Consumer<List<Replay>> callback)
    {
        this.filmPanel = panel;
        this.replays = new UIReplayList(callback, (form) -> this.pickEdit.setForm(form), panel);
        this.replays.expand();

        this.pickEdit = new UINestedEdit((editing) ->
        {
            Replay r = this.replays.getSelectedReplayFirst();

            if (r == null)
            {
                return;
            }

            this.replays.openFormEditor(r.form, editing, this.pickEdit::setForm);
        });
        this.pickEdit.pick.tooltip(UIKeys.SCENE_REPLAYS_CONTEXT_PICK_FORM);
        this.pickEdit.edit.tooltip(UIKeys.SCENE_REPLAYS_CONTEXT_EDIT_FORM);
        this.enabled = new UIToggle(UIKeys.CAMERA_PANELS_ENABLED, (b) ->
        {
            this.edit((replay) -> replay.enabled.set(b.getValue()));
            panel.getController().createEntities();
        });
        this.label = new UITextbox(1000, (s) -> this.edit((replay) -> replay.label.set(s)));
        this.label.textbox.setPlaceholder(UIKeys.FILM_REPLAY_LABEL);
        this.nameTag = new UITextbox(1000, null);
        this.nameTag.textbox.setPlaceholder(UIKeys.FILM_REPLAY_NAME_TAG);
        this.nameTag.bind(new ReplayPropertyBinding<>(panel, () -> this.replay, this::edit, (replay) -> replay.nameTag, Function.identity(), Function.identity()));
        UIFieldBinding.replayDecorate(this.nameTag, panel, () -> this.replay == null ? null : this.replay.nameTag);
        this.actor = new UIToggle(UIKeys.FILM_REPLAY_ACTOR, (b) -> this.edit((replay) -> replay.actor.set(b.getValue())));
        this.actor.tooltip(UIKeys.FILM_REPLAY_ACTOR_TOOLTIP);

        this.options = new UISection(UIKeys.FILM_REPLAYS_SECTION_OPTIONS);
        this.options.fields.add(this.pickEdit, this.enabled, this.label, this.nameTag, this.actor);
        this.options.rememberAs("replay_list_options");

        UIElement padded = new UIElement();

        padded.column(0).vertical().stretch().padding(UIConstants.SCROLL_PADDING);
        padded.add(this.options);

        this.content.full(this);
        this.content.column(0).vertical().stretch();
        this.content.add(this.replays, padded);
        this.add(this.content);
        this.fill(null);
    }

    private void edit(Consumer<Replay> consumer)
    {
        if (consumer == null)
        {
            return;
        }

        for (Replay replay : this.replays.getSelectedReplays())
        {
            consumer.accept(replay);
        }
    }

    private void fill(Replay replay)
    {
        this.replay = replay;
        this.options.setVisible(replay != null);

        if (replay != null)
        {
            this.pickEdit.setForm(replay.form.get());
            this.enabled.setValue(replay.enabled.get());
            this.label.setText(replay.label.get());
            this.actor.setValue(replay.actor.get());
        }

        this.content.resize();
    }

    @Override
    public void render(UIContext context)
    {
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

        super.render(context);
    }
}
