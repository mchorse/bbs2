package mchorse.bbs_mod.ui.framework.elements.bindings;

import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;

import java.util.function.Consumer;
import java.util.function.Supplier;
public class Sync <T> extends UIRenderable
{
    private final IBinding<T> binding;
    private final Supplier<Boolean> busy;
    private final Consumer<? super T> display;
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
