package mchorse.bbs_mod.ui.film.utils;

import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;
import mchorse.bbs_mod.settings.values.core.ValueColor;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.mc.ValueItemStack;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.ui.film.ICursor;
import mchorse.bbs_mod.ui.framework.elements.bindings.Bindings;
import mchorse.bbs_mod.ui.framework.elements.bindings.IBinding;
import mchorse.bbs_mod.ui.framework.elements.utils.KeyframeAccent;
import mchorse.bbs_mod.utils.colors.Color;
import net.minecraft.item.ItemStack;

import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Film flavor of {@link Bindings}: the displayed value evaluates the property
 * at the playhead (clip-relative for clip properties, film-absolute for
 * replay/form properties — {@link UIFieldBinding#cursorTick} handles both),
 * edits land through the auto-key choke point ({@link UIFieldBinding#set}),
 * and the accent reflects the keyframe state at the cursor.
 *
 * Direct-reference factories serve per-clip editors (recreated on selection);
 * supplier factories serve long-lived panels whose target swaps on replay
 * switches — a null resolution renders the field inert. Numeric conversions
 * are owned here, like in {@link Bindings}. The supplier factories carry the
 * value type in their names because same-erasure overloads can't.
 */
public class FilmBindings
{
    public static IBinding<Double> value(ICursor cursor, ValueFloat property)
    {
        return new FilmBinding<>(cursor, () -> property, Float::doubleValue, Double::floatValue);
    }

    public static IBinding<Double> value(ICursor cursor, ValueDouble property)
    {
        return new FilmBinding<>(cursor, () -> property, Function.identity(), Function.identity());
    }

    public static IBinding<Double> value(ICursor cursor, ValueInt property)
    {
        return new FilmBinding<>(cursor, () -> property, Integer::doubleValue, Double::intValue);
    }

    public static IBinding<Boolean> value(ICursor cursor, ValueBoolean property)
    {
        return new FilmBinding<>(cursor, () -> property, Function.identity(), Function.identity());
    }

    public static IBinding<String> value(ICursor cursor, ValueString property)
    {
        return new FilmBinding<>(cursor, () -> property, Function.identity(), Function.identity());
    }

    /**
     * ARGB int view of a color property, for color swatch widgets. The int
     * conversion doubles as the defensive copy of the mutable {@link Color}.
     */
    public static IBinding<Integer> color(ICursor cursor, ValueColor property)
    {
        return new FilmBinding<>(cursor, () -> property, Color::getARGBColor, Color::rgba);
    }

    /** Copies on read — keyframe interpolation hands out shared stacks. */
    public static IBinding<ItemStack> value(ICursor cursor, ValueItemStack property)
    {
        return new FilmBinding<>(cursor, () -> property, ItemStack::copy, Function.identity());
    }

    public static IBinding<Double> floatValue(ICursor cursor, Supplier<ValueFloat> property)
    {
        return new FilmBinding<>(cursor, property, Float::doubleValue, Double::floatValue);
    }

    public static IBinding<Double> doubleValue(ICursor cursor, Supplier<ValueDouble> property)
    {
        return new FilmBinding<>(cursor, property, Function.identity(), Function.identity());
    }

    public static IBinding<Double> intValue(ICursor cursor, Supplier<ValueInt> property)
    {
        return new FilmBinding<>(cursor, property, Integer::doubleValue, Double::intValue);
    }

    public static IBinding<Boolean> booleanValue(ICursor cursor, Supplier<ValueBoolean> property)
    {
        return new FilmBinding<>(cursor, property, Function.identity(), Function.identity());
    }

    public static IBinding<String> stringValue(ICursor cursor, Supplier<ValueString> property)
    {
        return new FilmBinding<>(cursor, property, Function.identity(), Function.identity());
    }

    /**
     * Escape hatch for widget/value type pairs without a dedicated factory —
     * e.g. a toggle over a 0/1 double property. Conversions must be pure and
     * roughly inverse of each other.
     */
    public static <V, T> IBinding<T> mapped(ICursor cursor, Supplier<? extends BaseKeyframeFactoryValue<V>> property, Function<V, T> toDisplay, Function<T, V> fromDisplay)
    {
        return new FilmBinding<>(cursor, property, toDisplay, fromDisplay);
    }

    private static class FilmBinding <V, T> implements IBinding<T>
    {
        private final ICursor cursor;
        private final Supplier<? extends BaseKeyframeFactoryValue<V>> property;
        private final Function<V, T> toDisplay;
        private final Function<T, V> fromDisplay;

        public FilmBinding(ICursor cursor, Supplier<? extends BaseKeyframeFactoryValue<V>> property, Function<V, T> toDisplay, Function<T, V> fromDisplay)
        {
            this.cursor = cursor;
            this.property = property;
            this.toDisplay = toDisplay;
            this.fromDisplay = fromDisplay;
        }

        @Override
        public BaseValueBasic<?> resolve()
        {
            return this.property.get();
        }

        @Override
        public T read()
        {
            BaseKeyframeFactoryValue<V> resolved = this.property.get();

            return this.toDisplay.apply(resolved.evaluateAt(UIFieldBinding.cursorTick(this.cursor, resolved)));
        }

        @Override
        public void commit(T value)
        {
            BaseKeyframeFactoryValue<V> resolved = this.property.get();

            if (resolved != null)
            {
                UIFieldBinding.set(this.cursor, resolved, this.fromDisplay.apply(value));
            }
        }

        @Override
        public float displayTick()
        {
            BaseKeyframeFactoryValue<V> resolved = this.property.get();

            return resolved == null ? 0 : UIFieldBinding.cursorTick(this.cursor, resolved);
        }

        @Override
        public KeyframeAccent accent()
        {
            return UIFieldBinding.accentAt(this.cursor, this.property.get());
        }
    }
}
