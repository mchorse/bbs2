package mchorse.bbs_mod.ui.forms.editors.panels;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;
import mchorse.bbs_mod.ui.film.ICursor;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.forms.editors.IFormFieldBinding;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.bindings.IBinding;
import mchorse.bbs_mod.ui.framework.elements.bindings.Sync;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.utils.UIDraggable;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.pose.Transform;
import org.joml.Vector3f;
import mchorse.bbs_mod.graphics.window.BBSInput;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

public abstract class UIFormPanel <T extends Form> extends UIElement
{
    private static final float DEFAULT_OPTIONS_WIDTH = 0.1F;

    private static Map<Class, Float> widths = new HashMap<>();

    protected UIForm editor;
    protected T form;

    public UIScrollView options;
    public UIDraggable draggable;

    /**
     * Playhead proxy for decorations attached at construction time: the host
     * (and with it the binding) is only wired in afterwards, so the cursor is
     * resolved lazily on every read.
     */
    private final ICursor bindingCursor = IFormFieldBinding.cursorOf(this::getFieldBinding);

    public UIFormPanel(UIForm editor)
    {
        this.editor = editor;

        this.options = UI.scrollView(UIConstants.MARGIN, UIConstants.SCROLL_PADDING);
        this.options.scroll.cancelScrolling();
        this.options.relative(this).x(1F).w(widths.getOrDefault(this.getClass(), DEFAULT_OPTIONS_WIDTH)).minW(140).h(1F).anchorX(1F);

        this.draggable = new UIDraggable((context) ->
        {
            float f = (this.options.area.ex() - context.mouseX) / (float) this.getParent().area.w;
            float w = MathUtils.clamp(f, 0, 0.5F);

            this.options.w(w).resize();
            widths.put(this.getClass(), w);
            this.draggable.resize();
        });
        this.draggable.cursors(BBSInput.HRESIZE_CURSOR, BBSInput.HRESIZE_CURSOR);

        this.draggable.relative(this.options).x(0F).y(0.5F).w(6).h(40).anchor(0.5F, 0.5F);

        this.add(this.options, this.draggable);
    }
    @Override
    public UIContext getContext()
    {
        UIContext context = super.getContext();

        return context != null ? context : this.options.getContext();
    }

    /* Animatable property plumbing: with a bound host (the film editor) edits
     * auto-key at the playhead and fields carry the track menu, accent marker
     * and playhead-following display; without one (the standalone editor) the
     * same calls degrade to plain static behavior. */

    /** The host's field binding, or null when the host has none (or isn't wired yet). */
    protected IFormFieldBinding getFieldBinding()
    {
        return this.editor == null || this.editor.editor == null ? null : this.editor.editor.getFieldBinding();
    }

    /** Whether the property is animated in the host's store (film cluster / state channel); false in the standalone editor. */
    protected boolean isAnimated(BaseKeyframeFactoryValue<?> property)
    {
        IFormFieldBinding binding = this.getFieldBinding();

        return binding != null && binding.isAnimated(property);
    }

    protected <V> V getValue(BaseKeyframeFactoryValue<V> property)
    {
        IFormFieldBinding binding = this.getFieldBinding();

        return binding == null ? property.getOriginalValue() : binding.displayTarget(property);
    }

    /** Whole-value edit choke point: auto-key through the binding, static set without one. */
    protected <V> void setValue(BaseKeyframeFactoryValue<V> property, V value)
    {
        IFormFieldBinding binding = this.getFieldBinding();

        if (binding != null)
        {
            binding.set(property, value);
        }
        else
        {
            property.set(value);
        }
    }

    /** In-place edit choke point for mutable compound values. */
    protected <V> void editValue(BaseKeyframeFactoryValue<V> property, Consumer<V> mutator)
    {
        IFormFieldBinding binding = this.getFieldBinding();

        if (binding != null)
        {
            binding.edit(property, mutator);
        }
        else
        {
            BaseValue.edit(property, (p) -> mutator.accept(p.getOriginalValue()));
        }
    }

    public void startEdit(T form)
    {
        this.form = form;
    }

    public void finishEdit()
    {}

    public void pickBone(String bone, boolean additive)
    {}

    /**
     * Try to select the given bone within this panel's own bone list. Panels that present a
     * list of bones (IK, physics, constraints) override this to keep themselves active when a
     * body part is picked in the viewport, instead of bouncing the user back to the pose editor.
     *
     * @return true if the bone was found in the list and selected.
     */
    public boolean pickBoneInList(String bone)
    {
        return false;
    }

    /**
     * Whether this is a rigging/setup category (IK, physics, constraints) that the film
     * editor hides from its inline property tabs to reduce clutter. Such panels stay
     * available in the standalone form editor. Returns false for regular panels.
     */
    public boolean isAdvancedFormPanel()
    {
        return false;
    }

    /* Field decoration: track menu + accent (+ typed playhead display sync below).
     * All of it resolves the binding lazily and does nothing without one. */

    protected UITrackpad animate(UITrackpad field, Supplier<? extends BaseKeyframeFactoryValue<? extends Number>> property)
    {
        this.decorateAnimatable(field, property);

        return this.sync(field, property);
    }

    protected UIToggle animate(UIToggle field, Supplier<? extends BaseKeyframeFactoryValue<Boolean>> property)
    {
        this.decorateAnimatable(field, property);

        return this.sync(field, property);
    }

    protected UITextbox animate(UITextbox field, Supplier<? extends BaseKeyframeFactoryValue<String>> property)
    {
        this.decorateAnimatable(field, property);

        return this.sync(field, property);
    }

    protected UIColor animate(UIColor field, Supplier<? extends BaseKeyframeFactoryValue<Color>> property)
    {
        this.decorateAnimatable(field, property);

        return this.sync(field, property);
    }

    protected <V, E extends UIElement> E animate(E field, Supplier<? extends BaseKeyframeFactoryValue<? extends V>> property, Supplier<Boolean> busy, Consumer<? super V> display)
    {
        this.decorateAnimatable(field, property);

        return this.sync(field, property, busy, display);
    }

    /* Display sync only, for properties that can't have tracks (animate = decoration + sync) */

    protected UITrackpad sync(UITrackpad field, Supplier<? extends BaseKeyframeFactoryValue<? extends Number>> property)
    {
        return this.sync(field, property, () -> field.isDragging() || field.textbox.isFocused(), (value) -> field.setValue(value.doubleValue()));
    }

    protected UIToggle sync(UIToggle field, Supplier<? extends BaseKeyframeFactoryValue<Boolean>> property)
    {
        return this.sync(field, property, () -> false, field::setValue);
    }

    protected UITextbox sync(UITextbox field, Supplier<? extends BaseKeyframeFactoryValue<String>> property)
    {
        return this.sync(field, property, () -> field.textbox.isFocused(), field::setText);
    }

    protected UIColor sync(UIColor field, Supplier<? extends BaseKeyframeFactoryValue<Color>> property)
    {
        return this.sync(field, property, () -> field.picker.hasParent(), (value) -> field.setColor(value.getARGBColor()));
    }

    protected <V, E extends UIElement> E sync(E field, Supplier<? extends BaseKeyframeFactoryValue<? extends V>> property, Supplier<Boolean> busy, Consumer<? super V> display)
    {
        field.add(new Sync<>(new FormBinding<>(property), busy, display));

        return field;
    }

    protected UIPropTransform animate(UIPropTransform field, Supplier<? extends BaseKeyframeFactoryValue<Transform>> property)
    {
        this.decorateAnimatable(field, property);

        /* One write's before-state (multi-edit mode only), captured in the pre
         * callback and diffed in the post callback to fan the write's difference
         * onto the property's other selected keyframes */
        Transform[] snapshot = new Transform[1];

        field.callbacks(
            () ->
            {
                BaseKeyframeFactoryValue<Transform> resolved = property.get();

                this.retarget(field, resolved);
                snapshot[0] = this.isMultiEditing() && field.getTransform() != null ? field.getTransform().copy() : null;

                if (resolved != null)
                {
                    resolved.preNotify();
                }
            },
            () ->
            {
                BaseKeyframeFactoryValue<Transform> resolved = property.get();

                this.fanTransformEdit(field, resolved, snapshot[0]);

                if (resolved != null)
                {
                    resolved.postNotify();
                }
            }
        );
        field.editStart(() -> this.retarget(field, property.get()));

        /* Playhead-following display (film only): point the editor at whatever
         * should be shown and edited at the cursor right now */
        field.add(new UIRenderable((context) ->
        {
            IFormFieldBinding binding = this.getFieldBinding();
            BaseKeyframeFactoryValue<Transform> resolved = property.get();

            if (binding != null && resolved != null && !field.isEditing() && !field.isInteracting())
            {
                field.setTransform(binding.displayTarget(resolved));
            }
        }));

        return field;
    }

    private void retarget(UIPropTransform field, BaseKeyframeFactoryValue<Transform> resolved)
    {
        IFormFieldBinding binding = this.getFieldBinding();

        if (binding == null || resolved == null)
        {
            return;
        }

        Transform target = binding.editTarget(resolved);

        if (target != null && field.getTransform() != target)
        {
            field.setTransform(target);
        }
    }

    /** Whether the host's multi-edit mode is on (never for the standalone editor). */
    private boolean isMultiEditing()
    {
        IFormFieldBinding binding = this.getFieldBinding();

        return binding != null && binding.getCursor() != null && binding.getCursor().isMultiEdit();
    }

    /**
     * Fan one transform write's difference onto the property's other selected
     * keyframes (multi-edit mode): the delta between the target's before/after
     * states nudges each keyframe's own transform, the way plain numeric fields
     * fan through {@link mchorse.bbs_mod.ui.film.utils.MultiEdit}.
     */
    private void fanTransformEdit(UIPropTransform field, BaseKeyframeFactoryValue<Transform> resolved, Transform before)
    {
        IFormFieldBinding binding = this.getFieldBinding();
        Transform after = field.getTransform();

        if (binding == null || resolved == null || before == null || after == null)
        {
            return;
        }

        Vector3f translate = new Vector3f(after.translate).sub(before.translate);
        Vector3f scale = new Vector3f(after.scale).sub(before.scale);
        Vector3f rotate = new Vector3f(after.rotate).sub(before.rotate);

        if (translate.equals(0F, 0F, 0F) && scale.equals(0F, 0F, 0F) && rotate.equals(0F, 0F, 0F))
        {
            return;
        }

        binding.fanEditTarget(resolved, after, (other) ->
        {
            other.translate.add(translate);
            other.scale.add(scale);
            other.rotate.add(rotate);
        });
    }

    /** Track management context menu + Blender-style accent marker (binding hosts only). */
    protected <E extends UIElement> E decorateAnimatable(E field, Supplier<? extends BaseKeyframeFactoryValue<?>> property)
    {
        field.context((menu) ->
        {
            IFormFieldBinding binding = this.getFieldBinding();
            BaseKeyframeFactoryValue<?> resolved = property.get();

            if (binding != null && resolved != null)
            {
                binding.menu(menu, resolved);
            }
        });
        IFormFieldBinding.accent(field, this::getFieldBinding, property);
        UIFieldBinding.insertTrackKey(field, this.bindingCursor, this.whenBound(property), (p) ->
        {
            IFormFieldBinding binding = this.getFieldBinding();

            if (binding != null)
            {
                binding.addTrack(p);
            }
        });

        return field;
    }

    /** Gate a property supplier on the binding, so display decorations sit idle in the standalone editor. */
    private <P extends BaseKeyframeFactoryValue<?>> Supplier<P> whenBound(Supplier<? extends P> property)
    {
        return () -> this.getFieldBinding() == null ? null : property.get();
    }

    private class FormBinding <V> implements IBinding<V>
    {
        private final Supplier<? extends BaseKeyframeFactoryValue<? extends V>> property;

        public FormBinding(Supplier<? extends BaseKeyframeFactoryValue<? extends V>> property)
        {
            this.property = property;
        }

        @Override
        public BaseValueBasic<?> resolve()
        {
            return this.property.get();
        }

        @Override
        public V read()
        {
            return getValue(this.property.get());
        }

        @Override
        public void commit(V value)
        {
            throw new UnsupportedOperationException("Form field commits go through the panel callbacks (setValue)");
        }

        @Override
        public float displayTick()
        {
            return bindingCursor.getCursor();
        }
    }
}
