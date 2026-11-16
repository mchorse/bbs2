package mchorse.bbs_mod.film.replays;

import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.base.BaseValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueList;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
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

    private static boolean drives(KeyframeChannel<?> channel, IKeyframeFactory<?> factory)
    {
        return channel != null && !channel.isEmpty() && channel.getFactory() == factory;
    }

    private static <T> T blendLayer(IKeyframeFactory<T> factory, T value, ReplayLayer layer, T layerValue, float tick)
    {
        float weight = layer.getWeight(tick);

        return layer.isOverride() ? factory.blend(value, layerValue, weight) : factory.add(value, layerValue, weight);
    }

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

    /**
     * Switch a layer between additive and override. Its keys are converted so the
     * composite stays the same at every key; between keys it can change, because
     * offsets and absolute values interpolate differently.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void setOverride(ReplayLayer layer, boolean override, Form form, ReplayKeyframes base)
    {
        if (layer.isOverride() == override)
        {
            return;
        }

        BaseValue.edit(layer, (l) ->
        {
            for (Map.Entry<String, KeyframeChannel> entry : l.keyframes.channels.entrySet())
            {
                if (form != null && FormUtils.getOrCreateValue(form, entry.getKey()) instanceof BaseKeyframeFactoryValue leaf && leaf.getFactory().isAdditive())
                {
                    this.convertChannel(leaf, entry.getKey(), entry.getValue(), l, override, base);
                }
            }

            l.override.set(override);
        });
    }

    private <T> void convertChannel(BaseKeyframeFactoryValue<T> leaf, String path, KeyframeChannel<T> channel, ReplayLayer layer, boolean override, ReplayKeyframes base)
    {
        IKeyframeFactory<T> factory = leaf.getFactory();

        if (channel.getFactory() != factory)
        {
            return;
        }

        for (Keyframe<T> keyframe : channel.getKeyframes())
        {
            T below = this.evaluate(leaf, path, keyframe.getTick(), base, layer);

            keyframe.setValue(override ? factory.add(below, keyframe.getValue(), 1F) : factory.difference(keyframe.getValue(), below));
        }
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

            if (drives(channel, factory))
            {
                value = blendLayer(factory, value, layer, channel.interpolate(tick, factory.createEmpty()), tick);
            }
        }

        leaf.setRuntimeValue(value);
    }

    /**
     * Write the composite for one property from a live gizmo value. If
     * {@code liveLayer} is set, {@code overlay} is that layer's value and the
     * base is interpolated; if it is null, {@code overlay} is the live base and
     * every unmuted layer is still folded on top. Either way the rest of the
     * composite stays, instead of runtime being replaced by the edited value.
     */
    public <T> void applyLive(BaseKeyframeFactoryValue<T> leaf, String path, float tick, ReplayKeyframes base, ReplayLayer liveLayer, T overlay)
    {
        IKeyframeFactory<T> factory = leaf.getFactory();
        boolean driven = drives(base.get(path), factory);

        if (!factory.isAdditive())
        {
            leaf.setRuntimeValue(driven ? overlay : null);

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

            T layerValue = null;

            if (layer == liveLayer)
            {
                layerValue = overlay;
            }
            else
            {
                KeyframeChannel<T> channel = layer.keyframes.get(path);

                if (drives(channel, factory))
                {
                    layerValue = channel.interpolate(tick, factory.createEmpty());
                }
            }

            if (layerValue != null)
            {
                value = blendLayer(factory, value, layer, layerValue, tick);
                folded = true;
            }
        }

        if (!driven && !folded)
        {
            /* Apply never revisits a path that nothing drives, so a pin there would outlive
             * the edit and hide later static changes (undo swaps the value instance). The
             * composite is the static value itself, so no pin is needed. */
            leaf.setRuntimeValue(null);
        }
        else
        {
            /* No layers to fold: keep the live object itself so the edit is not trapped
             * behind a runtime copy. */
            leaf.setRuntimeValue(liveLayer == null && !folded ? overlay : value);
        }
    }

    /**
     * The composite of the base and every unmuted layer below {@code stop} (every
     * layer when it is null), read from the channels instead of this frame's runtime.
     */
    public <T> T evaluate(BaseKeyframeFactoryValue<T> leaf, String path, float tick, ReplayKeyframes base, ReplayLayer stop)
    {
        IKeyframeFactory<T> factory = leaf.getFactory();
        T value = this.baseValue(leaf, path, tick, base);

        if (!factory.isAdditive())
        {
            return value;
        }

        for (ReplayLayer layer : this.list)
        {
            if (layer == stop)
            {
                break;
            }

            KeyframeChannel<T> channel = layer.keyframes.get(path);

            if (!layer.isMuted() && drives(channel, factory))
            {
                value = blendLayer(factory, value, layer, channel.interpolate(tick, factory.createEmpty()), tick);
            }
        }

        return value;
    }

    /**
     * How much a change of the edited value (the base when {@code edited} is null)
     * changes the composite at {@code path}: the layer's own weight, reduced by every
     * override above it that drives the path. Layers only add or lerp, so the
     * composite is always {@code offset + gain * value}.
     */
    public float gain(String path, float tick, IKeyframeFactory<?> factory, ReplayLayer edited)
    {
        if (!factory.isAdditive())
        {
            return 1F;
        }

        float gain = 1F;
        boolean above = edited == null;

        if (edited != null)
        {
            gain = edited.isMuted() ? 0F : edited.getWeight(tick);
        }

        for (ReplayLayer layer : this.list)
        {
            if (layer == edited)
            {
                above = true;
            }
            else if (above && !layer.isMuted() && layer.isOverride() && drives(layer.keyframes.get(path), factory))
            {
                gain *= 1F - layer.getWeight(tick);
            }
        }

        return gain;
    }

    private <T> T baseValue(BaseKeyframeFactoryValue<T> leaf, String path, float tick, ReplayKeyframes base)
    {
        IKeyframeFactory<T> factory = leaf.getFactory();
        KeyframeChannel<T> channel = base.get(path);

        if (drives(channel, factory))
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
