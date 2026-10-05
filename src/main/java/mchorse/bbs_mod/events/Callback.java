package mchorse.bbs_mod.events;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

public class Callback<T>
{
    private final List<T> listeners = new CopyOnWriteArrayList<>();
    private final T invoker;

    public Callback(Function<List<T>, T> factory)
    {
        this.invoker = factory.apply(this.listeners);
    }

    public void register(T listener)
    {
        this.listeners.add(listener);
    }

    public T invoker()
    {
        return this.invoker;
    }
}
