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
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

import java.util.HashMap;
import java.util.Map;

public class ReplayKeyframes extends ValueGroup
{
    private final Map<String, String[]> segmentCache = new HashMap<>();

    public final Map<String, KeyframeChannel> channels = new HashMap<>();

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

    public boolean isAnimated(String path)
    {
        KeyframeChannel channel = this.channels.get(path);

        return channel != null && !channel.isEmpty();
    }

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
            this.preNotify();
            channel = new KeyframeChannel(path, factory);

            this.channels.put(path, channel);
            this.add(channel);
            this.postNotify();
        }

        return channel;
    }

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

    public void apply(Form root, float tick)
    {
        for (Map.Entry<String, KeyframeChannel> entry : this.channels.entrySet())
        {
            String path = entry.getKey();
            KeyframeChannel channel = entry.getValue();

            BaseValue value = FormUtils.getValue(root, this.segments(path));

            if (value == null && !channel.isEmpty())
            {
                value = FormUtils.getOrCreateValue(root, path);
            }

            if (value instanceof BaseKeyframeFactoryValue<?> kfValue)
            {
                this.applyValue(kfValue, channel, tick);
            }
        }
    }

    private String[] segments(String path)
    {
        return this.segmentCache.computeIfAbsent(path, (p) -> p.split(FormUtils.PATH_SEPARATOR));
    }

    private <T> void applyValue(BaseKeyframeFactoryValue<T> kvValue, KeyframeChannel<T> channel, float tick)
    {
        if (channel.getFactory() != kvValue.getFactory())
        {
            KeyframeFactories.LOGGER.warn("Ignored keyframe channel \"{}\": factory does not match property", channel.getId());

            return;
        }

        if (channel.isEmpty())
        {
            if (kvValue.getRuntimeValue() != null)
            {
                kvValue.setRuntimeValue(null);
            }

            return;
        }

        T value = channel.interpolate(tick, kvValue.getOriginalValue());

        kvValue.setRuntimeValue(kvValue.getFactory().copy(value));
    }

    public void reset(Form root)
    {
        for (String path : this.channels.keySet())
        {
            this.clearRuntime(root, path);
        }
    }

    private void clearRuntime(Form root, String path)
    {
        if (FormUtils.getValue(root, path) instanceof BaseKeyframeFactoryValue<?> kfValue && kfValue.getRuntimeValue() != null)
        {
            kfValue.setRuntimeValue(null);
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
