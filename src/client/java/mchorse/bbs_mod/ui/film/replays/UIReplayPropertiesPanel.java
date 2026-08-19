package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.FilmEditorContext;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.AnchorPickers;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;

import java.util.function.Consumer;
import java.util.function.Function;

public class UIReplayPropertiesPanel extends UIElement
{
    private final UIFilmPanel filmPanel;

    public UIElement properties;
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

    private UIReplayList list;
    private Replay replay;
    /* Reconciliation key parts alongside the replay itself */
    private Form builtForm;
    private int builtTracksRevision = -1;

    public UIReplayPropertiesPanel(UIFilmPanel filmPanel)
    {
        this.filmPanel = filmPanel;

        this.shadow = new UIToggle(UIKeys.CAMERA_PANELS_ENABLED, null);
        this.shadow.bind(new ReplayPropertyBinding<>(filmPanel, () -> this.replay, this::edit, (replay) -> replay.shadow, Function.identity(), Function.identity()));
        this.decorate(this.shadow, (replay) -> replay.shadow);
        this.shadowSize = new UITrackpad();
        this.shadowSize.tooltip(UIKeys.FILM_REPLAY_SHADOW_SIZE);
        this.shadowSize.bind(new ReplayPropertyBinding<>(filmPanel, () -> this.replay, this::edit, (replay) -> replay.shadowSize, Float::doubleValue, Double::floatValue));
        this.decorate(this.shadowSize, (replay) -> replay.shadowSize);
        this.shadowFollow = new UIToggle(UIKeys.FILM_REPLAY_SHADOW_FOLLOW, (b) -> this.edit((replay) -> replay.shadowFollow.set(b.getValue())));
        this.shadowFollow.tooltip(UIKeys.FILM_REPLAY_SHADOW_FOLLOW_TOOLTIP);
        this.shadowOffsetX = this.offsetField((replay) -> replay.shadowOffset.x);
        this.shadowOffsetY = this.offsetField((replay) -> replay.shadowOffset.y);
        this.shadowOffsetZ = this.offsetField((replay) -> replay.shadowOffset.z);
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
        this.relativeOffsetX = new UITrackpad((v) -> this.edit((replay) -> replay.relativeOffset.x.set(v)));
        this.relativeOffsetY = new UITrackpad((v) -> this.edit((replay) -> replay.relativeOffset.y.set(v)));
        this.relativeOffsetZ = new UITrackpad((v) -> this.edit((replay) -> replay.relativeOffset.z.set(v)));
        this.axesPreview = new UIToggle(UIKeys.FILM_REPLAY_AXES_PREVIEW, (b) -> this.edit((replay) -> replay.axesPreview.set(b.getValue())));
        this.pickAxesPreviewBone = new UIButton(UIKeys.FILM_REPLAY_PICK_AXES_PREVIEW, (b) ->
        {
            Replay replay = filmPanel.replayEditor.getReplay();

            if (replay != null && filmPanel.getData() != null)
            {
                AnchorPickers.displayAttachments(filmPanel, filmPanel.getData().replays.getList().indexOf(replay), replay.axesPreviewBone.get(), (s) ->
                {
                    this.edit((r) -> r.axesPreviewBone.set(s));
                });
            }
        });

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
        shadowSection.rememberAs("replay_properties_shadow");
        other.rememberAs("replay_properties_other");

        this.properties = UI.scrollView(UIConstants.MARGIN, UIConstants.SCROLL_PADDING,
            shadowSection,
            other
        );
        this.properties.full(this);

        this.add(this.properties);
        this.fill(null);
    }

    public void attachReplayList(UIReplayList list)
    {
        this.list = list;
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

    private UITrackpad offsetField(Function<Replay, BaseKeyframeFactoryValue<Double>> property)
    {
        UITrackpad field = new UITrackpad();

        field.tooltip(UIKeys.FILM_REPLAY_SHADOW_OFFSET);
        field.bind(new ReplayPropertyBinding<>(this.filmPanel, () -> this.replay, this::edit, property, Function.identity(), Function.identity()));

        return this.decorate(field, property::apply);
    }

    private <E extends UIElement> E decorate(E field, Function<Replay, BaseKeyframeFactoryValue<?>> property)
    {
        return UIFieldBinding.replayDecorate(field, this.filmPanel, () -> this.replay == null ? null : property.apply(this.replay));
    }

    private void fill(Replay replay)
    {
        this.replay = replay;
        this.properties.setVisible(replay != null);

        if (replay != null)
        {
            this.shadowFollow.setValue(replay.shadowFollow.get());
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

    @Override
    public void render(UIContext context)
    {
        /* Reconcile against the editor state (see FilmEditorContext). The form
         * instance and the tracks revision are part of the key so undo/redo and
         * recording (which swap the form / bump the revision) refill the fields
         * for the SAME replay too. The bound fields keep themselves fresh and
         * need no refresh here. */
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
