package mchorse.bbs_mod.ui.framework.elements.bindings;

import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Keeps a bound widget's displayed value fresh. Attached as a child renderable
 * by the widget's bind(): every frame it resolves the binding and refreshes the
 * widget's display ONLY when something could have changed — the target swapped,
 * any value was edited (see {@link BaseValue#getRevision()}), or the binding's
 * tick moved — and the user isn't interacting with the widget. An idle frame
 * costs three compares: no evaluation, no boxing, no text formatting. While
 * busy, the cache is left unmarked so the pending change lands as soon as the
 * interaction ends.
 */
public class Sync <T> extends UIRenderable
{
    private final IBinding<T> binding;
    private final Supplier<Boolean> busy;
    private final Consumer<? super T> display;

    /* What the widget last displayed — a re-read is due only when this triple
     * stops matching */
    private BaseValueBasic<?> target;
    private long revision = -1;
    private float tick = Float.NaN;

    public Sync(IBinding<T> binding, Supplier<Boolean> busy, Consumer<? super T> display)
    {
        super(null);

        this.binding = binding;
        this.busy = busy;
        this.display = display;
    }

    /**
     * Push the current value into the widget immediately — called at bind time
     * so a freshly built panel doesn't display a default for its first frame.
     */
    public void refresh()
    {
        this.check();
    }

    private void check()
    {
        BaseValueBasic<?> resolved = this.binding.resolve();

        if (resolved == null)
        {
            /* Forget the cache so the next resolution refreshes */
            this.target = null;
            this.revision = -1;
            this.tick = Float.NaN;

            return;
        }

        long revision = BaseValue.getRevision();
        float tick = this.binding.displayTick();

        if ((resolved != this.target || revision != this.revision || tick != this.tick) && !this.busy.get())
        {
            this.display.accept(this.binding.read());

            this.target = resolved;
            this.revision = revision;
            this.tick = tick;
        }
    }

    @Override
    public void render(UIContext context)
    {
        this.check();
    }
}
