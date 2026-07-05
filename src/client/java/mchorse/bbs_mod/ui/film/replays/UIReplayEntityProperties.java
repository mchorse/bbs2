package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayProperties;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.mc.ValueItemStack;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.FilmEditorContext;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.forms.editors.panels.widgets.UIItemStack;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;

/**
 * The replay's entity property cluster, surfaced as its own tab of the unified
 * parameters panel: every property of {@link ReplayProperties} as a plain static
 * field, grouped into collapsible sections. Fields display the evaluated value at
 * the playhead (they keep themselves fresh through {@link UIFieldBinding#sync});
 * edits go through the {@link UIFieldBinding} choke point (auto-key when the
 * property is animated, static set otherwise), and every field's right-click menu
 * attaches/removes the property's keyframe track.
 *
 * <p>Standing on its own tab, it reconciles itself against {@link FilmEditorContext}
 * (rebuilding on replay switch or track change), rather than being driven by the
 * replay properties panel.</p>
 */
public class UIReplayEntityProperties extends UIElement
{
    private final UIFilmPanel filmPanel;

    public UIElement properties;

    private Replay replay;
    private int builtTracksRevision = -1;

    public UIReplayEntityProperties(UIFilmPanel filmPanel)
    {
        this.filmPanel = filmPanel;

        this.properties = UI.scrollView(UIConstants.MARGIN, UIConstants.SCROLL_PADDING);
        this.properties.full(this);

        this.add(this.properties);
    }

    /** Rebuild the section list for the given replay (reconciliation, not a push API). */
    private void fill(Replay replay)
    {
        this.replay = replay;

        this.properties.removeAll();
        this.properties.setVisible(replay != null);

        if (replay == null)
        {
            return;
        }

        ReplayProperties props = replay.props;

        UISection position = new UISection(UIKeys.FILM_REPLAY_PROPS_POSITION);
        UISection velocity = new UISection(UIKeys.FILM_REPLAY_PROPS_VELOCITY);
        UISection rotation = new UISection(UIKeys.FILM_REPLAY_PROPS_ROTATION);
        UISection state = new UISection(UIKeys.FILM_REPLAY_PROPS_STATE);
        UISection input = new UISection(UIKeys.FILM_REPLAY_PROPS_INPUT);
        UISection equipment = new UISection(UIKeys.FILM_REPLAY_PROPS_EQUIPMENT);

        position.fields.add(UI.row(this.trackpad(props.x), this.trackpad(props.y), this.trackpad(props.z)));
        velocity.fields.add(
            UI.row(this.trackpad(props.vX), this.trackpad(props.vY), this.trackpad(props.vZ)),
            this.trackpad(props.fall)
        );
        rotation.fields.add(
            UI.row(this.trackpad(props.yaw), this.trackpad(props.pitch)),
            UI.row(this.trackpad(props.headYaw), this.trackpad(props.bodyYaw))
        );
        state.fields.add(
            this.toggle(UIKeys.FILM_REPLAY_PROPS_SNEAKING, props.sneaking),
            this.toggle(UIKeys.FILM_REPLAY_PROPS_SPRINTING, props.sprinting),
            this.toggle(UIKeys.FILM_REPLAY_PROPS_GROUNDED, props.grounded),
            this.trackpad(props.damage)
        );
        input.fields.add(
            UI.row(this.trackpad(props.stickLeftX), this.trackpad(props.stickLeftY)),
            UI.row(this.trackpad(props.stickRightX), this.trackpad(props.stickRightY)),
            UI.row(this.trackpad(props.triggerLeft), this.trackpad(props.triggerRight)),
            UI.row(this.trackpad(props.extra1X), this.trackpad(props.extra1Y)),
            UI.row(this.trackpad(props.extra2X), this.trackpad(props.extra2Y))
        );
        equipment.fields.add(
            UI.row(this.item(props.mainHand), this.item(props.offHand)),
            UI.row(this.item(props.armorHead), this.item(props.armorChest)),
            UI.row(this.item(props.armorLegs), this.item(props.armorFeet)),
            this.slot(props.selectedSlot)
        );

        UISection[] sections = {position, rotation, velocity, state, input, equipment};
        String[] ids = {"position", "velocity", "rotation", "state", "input", "equipment"};

        for (int i = 0; i < sections.length; i++)
        {
            /* Collapsed by default, but the user's choice survives replay switches */
            sections[i].setExpanded(false);
            sections[i].rememberAs("replay_props_" + ids[i]);
            this.properties.add(sections[i]);
        }

        position.setExpanded(true);
        rotation.setExpanded(true);
        this.properties.resize();
    }

    @Override
    public void render(UIContext context)
    {
        /* Reconcile against the editor state, like the replay properties panel: the
         * replay instance and the tracks revision key the rebuild (recording/undo swap
         * the form and bump the revision). Field values follow the playhead through
         * UIFieldBinding.sync, so they need no refresh here. */
        FilmEditorContext state = this.filmPanel.getEditorState();
        Replay replay = state.getReplay();
        int tracks = state.tracksRevision();

        if (replay != this.replay || tracks != this.builtTracksRevision)
        {
            this.builtTracksRevision = tracks;
            this.fill(replay);
        }

        super.render(context);
    }

    private UITrackpad trackpad(ValueDouble property)
    {
        UITrackpad trackpad = new UITrackpad((v) -> UIFieldBinding.set(this.filmPanel, property, v));

        trackpad.tooltip(IKey.constant(property.getId()));
        UIFieldBinding.replayMenu(trackpad, this.filmPanel, property);
        UIFieldBinding.sync(trackpad, this.filmPanel, property);

        return trackpad;
    }

    private UIToggle toggle(IKey label, ValueDouble property)
    {
        UIToggle toggle = new UIToggle(label, (b) -> UIFieldBinding.set(this.filmPanel, property, b.getValue() ? 1D : 0D));

        UIFieldBinding.replayMenu(toggle, this.filmPanel, property);
        UIFieldBinding.sync(toggle, this.filmPanel, () -> false, () -> property, (value) -> toggle.setValue(value != 0D));

        return toggle;
    }

    private UITrackpad slot(ValueInt property)
    {
        UITrackpad trackpad = new UITrackpad((v) -> UIFieldBinding.set(this.filmPanel, property, v.intValue()));

        trackpad.integer().limit(0, 8);
        trackpad.tooltip(IKey.constant(property.getId()));
        UIFieldBinding.replayMenu(trackpad, this.filmPanel, property);
        UIFieldBinding.sync(trackpad, this.filmPanel, property);

        return trackpad;
    }

    private UIItemStack item(ValueItemStack property)
    {
        UIItemStack item = new UIItemStack((stack) -> UIFieldBinding.set(this.filmPanel, property, stack));

        item.tooltip(IKey.constant(property.getId()));
        UIFieldBinding.replayMenu(item, this.filmPanel, property);
        UIFieldBinding.sync(item, this.filmPanel, () -> false, () -> property, item::setStack);

        return item;
    }
}
