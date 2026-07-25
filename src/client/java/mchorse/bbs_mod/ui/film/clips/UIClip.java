package mchorse.bbs_mod.ui.film.clips;

import mchorse.bbs_mod.actions.types.AttackActionClip;
import mchorse.bbs_mod.actions.types.DamageActionClip;
import mchorse.bbs_mod.actions.types.SwipeActionClip;
import mchorse.bbs_mod.actions.types.blocks.BreakBlockActionClip;
import mchorse.bbs_mod.actions.types.blocks.InteractBlockActionClip;
import mchorse.bbs_mod.actions.types.blocks.PlaceBlockActionClip;
import mchorse.bbs_mod.actions.types.chat.ChatActionClip;
import mchorse.bbs_mod.actions.types.chat.CommandActionClip;
import mchorse.bbs_mod.actions.types.item.ItemDropActionClip;
import mchorse.bbs_mod.actions.types.item.UseBlockItemActionClip;
import mchorse.bbs_mod.actions.types.item.UseItemActionClip;
import mchorse.bbs_mod.camera.clips.misc.AudioClientClip;
import mchorse.bbs_mod.camera.clips.misc.CurveClientClip;
import mchorse.bbs_mod.camera.clips.misc.SubtitleClip;
import mchorse.bbs_mod.camera.clips.misc.TrackerClientClip;
import mchorse.bbs_mod.camera.clips.modifiers.DollyZoomClip;
import mchorse.bbs_mod.camera.clips.modifiers.DragClip;
import mchorse.bbs_mod.camera.clips.modifiers.LookClip;
import mchorse.bbs_mod.camera.clips.modifiers.MathClip;
import mchorse.bbs_mod.camera.clips.modifiers.OrbitClip;
import mchorse.bbs_mod.camera.clips.modifiers.RemapperClip;
import mchorse.bbs_mod.camera.clips.modifiers.ShakeClip;
import mchorse.bbs_mod.camera.clips.overwrite.MovementClip;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.clips.actions.UIAttackActionClip;
import mchorse.bbs_mod.ui.film.clips.actions.UIBreakBlockActionClip;
import mchorse.bbs_mod.ui.film.clips.actions.UIChatActionClip;
import mchorse.bbs_mod.ui.film.clips.actions.UICommandActionClip;
import mchorse.bbs_mod.ui.film.clips.actions.UIDamageActionClip;
import mchorse.bbs_mod.ui.film.clips.actions.UIInteractBlockActionClip;
import mchorse.bbs_mod.ui.film.clips.actions.UIItemDropActionClip;
import mchorse.bbs_mod.ui.film.clips.actions.UIPlaceBlockActionClip;
import mchorse.bbs_mod.ui.film.clips.actions.UISwipeActionClip;
import mchorse.bbs_mod.ui.film.clips.actions.UIUseBlockItemActionClip;
import mchorse.bbs_mod.ui.film.clips.actions.UIUseItemActionClip;
import mchorse.bbs_mod.ui.film.clips.widgets.UIEnvelope;
import mchorse.bbs_mod.ui.film.utils.FilmBindings;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.bindings.Bindings;
import mchorse.bbs_mod.ui.framework.elements.bindings.Sync;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggleIcons;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.utils.ScrollDirection;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.utils.clips.Clip;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

public abstract class UIClip <T extends Clip> extends UIElement
{
    private static final Map<Class, IUIClipFactory> FACTORIES = new HashMap<>();
    private static final Map<Class, Integer> SCROLLS = new HashMap<>();

    public T clip;
    public IUIClipsDelegate editor;

    public UIToggle enabled;
    public UITextbox title;
    public UITrackpad layer;
    public UITrackpad tick;
    public UITrackpad duration;

    public UIEnvelope envelope;

    public UIScrollView panels;

    static
    {
        register(MovementClip.class, UIMovementClip::new);
        register(DragClip.class, UIDragClip::new);
        register(ShakeClip.class, UIShakeClip::new);
        register(MathClip.class, UIMathClip::new);
        register(LookClip.class, UILookClip::new);
        register(TrackerClientClip.class, UITrackerClip::new);
        register(OrbitClip.class, UIOrbitClip::new);
        register(RemapperClip.class, UIRemapperClip::new);
        register(AudioClientClip.class, UIAudioClip::new);
        register(SubtitleClip.class, UISubtitleClip::new);
        register(CurveClientClip.class, UICurveClip::new);
        register(DollyZoomClip.class, UIDollyZoomClip::new);

        register(ChatActionClip.class, UIChatActionClip::new);
        register(CommandActionClip.class, UICommandActionClip::new);
        register(PlaceBlockActionClip.class, UIPlaceBlockActionClip::new);
        register(InteractBlockActionClip.class, UIInteractBlockActionClip::new);
        register(BreakBlockActionClip.class, UIBreakBlockActionClip::new);
        register(UseItemActionClip.class, UIUseItemActionClip::new);
        register(UseBlockItemActionClip.class, UIUseBlockItemActionClip::new);
        register(AttackActionClip.class, UIAttackActionClip::new);
        register(DamageActionClip.class, UIDamageActionClip::new);
        register(ItemDropActionClip.class, UIItemDropActionClip::new);
        register(SwipeActionClip.class, UISwipeActionClip::new);
    }

    public static <T extends Clip> void register(Class<T> clazz, IUIClipFactory<T> factory)
    {
        FACTORIES.put(clazz, factory);
    }

    public static void saveScroll(UIClip editor)
    {
        if (editor != null)
        {
            SCROLLS.put(editor.clip.getClass(), (int) editor.panels.scroll.getScroll());
        }
    }

    /**
     * Restore the scroll saved for this clip type. Must be called after the panel
     * was laid out, otherwise the scroll gets clamped to 0 against an empty area.
     */
    public void restoreScroll()
    {
        this.panels.scroll.setScroll(SCROLLS.getOrDefault(this.clip.getClass(), 0));
    }

    public static UIClip createPanel(Clip clip, IUIClipsDelegate delegate)
    {
        IUIClipFactory factory = FACTORIES.get(clip.getClass());

        return factory == null ? null : factory.create(clip, delegate);
    }

    public UIClip(T clip, IUIClipsDelegate editor)
    {
        this.clip = clip;
        this.editor = editor;

        this.enabled = new UIToggle(UIKeys.CAMERA_PANELS_ENABLED, (b) -> this.editor.editMultiple(this.clip.enabled, (value) ->
        {
            value.set(b.getValue());
        }));
        this.title = new UITextbox(1000, (t) -> this.clip.title.set(t));
        this.title.tooltip(UIKeys.CAMERA_PANELS_TITLE_TOOLTIP);
        this.layer = new UITrackpad((v) -> this.editor.editMultiple(this.clip.layer, v.intValue()));
        this.layer.limit(0, Integer.MAX_VALUE, true).tooltip(UIKeys.CAMERA_PANELS_LAYER);
        this.tick = new UITrackpad((v) -> this.editor.editMultiple(this.clip.tick, v.intValue()));
        this.tick.values(1.0D).limit(0, Double.POSITIVE_INFINITY, true).tooltip(UIKeys.CAMERA_PANELS_TICK);
        this.duration = new UITrackpad((v) ->
        {
            this.editor.editMultiple(this.clip.duration, v.intValue());
        });
        this.duration.values(1.0D).limit(1, Double.POSITIVE_INFINITY, true).tooltip(UIKeys.CAMERA_PANELS_DURATION);

        this.title.placeholder(IKey.constant(this.editor.getClipDisplayName(this.clip)));

        /* The metrics commit through editMultiple (multi-clip edits), so they
         * carry read-through views instead of full bindings */
        this.view(this.enabled, this.clip.enabled);
        this.view(this.title, this.clip.title);
        this.view(this.layer, this.clip.layer, () -> (double) this.clip.layer.get());
        this.view(this.tick, this.clip.tick, () -> (double) this.clip.tick.get());
        this.view(this.duration, this.clip.duration, () -> (double) this.clip.duration.get());

        this.envelope = new UIEnvelope(this);

        this.panels = new UIScrollView(ScrollDirection.VERTICAL);
        this.panels.scroll.cancelScrolling();
        this.panels.full(this).column(UIConstants.MARGIN).scroll().vertical().stretch().padding(UIConstants.SCROLL_PADDING);

        this.registerUI();
        this.registerPanels();
        this.rememberSections();

        this.add(this.panels);
    }

    protected void registerUI()
    {}

    /* Bind a field to one of this clip's properties: playhead display + auto-key
     * edits (FilmBindings), the track management context menu and the insert-frame
     * key. Per-clip editors are recreated on selection, so direct property
     * references are safe here. */

    protected UITrackpad bind(UITrackpad field, ValueFloat property)
    {
        return this.decorateBound(field.bind(FilmBindings.value(this.editor, property)), property);
    }

    protected UITrackpad bind(UITrackpad field, ValueDouble property)
    {
        return this.decorateBound(field.bind(FilmBindings.value(this.editor, property)), property);
    }

    protected UITrackpad bind(UITrackpad field, ValueInt property)
    {
        return this.decorateBound(field.bind(FilmBindings.value(this.editor, property)), property);
    }

    protected UIToggle bind(UIToggle field, ValueBoolean property)
    {
        return this.decorateBound(field.bind(FilmBindings.value(this.editor, property)), property);
    }

    protected UITextbox bind(UITextbox field, ValueString property)
    {
        return this.decorateBound(field.bind(FilmBindings.value(this.editor, property)), property);
    }

    protected <E extends UIElement> E decorateBound(E field, BaseKeyframeFactoryValue<?> property)
    {
        field.context((menu) -> UIFieldBinding.actions(menu, this.editor, property));
        UIFieldBinding.insertTrackKey(field, this.editor, () -> property, (p) -> UIFieldBinding.addTrack(this.editor, p));

        return field;
    }

    /* Read-through views for fields whose commits stay on their own callbacks
     * (editMultiple multi-clip edits, plain structural sets): display follows the
     * value through the revision gate, so fillData needs no value pushes. */

    protected UITrackpad view(UITrackpad field, BaseValueBasic<?> target, Supplier<Double> read)
    {
        field.add(new Sync<>(Bindings.view(target, read), () -> field.isDragging() || field.textbox.isFocused(), field::setValue));

        return field;
    }

    protected UIToggle view(UIToggle field, ValueBoolean target)
    {
        field.add(new Sync<>(Bindings.view(target, target::get), () -> false, field::setValue));

        return field;
    }

    protected UITextbox view(UITextbox field, ValueString target)
    {
        field.add(new Sync<>(Bindings.view(target, target::get), () -> field.textbox.isFocused(), field::setText));

        return field;
    }

    protected UIToggleIcons view(UIToggleIcons field, ValueInt target)
    {
        field.add(new Sync<>(Bindings.view(target, target::get), () -> false, field::setValue));

        return field;
    }

    protected void registerPanels()
    {
        this.panels.add(UI.row(this.title, this.enabled.label(IKey.EMPTY).w(26)));

        this.addEnvelopes();
        this.addMetrics();
    }

    protected void addEnvelopes()
    {
        this.panels.add(this.section(UIKeys.CAMERA_PANELS_ENVELOPES_TITLE, this.envelope));
    }

    protected void addMetrics()
    {
        this.panels.add(this.section(UIKeys.CAMERA_PANELS_METRICS, false, UI.row(this.layer, this.tick), this.duration));
    }

    /**
     * Wrap a group of fields into a collapsible section, expanded by default. The shared way
     * clip panels group their parameters, so every clip type stays consistent.
     */
    protected UISection section(IKey title, UIElement... fields)
    {
        return this.section(title, true, fields);
    }

    /**
     * Like {@link #section(IKey, UIElement...)}, but with an explicit default open/closed state
     * (used until the user first toggles it). Persistence is wired up by {@link #rememberSections()}.
     */
    protected UISection section(IKey title, boolean expanded, UIElement... fields)
    {
        UISection section = new UISection(title, expanded);

        section.fields.add(fields);

        return section;
    }

    /**
     * Give every section in this clip's panel a persistence id, so each remembers whether the
     * user left it open or closed across rebuilds and restarts. Scoped to the clip type and keyed
     * by the section's position (not its localized title, which would break the memory whenever the
     * language changes). Walks the whole panel, so it covers sections built via
     * {@link #section(IKey, UIElement...)} as well as any added directly.
     */
    private void rememberSections()
    {
        int index = 0;

        for (UISection section : this.panels.getChildren(UISection.class))
        {
            section.rememberAs(this.clip.getClass().getSimpleName() + "/" + index++);
        }
    }

    public void editClip(Position position)
    {
        this.fillData();
    }

    /**
     * Contribute this clip's actions to the viewport's right-click menu, aimed at the point that
     * was clicked — given in normalized viewport coordinates (0 to 1, top-left origin), the same
     * convention {@link mchorse.bbs_mod.graphics.DepthPicker} takes.
     *
     * Parameters that are picked out of the world rather than typed in belong here: the user is
     * looking at the shot when they pick one, not at the number, and this way the pick lands
     * exactly where they aimed instead of always at the center of the frame. Adding nothing (the
     * default) leaves the menu empty, which the framework drops without showing anything.
     */
    public void fillViewportContextMenu(ContextMenuManager menu, float u, float v)
    {}

    /**
     * Structural reconcile hook after external changes (paste, undo, viewport drags).
     * Value display is the fields' bindings/views' job — override ONLY for structure
     * (rebuilding rows, mode-dependent layouts), never for value pushes.
     */
    public void fillData()
    {}

    public static interface IUIClipFactory <T extends Clip>
    {
        public UIClip create(T clip, IUIClipsDelegate delegate);
    }
}