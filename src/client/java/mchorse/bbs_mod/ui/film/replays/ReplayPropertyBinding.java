package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.framework.elements.bindings.IBinding;
import mchorse.bbs_mod.ui.framework.elements.utils.KeyframeAccent;

import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Shows the primary replay, but commits to every selected replay.
 */
public class ReplayPropertyBinding <V, T> implements IBinding<T>
{
    private final UIFilmPanel filmPanel;
    private final Supplier<Replay> primary;
    private final Consumer<Consumer<Replay>> edit;
    private final Function<Replay, BaseKeyframeFactoryValue<V>> property;
    private final Function<V, T> toDisplay;
    private final Function<T, V> fromDisplay;

    public ReplayPropertyBinding(UIFilmPanel filmPanel, Supplier<Replay> primary, Consumer<Consumer<Replay>> edit, Function<Replay, BaseKeyframeFactoryValue<V>> property, Function<V, T> toDisplay, Function<T, V> fromDisplay)
    {
        this.filmPanel = filmPanel;
        this.primary = primary;
        this.edit = edit;
        this.property = property;
        this.toDisplay = toDisplay;
        this.fromDisplay = fromDisplay;
    }

    @Override
    public BaseValueBasic<?> resolve()
    {
        Replay replay = this.primary.get();

        return replay == null ? null : this.property.apply(replay);
    }

    @Override
    public T read()
    {
        BaseKeyframeFactoryValue<V> resolved = this.property.apply(this.primary.get());

        return this.toDisplay.apply(resolved.evaluateAt(UIFieldBinding.cursorTick(this.filmPanel, resolved)));
    }

    @Override
    public void commit(T value)
    {
        this.edit.accept((selected) -> UIFieldBinding.set(this.filmPanel, this.property.apply(selected), this.fromDisplay.apply(value)));
    }

    @Override
    public float displayTick()
    {
        return UIFieldBinding.cursorTick(this.filmPanel, this.property.apply(this.primary.get()));
    }

    @Override
    public KeyframeAccent accent()
    {
        Replay replay = this.primary.get();

        return replay == null ? KeyframeAccent.NONE : UIFieldBinding.accentAt(this.filmPanel, this.property.apply(replay));
    }
}
