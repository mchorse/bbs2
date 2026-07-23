package mchorse.bbs_mod.ui.framework.elements.bindings;

import mchorse.bbs_mod.settings.values.base.BaseValueBasic;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;

import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Static binding factories: plain read/write against the authored value, for
 * contexts with no playhead (settings screens, standalone editors). Numeric
 * values are presented to trackpads as doubles with the conversion owned HERE,
 * so call sites can't pick the wrong primitive. Reading goes through
 * getOriginalValue() on purpose: the animation evaluator parks transient
 * runtime overrides on properties, and an edit field must show (and never
 * fight) the authored state.
 */
public class Bindings
{
    public static IBinding<Double> value(ValueDouble value)
    {
        return new StaticBinding<>(value, Function.identity(), Function.identity());
    }

    public static IBinding<Double> value(ValueFloat value)
    {
        return new StaticBinding<>(value, Float::doubleValue, Double::floatValue);
    }

    public static IBinding<Double> value(ValueInt value)
    {
        return new StaticBinding<>(value, Integer::doubleValue, Double::intValue);
    }

    public static IBinding<Boolean> value(ValueBoolean value)
    {
        return new StaticBinding<>(value, Function.identity(), Function.identity());
    }

    public static IBinding<String> value(ValueString value)
    {
        return new StaticBinding<>(value, Function.identity(), Function.identity());
    }

    /** ARGB int view of a color-subtyped int value, for color swatch widgets. */
    public static IBinding<Integer> color(ValueInt value)
    {
        return new StaticBinding<>(value, Function.identity(), Function.identity());
    }

    /**
     * Read-side view for a field whose commit stays on its own callback
     * (multi-select edits, structural values, converted displays): a Sync over
     * it keeps the display fresh through the revision gate, and that's all.
     * Committing through it is a programming error.
     */
    public static <T> IBinding<T> view(BaseValueBasic<?> target, Supplier<T> read)
    {
        return new IBinding<T>()
        {
            @Override
            public BaseValueBasic<?> resolve()
            {
                return target;
            }

            @Override
            public T read()
            {
                return read.get();
            }

            @Override
            public void commit(T value)
            {
                throw new UnsupportedOperationException("View bindings are display-only — the field's own callback owns the commit");
            }
        };
    }

    private static class StaticBinding <V, T> implements IBinding<T>
    {
        private final BaseValueBasic<V> value;
        private final Function<V, T> toDisplay;
        private final Function<T, V> fromDisplay;

        public StaticBinding(BaseValueBasic<V> value, Function<V, T> toDisplay, Function<T, V> fromDisplay)
        {
            this.value = value;
            this.toDisplay = toDisplay;
            this.fromDisplay = fromDisplay;
        }

        @Override
        public BaseValueBasic<?> resolve()
        {
            return this.value;
        }

        @Override
        public T read()
        {
            return this.toDisplay.apply(this.value.getOriginalValue());
        }

        @Override
        public void commit(T value)
        {
            this.value.set(this.fromDisplay.apply(value));
        }
    }
}
