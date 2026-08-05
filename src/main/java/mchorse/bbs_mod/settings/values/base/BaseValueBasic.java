package mchorse.bbs_mod.settings.values.base;

import mchorse.bbs_mod.settings.values.IValueListener;

import java.util.Objects;

public abstract class  BaseValueBasic <T> extends BaseValue
{
    /**
     * While set, {@link #get()} returns the static authored value even when a
     * transient runtime value (an animation-evaluated override) is present. UI
     * thumbnail previews flip this on around their render so they show forms in
     * their authored state instead of whatever playhead frame the scene's
     * animation evaluator last wrote onto the (shared) form instance.
     */
    private static boolean freezeDuringUI;

    protected T value;
    protected T runtimeValue;

    private final T defaultValue;

    public BaseValueBasic(String id, T value)
    {
        super(id);

        this.value = value;
        this.defaultValue = value;
    }

    public static boolean isFreezingDuringUI()
    {
        return freezeDuringUI;
    }

    public static void setFreezeDuringUI(boolean ignore)
    {
        freezeDuringUI = ignore;
    }

    public T get()
    {
        if (!freezeDuringUI && this.runtimeValue != null)
        {
            return this.runtimeValue;
        }

        return this.value;
    }

    public T getOriginalValue()
    {
        return this.value;
    }

    public T getDefaultValue()
    {
        return this.defaultValue;
    }

    public void reset()
    {
        this.set(this.defaultValue);
    }

    public T getRuntimeValue()
    {
        return this.runtimeValue;
    }

    public void set(T value)
    {
        this.set(value, IValueListener.FLAG_DEFAULT);
    }

    public void set(T value, int flag)
    {
        this.preNotify(flag);
        this.value = value;
        this.postNotify(flag);
    }

    public void setRuntimeValue(T value)
    {
        this.runtimeValue = value;
    }

    @Override
    public boolean equals(Object obj)
    {
        if (super.equals(obj))
        {
            return true;
        }

        if (obj instanceof BaseValueBasic)
        {
            BaseValueBasic baseValue = (BaseValueBasic) obj;

            return Objects.equals(this.value, baseValue.value);
        }

        return false;
    }
}