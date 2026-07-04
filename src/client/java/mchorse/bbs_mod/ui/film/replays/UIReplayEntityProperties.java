package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayProperties;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.mc.ValueItemStack;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.ui.UIKeys;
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

import java.util.ArrayList;
import java.util.List;

/**
 * The replay's entity property cluster: every property of
 * {@link ReplayProperties} as a plain static field, grouped into collapsible
 * sections. Fields display the evaluated value at the playhead; edits go
 * through the {@link UIFieldBinding} choke point (auto-key when the property
 * is animated, static set otherwise), and every field's right-click menu
 * attaches/removes the property's keyframe track.
 */
public class UIReplayEntityProperties extends UIElement
{
    private final UIFilmPanel filmPanel;
    private final List<Runnable> refreshers = new ArrayList<>();

    private Replay replay;

    public UIReplayEntityProperties(UIFilmPanel filmPanel)
    {
        this.filmPanel = filmPanel;

        /* vertical() makes the column report its summed height — without it the
         * resizer yields 0 and the whole block collapses inside the scroll view */
        this.column(UIConstants.MARGIN).vertical().stretch();
    }

    public void setReplay(Replay replay)
    {
        this.replay = replay;

        this.removeAll();
        this.refreshers.clear();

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

        UISection[] sections = {position, velocity, rotation, state, input, equipment};
        String[] ids = {"position", "velocity", "rotation", "state", "input", "equipment"};

        for (int i = 0; i < sections.length; i++)
        {
            /* Collapsed by default, but the user's choice survives replay switches */
            sections[i].setExpanded(false);
            sections[i].rememberAs("replay_props_" + ids[i]);
            this.add(sections[i]);
        }

        this.refresh();

        /* The replay properties panel lives as a tab of the unified properties panel,
         * so it may be detached (tab not registered/active) while the replay is set —
         * there's no container to resize then, the tab host lays it out on activation */
        UIElement container = this.getParentContainer();

        if (container != null)
        {
            container.resize();
        }
    }

    /**
     * Re-read every field from its property (the evaluated value at the
     * playhead for animated ones). Fields being interacted with are skipped so
     * the refresh doesn't fight the user's input.
     */
    public void refresh()
    {
        for (Runnable refresher : this.refreshers)
        {
            refresher.run();
        }
    }

    private UITrackpad trackpad(ValueDouble property)
    {
        UITrackpad trackpad = new UITrackpad((v) -> UIFieldBinding.set(this.filmPanel, property, v));

        trackpad.tooltip(IKey.constant(property.getId()));
        UIFieldBinding.replayMenu(trackpad, this.filmPanel, property);

        this.refreshers.add(() ->
        {
            if (!trackpad.isDragging() && !trackpad.textbox.isFocused())
            {
                trackpad.setValue(property.evaluateAt(this.filmPanel.getCursor()));
            }
        });

        return trackpad;
    }

    private UIToggle toggle(IKey label, ValueDouble property)
    {
        UIToggle toggle = new UIToggle(label, (b) -> UIFieldBinding.set(this.filmPanel, property, b.getValue() ? 1D : 0D));

        UIFieldBinding.replayMenu(toggle, this.filmPanel, property);

        this.refreshers.add(() -> toggle.setValue(property.evaluateAt(this.filmPanel.getCursor()) != 0D));

        return toggle;
    }

    private UITrackpad slot(ValueInt property)
    {
        UITrackpad trackpad = new UITrackpad((v) -> UIFieldBinding.set(this.filmPanel, property, v.intValue()));

        trackpad.integer().limit(0, 8);
        trackpad.tooltip(IKey.constant(property.getId()));
        UIFieldBinding.replayMenu(trackpad, this.filmPanel, property);

        this.refreshers.add(() ->
        {
            if (!trackpad.isDragging() && !trackpad.textbox.isFocused())
            {
                trackpad.setValue(property.evaluateAt(this.filmPanel.getCursor()));
            }
        });

        return trackpad;
    }

    private UIItemStack item(ValueItemStack property)
    {
        UIItemStack item = new UIItemStack((stack) -> UIFieldBinding.set(this.filmPanel, property, stack));

        item.tooltip(IKey.constant(property.getId()));
        UIFieldBinding.replayMenu(item, this.filmPanel, property);

        this.refreshers.add(() -> item.setStack(property.evaluateAt(this.filmPanel.getCursor())));

        return item;
    }

    @Override
    public void render(UIContext context)
    {
        /* Keep the displayed values in sync every frame — not only the playhead moves
         * them, gizmo/viewport drags edit the properties without touching the cursor
         * (fields being interacted with are skipped by their refreshers) */
        if (this.replay != null)
        {
            this.refresh();
        }

        super.render(context);
    }
}
