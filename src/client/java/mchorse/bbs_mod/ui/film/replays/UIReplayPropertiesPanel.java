package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayProperties;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;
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
import mchorse.bbs_mod.ui.framework.elements.bindings.IBinding;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.AnchorPickers;
import mchorse.bbs_mod.ui.utils.GizmoDrag;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.pose.Transform;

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
    public UITrackpad enabledStart;
    public UITrackpad enabledEnd;
    public UIToggle actor;
    public UIToggle fp;
    public UIToggle relative;
    public UITrackpad relativeOffsetX;
    public UITrackpad relativeOffsetY;
    public UITrackpad relativeOffsetZ;
    public UIToggle axesPreview;
    public UIButton pickAxesPreviewBone;

    private final UISection shadowSection;
    private final UISection other;
    private final UIPropTransform gizmoTransform;
    private final Transform gizmoTransformData = new Transform();

    private UIReplayList list;
    private Replay replay;
    private Form builtForm;
    private int builtTracksRevision = -1;

    /* Snapshot at the start of a rotate drag: the three yaws turn together by the same
     * delta, so they're captured here and offset from in the write-back. */
    private double dragYaw;
    private double dragHeadYaw;
    private double dragBodyYaw;
    private float dragRotateY;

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
        this.enabledStart = this.regionField((replay) -> replay.enabledStart, UIKeys.FILM_REPLAY_ENABLED_START);
        this.enabledEnd = this.regionField((replay) -> replay.enabledEnd, UIKeys.FILM_REPLAY_ENABLED_END);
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

        this.shadowSection = new UISection(UIKeys.FILM_REPLAY_SHADOW);
        this.shadowSection.fields.add(
            this.shadow, this.shadowSize,
            this.shadowFollow, UI.row(this.shadowOffsetX, this.shadowOffsetY, this.shadowOffsetZ)
        );

        this.other = new UISection(UIKeys.FILM_REPLAY_SECTION_OTHER);
        this.other.fields.add(UI.label(UIKeys.FILM_REPLAY_ENABLED_REGION).tooltip(UIKeys.FILM_REPLAY_ENABLED_REGION_TOOLTIP), UI.row(this.enabledStart, this.enabledEnd), this.looping, this.actor, this.fp, this.relative, UI.row(this.relativeOffsetX, this.relativeOffsetY, this.relativeOffsetZ), this.axesPreview, this.pickAxesPreviewBone);

        this.shadowSection.setExpanded(false);
        this.other.setExpanded(false);
        this.shadowSection.rememberAs("replay_properties_shadow");
        this.other.rememberAs("replay_properties_other");

        this.properties = UI.scrollView(UIConstants.MARGIN, UIConstants.SCROLL_PADDING);
        this.properties.full(this);

        this.gizmoTransform = new UIPropTransform();
        this.gizmoTransform.setTransform(this.gizmoTransformData);
        this.gizmoTransform.callbacks(() -> {}, this::writeGizmoToProps);
        this.gizmoTransform.editStart(this::snapshotGizmoDragStart);
        this.gizmoTransform.enableHotkeys(() -> this.filmPanel.getController().isEntityGizmo());
        this.gizmoTransform.hotkeyDrag(() -> GizmoDrag.fromRenderedGizmo(this.filmPanel.getCamera(), this.filmPanel.preview.getViewport()));
        /* Parked off-screen: it must render (drag ticking) but never be seen or clicked. */
        this.gizmoTransform.relative(this).x(-10000).y(0).wh(100, 80);

        this.add(this.properties, this.gizmoTransform);
        this.fill(null);
    }

    public void attachReplayList(UIReplayList list)
    {
        this.list = list;
    }

    public UIPropTransform getGizmoTransform()
    {
        return this.gizmoTransform;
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

    private UITrackpad regionField(Function<Replay, ValueInt> property, IKey label)
    {
        UITrackpad field = new UITrackpad();

        field.limit(0, Integer.MAX_VALUE).integer().tooltip(label);
        field.bind(new IBinding<Double>()
        {
            @Override
            public BaseValueBasic<?> resolve()
            {
                return UIReplayPropertiesPanel.this.replay == null ? null : property.apply(UIReplayPropertiesPanel.this.replay);
            }

            @Override
            public Double read()
            {
                return property.apply(UIReplayPropertiesPanel.this.replay).getOriginalValue().doubleValue();
            }

            @Override
            public void commit(Double value)
            {
                UIReplayPropertiesPanel.this.edit((replay) -> property.apply(replay).set(value.intValue()));
            }
        });
        field.context((menu) -> menu.action(Icons.PASTE, UIKeys.FILM_REPLAY_CONTEXT_PASTE_CURSOR_TICK, () -> field.setValueAndNotify(this.filmPanel.getCursor())));

        return field;
    }

    private <E extends UIElement> E decorate(E field, Function<Replay, BaseKeyframeFactoryValue<?>> property)
    {
        return UIFieldBinding.replayDecorate(field, this.filmPanel, () -> this.replay == null ? null : property.apply(this.replay));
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
            this.toggle(UIKeys.FILM_REPLAY_PROPS_SWIMMING, props.swimming),
            this.toggle(UIKeys.FILM_REPLAY_PROPS_RIDING, props.riding),
            this.toggle(UIKeys.FILM_REPLAY_PROPS_FLYING, props.flying),
            this.toggle(UIKeys.FILM_REPLAY_PROPS_FALL_FLYING, props.fallFlying),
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

        UISection[] sections = {equipment, position, rotation, velocity, state, input};
        String[] ids = {"equipment", "position", "rotation", "velocity", "state", "input"};

        for (int i = 0; i < sections.length; i++)
        {
            sections[i].setExpanded(false);
            sections[i].rememberAs("replay_props_" + ids[i]);
            this.properties.add(sections[i]);
        }

        position.setExpanded(true);
        rotation.setExpanded(true);
        this.properties.add(this.shadowSection, this.other);

        this.shadowFollow.setValue(replay.shadowFollow.get());
        this.looping.setValue(replay.looping.get());
        this.actor.setValue(replay.actor.get());
        this.fp.setValue(replay.fp.get());
        this.relative.setValue(replay.relative.get());
        this.relativeOffsetX.setValue(replay.relativeOffset.get().x);
        this.relativeOffsetY.setValue(replay.relativeOffset.get().y);
        this.relativeOffsetZ.setValue(replay.relativeOffset.get().z);
        this.axesPreview.setValue(replay.axesPreview.get());
        this.properties.resize();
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

        this.syncGizmoFromProps();

        super.render(context);
    }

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
        UIItemStack item = new UIItemStack(null);

        item.tooltip(label);
        item.bind(FilmBindings.value(this.filmPanel, property));

        return UIFieldBinding.replayDecorate(item, this.filmPanel, () -> property);
    }
}
