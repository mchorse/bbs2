package mchorse.bbs_mod.ui.framework.elements.bindings;

import mchorse.bbs_mod.settings.values.base.BaseValueBasic;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;

import java.util.function.Function;
import java.util.function.Supplier;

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

    public static IBinding<Integer> color(ValueInt value)
    {
        return new StaticBinding<>(value, Function.identity(), Function.identity());
    }

    public static <T> IBinding<T> view(BaseValueBasic<?> target, Supplier<T> read)
    {
        return new IBinding<>()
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
