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
import mchorse.bbs_mod.camera.clips.misc.FilterClip;
import mchorse.bbs_mod.camera.clips.misc.ImageClip;
import mchorse.bbs_mod.camera.clips.misc.SubtitleClip;
import mchorse.bbs_mod.camera.clips.misc.TrackerClientClip;
import mchorse.bbs_mod.camera.clips.modifiers.DollyZoomClip;
import mchorse.bbs_mod.camera.clips.modifiers.DragClip;
import mchorse.bbs_mod.camera.clips.modifiers.ForwardClip;
import mchorse.bbs_mod.camera.clips.modifiers.LookClip;
import mchorse.bbs_mod.camera.clips.modifiers.MathClip;
import mchorse.bbs_mod.camera.clips.modifiers.OrbitClip;
import mchorse.bbs_mod.camera.clips.modifiers.RemapperClip;
import mchorse.bbs_mod.camera.clips.modifiers.ShakeClip;
import mchorse.bbs_mod.camera.clips.overwrite.MovementClip;
import mchorse.bbs_mod.camera.clips.overwrite.PathClip;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;
import mchorse.bbs_mod.settings.values.core.ValueColor;
import mchorse.bbs_mod.settings.values.core.ValueLink;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.core.ValueTransform;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.OverlayGizmo;
import mchorse.bbs_mod.ui.film.UIClipsPanel;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.utils.GizmoDrag;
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
import mchorse.bbs_mod.ui.framework.elements.bindings.IBinding;
import mchorse.bbs_mod.ui.framework.elements.bindings.Sync;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggleIcons;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.utils.ScrollDirection;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.pose.Transform;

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
        register(PathClip.class, UIPathClip::new);
        register(DragClip.class, UIDragClip::new);
        register(ShakeClip.class, UIShakeClip::new);
        register(MathClip.class, UIMathClip::new);
        register(LookClip.class, UILookClip::new);
        register(ForwardClip.class, UIForwardClip::new);
        register(TrackerClientClip.class, UITrackerClip::new);
        register(OrbitClip.class, UIOrbitClip::new);
        register(RemapperClip.class, UIRemapperClip::new);
        register(AudioClientClip.class, UIAudioClip::new);
        register(SubtitleClip.class, UISubtitleClip::new);
        register(CurveClientClip.class, UICurveClip::new);
        register(DollyZoomClip.class, UIDollyZoomClip::new);
        register(ImageClip.class, UIImageClip::new);
        register(FilterClip.class, UIFilterClip::new);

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

    public void restoreScroll()
    {
        this.panels.scroll.setScroll(SCROLLS.getOrDefault(this.clip.getClass(), 0));
    }

    protected UIColor bind(UIColor field, ValueColor property)
    {
        return this.decorateBound(field.bind(FilmBindings.color(this.editor, property)), property);
    }

    protected UIColor bind(UIColor field, ValueInt property)
    {
        return this.decorateBound(field.bind(FilmBindings.color(this.editor, property)), property);
    }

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

    protected UIButton bind(UIButton field, ValueLink property)
    {
        field.accent(FilmBindings.value(this.editor, property)::accent);

        return this.decorateBound(field, property);
    }

    protected UIPropTransform bind(UIPropTransform field, ValueTransform property)
    {
        IBinding<Transform> binding = FilmBindings.value(this.editor, property);

        field.accent(binding::accent);
        field.callbacks(null, () ->
        {
            Transform current = field.getTransform();

            if (current != null)
            {
                binding.commit(current.copy());
            }
        });

        Sync<Transform> display = new Sync<>(binding, () -> field.isEditing() || field.isInteracting(), (t) -> field.setTransform(t == null ? null : t.copy()));

        field.add(display);
        display.refresh();

        return this.decorateBound(field, property);
    }

    protected UIPropTransform bindOverlayGizmo(UIPropTransform field)
    {
        field.enableHotkeys(this::overlayGizmoActive);
        field.hotkeyDrag(this::overlayGizmoDrag);

        return field;
    }

    private boolean overlayGizmoActive()
    {
        if (!(this.editor instanceof UIClipsPanel panel))
        {
            return false;
        }

        return this.editor.canUseKeybinds()
            && !panel.filmPanel.isReplayMode()
            && this.editor.getClip() == this.clip
            && UIBaseMenu.shouldRenderAxes();
    }

    private GizmoDrag overlayGizmoDrag()
    {
        if (!(this.editor instanceof UIClipsPanel panel))
        {
            return null;
        }

        UIPropTransform field = OverlayGizmo.transformOf(this);

        return OverlayGizmo.buildDrag(this.clip, field, panel.filmPanel.preview.getViewport());
    }

    protected <E extends UIElement> E decorateBound(E field, BaseKeyframeFactoryValue<?> property)
    {
        field.context((menu) -> UIFieldBinding.actions(menu, this.editor, property));
        UIFieldBinding.insertTrackKey(field, this.editor, () -> property, (p) -> UIFieldBinding.addTrack(this.editor, p));

        return field;
    }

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

    protected UISection section(IKey title, UIElement... fields)
    {
        return this.section(title, true, fields);
    }

    protected UISection section(IKey title, boolean expanded, UIElement... fields)
    {
        UISection section = new UISection(title, expanded);

        section.fields.add(fields);

        return section;
    }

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

    public void fillViewportContextMenu(ContextMenuManager menu, float u, float v)
    {}

    public void fillData()
    {}

    public static interface IUIClipFactory <T extends Clip>
    {
        public UIClip create(T clip, IUIClipsDelegate delegate);
    }
}
