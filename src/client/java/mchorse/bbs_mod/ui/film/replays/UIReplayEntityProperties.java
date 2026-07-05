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

        UISection equipment = new UISection(UIKeys.FILM_REPLAY_PROPS_EQUIPMENT).tooltip(UIKeys.FILM_REPLAY_PROPS_EQUIPMENT_TOOLTIP);
        UISection position = new UISection(UIKeys.FILM_REPLAY_PROPS_POSITION).tooltip(UIKeys.FILM_REPLAY_PROPS_POSITION_TOOLTIP);
        UISection rotation = new UISection(UIKeys.FILM_REPLAY_PROPS_ROTATION).tooltip(UIKeys.FILM_REPLAY_PROPS_ROTATION_TOOLTIP);
        UISection velocity = new UISection(UIKeys.FILM_REPLAY_PROPS_VELOCITY).tooltip(UIKeys.FILM_REPLAY_PROPS_VELOCITY_TOOLTIP);
        UISection state = new UISection(UIKeys.FILM_REPLAY_PROPS_STATE).tooltip(UIKeys.FILM_REPLAY_PROPS_STATE_TOOLTIP);
        UISection input = new UISection(UIKeys.FILM_REPLAY_PROPS_INPUT).tooltip(UIKeys.FILM_REPLAY_PROPS_INPUT_TOOLTIP);

        equipment.fields.add(
            UI.row(this.item(props.mainHand, UIKeys.FILM_REPLAY_PROPS_MAIN_HAND), this.item(props.offHand, UIKeys.FILM_REPLAY_PROPS_OFF_HAND)),
            UI.row(this.item(props.armorHead, UIKeys.FILM_REPLAY_PROPS_ARMOR_HEAD), this.item(props.armorChest, UIKeys.FILM_REPLAY_PROPS_ARMOR_CHEST)),
            UI.row(this.item(props.armorLegs, UIKeys.FILM_REPLAY_PROPS_ARMOR_LEGS), this.item(props.armorFeet, UIKeys.FILM_REPLAY_PROPS_ARMOR_FEET)),
            this.slot(props.selectedSlot, UIKeys.FILM_REPLAY_PROPS_SELECTED_SLOT)
        );
        position.fields.add(UI.row(this.trackpad(props.x, UIKeys.FILM_REPLAY_PROPS_POS_X), this.trackpad(props.y, UIKeys.FILM_REPLAY_PROPS_POS_Y), this.trackpad(props.z, UIKeys.FILM_REPLAY_PROPS_POS_Z)));
        rotation.fields.add(
            UI.row(this.trackpad(props.yaw, UIKeys.FILM_REPLAY_PROPS_YAW), this.trackpad(props.pitch, UIKeys.FILM_REPLAY_PROPS_PITCH)),
            UI.row(this.trackpad(props.headYaw, UIKeys.FILM_REPLAY_PROPS_HEAD_YAW), this.trackpad(props.bodyYaw, UIKeys.FILM_REPLAY_PROPS_BODY_YAW))
        );
        velocity.fields.add(
            UI.row(this.trackpad(props.vX, UIKeys.FILM_REPLAY_PROPS_VEL_X), this.trackpad(props.vY, UIKeys.FILM_REPLAY_PROPS_VEL_Y), this.trackpad(props.vZ, UIKeys.FILM_REPLAY_PROPS_VEL_Z)),
            this.trackpad(props.fall, UIKeys.FILM_REPLAY_PROPS_FALL)
        );
        state.fields.add(
            this.toggle(UIKeys.FILM_REPLAY_PROPS_SNEAKING, props.sneaking),
            this.toggle(UIKeys.FILM_REPLAY_PROPS_SPRINTING, props.sprinting),
            this.toggle(UIKeys.FILM_REPLAY_PROPS_GROUNDED, props.grounded),
            this.trackpad(props.damage, UIKeys.FILM_REPLAY_PROPS_DAMAGE)
        );
        input.fields.add(
            UI.row(this.trackpad(props.stickLeftX, UIKeys.FILM_REPLAY_PROPS_STICK_LEFT_X), this.trackpad(props.stickLeftY, UIKeys.FILM_REPLAY_PROPS_STICK_LEFT_Y)),
            UI.row(this.trackpad(props.stickRightX, UIKeys.FILM_REPLAY_PROPS_STICK_RIGHT_X), this.trackpad(props.stickRightY, UIKeys.FILM_REPLAY_PROPS_STICK_RIGHT_Y)),
            UI.row(this.trackpad(props.triggerLeft, UIKeys.FILM_REPLAY_PROPS_TRIGGER_LEFT), this.trackpad(props.triggerRight, UIKeys.FILM_REPLAY_PROPS_TRIGGER_RIGHT)),
            UI.row(this.trackpad(props.extra1X, UIKeys.FILM_REPLAY_PROPS_EXTRA1_X), this.trackpad(props.extra1Y, UIKeys.FILM_REPLAY_PROPS_EXTRA1_Y)),
            UI.row(this.trackpad(props.extra2X, UIKeys.FILM_REPLAY_PROPS_EXTRA2_X), this.trackpad(props.extra2Y, UIKeys.FILM_REPLAY_PROPS_EXTRA2_Y))
        );

        /* Equipment first (user-requested), then movement/rotation/velocity/state/input */
        UISection[] sections = {equipment, position, rotation, velocity, state, input};
        String[] ids = {"equipment", "position", "rotation", "velocity", "state", "input"};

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

    private UITrackpad trackpad(ValueDouble property, IKey label)
    {
        UITrackpad trackpad = new UITrackpad((v) -> UIFieldBinding.set(this.filmPanel, property, v));

        trackpad.tooltip(label);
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

    private UITrackpad slot(ValueInt property, IKey label)
    {
        UITrackpad trackpad = new UITrackpad((v) -> UIFieldBinding.set(this.filmPanel, property, v.intValue()));

        trackpad.integer().limit(0, 8);
        trackpad.tooltip(label);
        UIFieldBinding.replayMenu(trackpad, this.filmPanel, property);
        UIFieldBinding.sync(trackpad, this.filmPanel, property);

        return trackpad;
    }

    private UIItemStack item(ValueItemStack property, IKey label)
    {
        UIItemStack item = new UIItemStack((stack) -> UIFieldBinding.set(this.filmPanel, property, stack));

        item.tooltip(label);
        UIFieldBinding.replayMenu(item, this.filmPanel, property);
        UIFieldBinding.sync(item, this.filmPanel, () -> false, () -> property, item::setStack);

        return item;
    }
}
