package mchorse.bbs_mod.ui.film.utils;

import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.core.ValueColor;
import mchorse.bbs_mod.settings.values.core.ValueLink;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.core.ValueTransform;
import mchorse.bbs_mod.settings.values.mc.ValueItemStack;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.ui.film.ICursor;
import mchorse.bbs_mod.ui.framework.elements.bindings.IBinding;
import mchorse.bbs_mod.ui.framework.elements.utils.KeyframeAccent;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.world.item.ItemStack;
import java.util.function.Function;
import java.util.function.Supplier;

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

    public static IBinding<Integer> color(ICursor cursor, ValueColor property)
    {
        return new FilmBinding<>(cursor, () -> property, Color::getARGBColor, Color::rgba);
    }

    public static IBinding<Integer> color(ICursor cursor, ValueInt property)
    {
        return new FilmBinding<>(cursor, () -> property, Function.identity(), Function.identity());
    }

    public static IBinding<ItemStack> value(ICursor cursor, ValueItemStack property)
    {
        return new FilmBinding<>(cursor, () -> property, ItemStack::copy, Function.identity());
    }

    public static IBinding<Link> value(ICursor cursor, ValueLink property)
    {
        return new FilmBinding<>(cursor, () -> property, Function.identity(), Function.identity());
    }

    public static IBinding<Transform> value(ICursor cursor, ValueTransform property)
    {
        return new FilmBinding<>(cursor, () -> property, Function.identity(), Function.identity());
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
