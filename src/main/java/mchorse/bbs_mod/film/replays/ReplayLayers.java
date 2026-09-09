package mchorse.bbs_mod.film.replays;

import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.base.BaseValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueList;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class ReplayLayers extends ValueList<ReplayLayer>
{
    private transient Set<String> applied = new HashSet<>();

    private final transient Map<String, String[]> segmentCache = new HashMap<>();

    public ReplayLayers(String id)
    {
        super(id);
    }

    public ReplayLayer addLayer(ReplayKeyframes base, float tick)
    {
        ReplayLayer layer = new ReplayLayer(String.valueOf(this.list.size()));

        for (Map.Entry<String, KeyframeChannel> entry : base.channels.entrySet())
        {
            IKeyframeFactory factory = entry.getValue().getFactory();

            if (factory.isAdditive())
            {
                KeyframeChannel channel = layer.keyframes.registerChannel(entry.getKey(), factory);

                channel.insert(tick, factory.createEmpty());
            }
        }

        this.preNotify();
        this.add(layer);
        this.postNotify();

        return layer;
    }

    public void remove(ReplayLayer layer)
    {
        int index = CollectionUtils.getIndex(this.list, layer);

        if (CollectionUtils.inRange(this.list, index))
        {
            this.preNotify();
            this.list.remove(index);
            this.sync();
            this.postNotify();
        }
    }

    @Override
    protected ReplayLayer create(String id)
    {
        return new ReplayLayer(id);
    }
    @Override
    public void copy(BaseValueGroup group)
    {
        this.fromData(group.toData());
    }

    /* Application */

    /**
     * Fold every unmuted layer onto the base pose. Call after {@code base.apply},
     * which has already written the absolute runtime values this reads from.
     */
    public void apply(Form form, float tick, ReplayKeyframes base)
    {
        Set<String> current = this.collectAnimatedPaths();

        for (String path : current)
        {
            /* Reuse the cached path split; materialize the leaf on the first frame after a
             * form switch/load (every path here is non-empty, so it always wants a leaf). */
            BaseValue value = FormUtils.getValue(form, this.segments(path));

            if (value == null)
            {
                value = FormUtils.getOrCreateValue(form, path);
            }

            if (value instanceof BaseKeyframeFactoryValue<?> leaf)
            {
                this.foldPath(leaf, path, tick, base);
            }
        }

        this.clearDropped(form, base, current);
        this.applied = current;
    }

    /** The animated path pre-split into segments, cached (paths are immutable) to keep {@link #apply} allocation-free. */
    private String[] segments(String path)
    {
        return this.segmentCache.computeIfAbsent(path, (p) -> p.split(FormUtils.PATH_SEPARATOR));
    }

    /** Union of the non-empty channel paths across every unmuted layer. */
    private Set<String> collectAnimatedPaths()
    {
        Set<String> paths = new HashSet<>();

        for (ReplayLayer layer : this.list)
        {
            if (layer.isMuted())
            {
                continue;
            }

            for (Map.Entry<String, KeyframeChannel> entry : layer.keyframes.channels.entrySet())
            {
                if (!entry.getValue().isEmpty())
                {
                    paths.add(entry.getKey());
                }
            }
        }

        return paths;
    }

    private <T> void foldPath(BaseKeyframeFactoryValue<T> leaf, String path, float tick, ReplayKeyframes base)
    {
        IKeyframeFactory<T> factory = leaf.getFactory();

        if (!factory.isAdditive())
        {
            return;
        }

        /* Start from the base-absolute value this frame: the runtime the base
         * cluster just wrote if it drives this path, else the static value. Never
         * the accumulated runtime, so the offsets don't compound across frames. */
        T current = base.isAnimated(path) ? leaf.getRuntimeValue() : null;
        T value = factory.copy(current != null ? current : leaf.getOriginalValue());

        for (ReplayLayer layer : this.list)
        {
            if (layer.isMuted())
            {
                continue;
            }

            KeyframeChannel<T> channel = layer.keyframes.get(path);

            if (channel != null && !channel.isEmpty() && channel.getFactory() == factory)
            {
                value = factory.add(value, channel.interpolate(tick, factory.createEmpty()), layer.getWeight());
            }
        }

        leaf.setRuntimeValue(value);
    }

    /**
     * Write the composite for one property from a live gizmo value. If
     * {@code liveLayer} is set, {@code overlay} is that layer's offset and the
     * base is interpolated; if it is null, {@code overlay} is the live base and
     * every unmuted layer is still folded on top. Either way the rest of the
     * composite stays, instead of runtime being replaced by the edited value.
     */
    public <T> void applyLive(BaseKeyframeFactoryValue<T> leaf, String path, float tick, ReplayKeyframes base, ReplayLayer liveLayer, T overlay)
    {
        IKeyframeFactory<T> factory = leaf.getFactory();

        if (!factory.isAdditive())
        {
            leaf.setRuntimeValue(overlay);

            return;
        }

        T value = liveLayer == null ? factory.copy(overlay) : this.baseValue(leaf, path, tick, base);
        boolean folded = false;

        for (ReplayLayer layer : this.list)
        {
            if (layer.isMuted())
            {
                continue;
            }

            T delta = null;

            if (layer == liveLayer)
            {
                delta = overlay;
            }
            else
            {
                KeyframeChannel<T> channel = layer.keyframes.get(path);

                if (channel != null && !channel.isEmpty() && channel.getFactory() == factory)
                {
                    delta = channel.interpolate(tick, factory.createEmpty());
                }
            }

            if (delta != null)
            {
                value = factory.add(value, delta, layer.getWeight());
                folded = true;
            }
        }

        /* No layers to fold: keep the live object itself so a static base edit
         * is not trapped behind a stale runtime copy. */
        leaf.setRuntimeValue(liveLayer == null && !folded ? overlay : value);
    }

    private <T> T baseValue(BaseKeyframeFactoryValue<T> leaf, String path, float tick, ReplayKeyframes base)
    {
        IKeyframeFactory<T> factory = leaf.getFactory();
        KeyframeChannel<T> channel = base.get(path);

        if (channel != null && !channel.isEmpty() && channel.getFactory() == factory)
        {
            return factory.copy(channel.interpolate(tick, leaf.getOriginalValue()));
        }

        return factory.copy(leaf.getOriginalValue());
    }

    /**
     * Revert properties this stack drove last frame but no longer does. The base
     * cluster manages its own paths, so those are left alone.
     */
    private void clearDropped(Form form, ReplayKeyframes base, Set<String> current)
    {
        for (String path : this.applied)
        {
            if (current.contains(path) || base.isAnimated(path))
            {
                continue;
            }

            if (FormUtils.getValue(form, path) instanceof BaseKeyframeFactoryValue<?> leaf && leaf.getRuntimeValue() != null)
            {
                leaf.setRuntimeValue(null);
            }
        }
    }
}
