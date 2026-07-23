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
import mchorse.bbs_mod.ui.film.utils.FilmBindings;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.forms.editors.panels.widgets.UIItemStack;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.GizmoDrag;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.pose.Transform;

/**
 * The replay's entity property cluster, surfaced as its own tab of the unified
 * parameters panel: every property of {@link ReplayProperties} as a plain static
 * field, grouped into collapsible sections. Fields are bound ({@link FilmBindings}):
 * they display the evaluated value at the playhead, edits go through the auto-key
 * choke point (keyframe when animated, static set otherwise), and every field's
 * right-click menu attaches/removes the property's keyframe track. The item stack
 * fields stay on the legacy sync path until UIItemStack grows a bind().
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

    /**
     * Off-screen transform driving the viewport gizmo for the replay's own placement
     * (position + yaw). It's world-aligned: its {@code translate} maps 1:1 to the replay's
     * world {@code x/y/z} and its {@code rotate.y} to the replay yaw. It carries no visible
     * UI — it only needs to render (so the drag ticks; {@code noCulling} keeps it live
     * off-screen) and to route edits through {@link UIFieldBinding} so they auto-key like
     * the numeric fields. Only present while the Entity tab is up, so the gizmo is too.
     */
    private final UIPropTransform gizmoTransform;
    private final Transform gizmoTransformData = new Transform();

    /* Snapshot at the start of a rotate drag: the three yaws turn together by the same
     * delta, so they're captured here and offset from in the write-back. */
    private double dragYaw;
    private double dragHeadYaw;
    private double dragBodyYaw;
    private float dragRotateY;

    public UIReplayEntityProperties(UIFilmPanel filmPanel)
    {
        this.filmPanel = filmPanel;

        this.properties = UI.scrollView(UIConstants.MARGIN, UIConstants.SCROLL_PADDING);
        this.properties.full(this);

        this.gizmoTransform = new UIPropTransform();
        this.gizmoTransform.setTransform(this.gizmoTransformData);
        this.gizmoTransform.callbacks(() -> {}, this::writeGizmoToProps);
        this.gizmoTransform.editStart(this::snapshotGizmoDragStart);
        /* G/R/S keybinds, gated on the entity gizmo being active so they don't fire on any
         * other tab (only this transform is in the tree while the Entity tab is up). Same
         * world-aligned drag as the handle picks; R then Y constrains to a clean yaw turn. */
        this.gizmoTransform.enableHotkeys(() -> this.filmPanel.getController().isEntityGizmo());
        this.gizmoTransform.hotkeyDrag(() -> GizmoDrag.fromRenderedGizmo(this.filmPanel.getCamera(), this.filmPanel.preview.getViewport()));
        /* Parked off-screen: it must render (drag ticking) but never be seen or clicked. */
        this.gizmoTransform.relative(this).x(-10000).y(0).wh(100, 80);

        this.add(this.properties, this.gizmoTransform);
    }

    /** The gizmo transform the film viewport drives while the Entity tab is active. */
    public UIPropTransform getGizmoTransform()
    {
        return this.gizmoTransform;
    }

    /**
     * Keep the gizmo transform's position in sync with the replay's evaluated
     * position at the playhead while it isn't being dragged, so a drag starts from
     * the current place and the translate write-back maps straight to {@code x/y/z}.
     * The rotation is left alone (the yaw write-back uses a pure per-drag delta).
     */
    private void syncGizmoFromProps()
    {
        if (this.replay == null || this.gizmoTransform.isEditing())
        {
            return;
        }

        int tick = this.filmPanel.getCursor();
        ReplayProperties props = this.replay.props;

        this.gizmoTransformData.translate.set(
            props.x.evaluateAt(tick).floatValue(),
            props.y.evaluateAt(tick).floatValue(),
            props.z.evaluateAt(tick).floatValue()
        );
    }

    private void snapshotGizmoDragStart()
    {
        if (this.replay == null)
        {
            return;
        }

        int tick = this.filmPanel.getCursor();
        ReplayProperties props = this.replay.props;

        this.dragYaw = props.yaw.evaluateAt(tick);
        this.dragHeadYaw = props.headYaw.evaluateAt(tick);
        this.dragBodyYaw = props.bodyYaw.evaluateAt(tick);
        this.dragRotateY = this.gizmoTransformData.rotate.y;
    }

    /**
     * Push a gizmo edit back onto the replay properties, through {@link UIFieldBinding}
     * so it auto-keys at the playhead exactly like the numeric fields (and merges into
     * one undo step across the drag). Only the properties the active gizmo operation
     * touches are written: a translate drag never keyframes rotation, and vice versa.
     */
    private void writeGizmoToProps()
    {
        if (this.replay == null)
        {
            return;
        }

        ReplayProperties props = this.replay.props;
        Transform t = this.gizmoTransformData;

        if (this.gizmoTransform.getMode() == 0)
        {
            /* Translate: world-aligned, so the transform's translate IS the world position */
            UIFieldBinding.set(this.filmPanel, props.x, (double) t.translate.x);
            UIFieldBinding.set(this.filmPanel, props.y, (double) t.translate.y);
            UIFieldBinding.set(this.filmPanel, props.z, (double) t.translate.z);
        }
        else if (this.gizmoTransform.getMode() == 2)
        {
            /* Rotate: turn all three yaws by the ring's world-Y delta. The rendered model
             * faces rotateY(-bodyYaw), so a +Y gizmo turn is a negative yaw delta (flip
             * this sign if the model turns opposite to the ring). */
            double deltaDeg = -MathUtils.toDeg(t.rotate.y - this.dragRotateY);

            UIFieldBinding.set(this.filmPanel, props.yaw, this.dragYaw + deltaDeg);
            UIFieldBinding.set(this.filmPanel, props.headYaw, this.dragHeadYaw + deltaDeg);
            UIFieldBinding.set(this.filmPanel, props.bodyYaw, this.dragBodyYaw + deltaDeg);
        }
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

        this.syncGizmoFromProps();

        super.render(context);
    }

    /* The fields are rebuilt per replay (see fill), so direct property
     * references are safe — no supplier resolution needed. */

    private UITrackpad trackpad(ValueDouble property, IKey label)
    {
        UITrackpad trackpad = new UITrackpad();

        trackpad.tooltip(label);
        trackpad.bind(FilmBindings.value(this.filmPanel, property));

        return UIFieldBinding.replayDecorate(trackpad, this.filmPanel, () -> property);
    }

    private UIToggle toggle(IKey label, ValueDouble property)
    {
        UIToggle toggle = new UIToggle(label, null);

        /* A boolean view of a 0/1 double property */
        toggle.bind(FilmBindings.mapped(this.filmPanel, () -> property, (value) -> value != 0D, (value) -> value ? 1D : 0D));

        return UIFieldBinding.replayDecorate(toggle, this.filmPanel, () -> property);
    }

    private UITrackpad slot(ValueInt property, IKey label)
    {
        UITrackpad trackpad = new UITrackpad();

        trackpad.tooltip(label);
        trackpad.bind(FilmBindings.value(this.filmPanel, property));
        trackpad.integer().limit(0, 8);

        return UIFieldBinding.replayDecorate(trackpad, this.filmPanel, () -> property);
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
