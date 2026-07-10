package mchorse.bbs_mod.film.replays;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.base.BaseValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;

import java.util.HashMap;
import java.util.Map;

/**
 * A replay's form-animation channels, keyed by form-property path. Unlike the
 * old model (a keyframe track embedded inside every form property), the
 * animation lives here on the replay, so replacing the replay's form no longer
 * discards its keyframes: channels re-bind to matching paths on the new form
 * and lie dormant otherwise (never destroyed). This mirrors how animation
 * states keep their keyframes in {@link mchorse.bbs_mod.forms.states.StateProperties}.
 *
 * <p>Every film-animatable form property is a {@link BaseKeyframeFactoryValue}
 * leaf (color, pose bones, material links, IK/physics/wind controls, target
 * anchors), so channels resolve uniformly by path via {@link FormUtils#getValue}
 * with no special pose/material grammar. Values are applied as transient runtime
 * overrides each frame (see {@link #apply}); the renderer then reads the
 * runtime-aware value the same way it always has.</p>
 */
public class ReplayKeyframes extends ValueGroup
{
    /** Channels by root-relative form-property path ({@code color}, {@code 0/pose/head}, {@code material_textures/skin}). */
    public final Map<String, KeyframeChannel> channels = new HashMap<>();

    /** Cached {@code path.split()} per channel path (the keys are immutable) so the per-frame {@link #apply} skips re-splitting. */
    private final Map<String, String[]> segmentCache = new HashMap<>();

    public ReplayKeyframes(String id)
    {
        super(id);
    }

    /* Channels */

    public KeyframeChannel get(String path)
    {
        return this.channels.get(path);
    }

    public boolean has(String path)
    {
        return this.channels.containsKey(path);
    }

    /**
     * Whether the path is animated: a channel exists and actually holds
     * keyframes (an empty channel keeps the property's static value in charge,
     * mirroring {@link BaseKeyframeFactoryValue#isAnimated()}).
     */
    public boolean isAnimated(String path)
    {
        KeyframeChannel channel = this.channels.get(path);

        return channel != null && !channel.isEmpty();
    }

    /**
     * The channel for the given form-property path, created on demand from the
     * property's factory. Returns null when the path doesn't resolve to an
     * animatable form leaf.
     */
    public KeyframeChannel getOrCreate(Form root, String path)
    {
        KeyframeChannel channel = this.channels.get(path);

        if (channel != null)
        {
            return channel;
        }

        if (FormUtils.getValue(root, path) instanceof BaseKeyframeFactoryValue<?> leaf)
        {
            return this.registerChannel(path, leaf.getFactory());
        }

        return null;
    }

    public KeyframeChannel registerChannel(String path, IKeyframeFactory factory)
    {
        KeyframeChannel channel = this.channels.get(path);

        if (channel == null)
        {
            channel = new KeyframeChannel(path, factory);

            this.channels.put(path, channel);
            this.add(channel);
        }

        return channel;
    }

    /**
     * Detach a channel, reverting the property to its static value. Its runtime
     * override is cleared first so the viewport drops the animated value right
     * away (the per-frame {@link #apply} pass only visits surviving channels).
     */
    public void removeChannel(Form root, String path)
    {
        KeyframeChannel channel = this.channels.remove(path);

        if (channel != null)
        {
            this.clearRuntime(root, path);
            this.remove(channel);
        }
    }

    /* Application */

    /**
     * Write every channel's interpolated value at the tick as its property's
     * transient runtime value; empty channels clear it. Self-healing: a property
     * whose channel emptied reverts to its static value next frame without any
     * external bookkeeping (see {@link #removeChannel} for the dropped-channel case).
     */
    public void apply(Form root, float tick)
    {
        for (Map.Entry<String, KeyframeChannel> entry : this.channels.entrySet())
        {
            String path = entry.getKey();
            KeyframeChannel channel = entry.getValue();

            /* Resolve against the live tree every frame (the shared editor form can change
             * structure underneath us) but reuse the cached path split. A non-empty channel
             * then materializes its (possibly not-yet-created) leaf so a freshly switched or
             * loaded form is driven right away — pose bones, material textures and target
             * anchors are on-demand children a new form hasn't created yet. An empty channel
             * only clears an already-materialized leaf. */
            BaseValue value = FormUtils.getValue(root, this.segments(path));

            if (value == null && !channel.isEmpty())
            {
                value = FormUtils.getOrCreateValue(root, path);
            }

            if (value instanceof BaseKeyframeFactoryValue<?> leaf)
            {
                this.applyLeaf(leaf, channel, tick);
            }
        }
    }

    /** The channel path pre-split into segments, cached (paths are immutable) to keep {@link #apply} allocation-free. */
    private String[] segments(String path)
    {
        return this.segmentCache.computeIfAbsent(path, (p) -> p.split(FormUtils.PATH_SEPARATOR));
    }

    private <T> void applyLeaf(BaseKeyframeFactoryValue<T> leaf, KeyframeChannel<T> channel, float tick)
    {
        if (channel.isEmpty())
        {
            if (leaf.getRuntimeValue() != null)
            {
                leaf.setRuntimeValue(null);
            }

            return;
        }

        T value = channel.interpolate(tick, leaf.getOriginalValue());

        /* Factories may interpolate into a shared buffer, so store a copy */
        leaf.setRuntimeValue(leaf.getFactory().copy(value));
    }

    /**
     * Clear the transient runtime value of every channel's property, reverting
     * the form to its static state. Called when playback stops.
     */
    public void reset(Form root)
    {
        for (String path : this.channels.keySet())
        {
            this.clearRuntime(root, path);
        }
    }

    private void clearRuntime(Form root, String path)
    {
        if (FormUtils.getValue(root, path) instanceof BaseKeyframeFactoryValue<?> leaf && leaf.getRuntimeValue() != null)
        {
            leaf.setRuntimeValue(null);
        }
    }

    /* Editing */

    public void shift(float tick)
    {
        for (KeyframeChannel channel : this.channels.values())
        {
            for (Object o : channel.getKeyframes())
            {
                Keyframe keyframe = (Keyframe) o;

                keyframe.setTick(keyframe.getTick() + tick);
            }
        }
    }

    /* Serialization */

    /**
     * The channels are data-driven (dynamic children), so the default group copy
     * (which only fills matching existing children) would miss them — round-trip
     * through data instead, so duplicating a replay carries its animation.
     */
    @Override
    public void copy(BaseValueGroup group)
    {
        if (group instanceof ReplayKeyframes other)
        {
            this.fromData(other.toData());
        }
    }

    @Override
    protected boolean canPersist(BaseValue value)
    {
        if (value instanceof KeyframeChannel<?> channel)
        {
            return !channel.isEmpty();
        }

        return super.canPersist(value);
    }

    @Override
    public void fromData(BaseType data)
    {
        this.removeAll();
        this.channels.clear();
        this.segmentCache.clear();

        if (!data.isMap())
        {
            return;
        }

        MapType map = data.asMap();

        for (String key : map.keys())
        {
            MapType channelData = map.getMap(key);

            if (channelData.isEmpty())
            {
                continue;
            }

            /* The channel self-describes its factory in its data, so it
             * reconstructs without needing the form (which may not be loaded) */
            KeyframeChannel channel = new KeyframeChannel(key, null);

            channel.fromData(channelData);

            if (channel.getFactory() != null)
            {
                this.channels.put(key, channel);
                this.add(channel);
            }
        }
    }
}
