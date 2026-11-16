package mchorse.bbs_mod.film.replays;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.states.StateProperties;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.base.BaseValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import mchorse.bbs_mod.utils.pose.PoseTransform;
import mchorse.bbs_mod.utils.pose.Transform;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class ReplayKeyframes extends ValueGroup
{
    private static final String LEGACY_POSE_BONES = "pose.bones.";
    private static final String LEGACY_MATERIAL_TEXTURES = "texture.materials.";
    private static final String LEGACY_WIND_CONTROLS = "wind_controls";

    private final boolean persistEmptyChannels;
    private final Map<String, String[]> segmentCache = new HashMap<>();
    private final Set<String> applied = new HashSet<>();

    public final Map<String, KeyframeChannel> channels = new HashMap<>();
    public final KeyframeSections sections = new KeyframeSections("sections");

    private static String normalizeKey(String key)
    {
        key = key.replace(LEGACY_POSE_BONES, "pose" + FormUtils.PATH_SEPARATOR);
        key = key.replace(LEGACY_MATERIAL_TEXTURES, "material_textures" + FormUtils.PATH_SEPARATOR);
        key = key.replace(LEGACY_WIND_CONTROLS, "wind_control");

        return key;
    }

    public ReplayKeyframes(String id)
    {
        this(id, false);
    }

    public ReplayKeyframes(String id, boolean persistEmptyChannels)
    {
        super(id);

        this.persistEmptyChannels = persistEmptyChannels;
        this.add(this.sections);
    }

    /* Channels */

    public KeyframeChannel get(String path)
    {
        return this.channels.get(path);
    }

    @Override
    public BaseValue getChild(String id)
    {
        return this.sections.getId().equals(id) ? this.sections : super.getChild(id);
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

        this.clearDropped(root);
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

    /**
     * Revert properties whose channel is gone since the last apply. Undo/redo replace
     * the channels through {@link #fromData}, which can't reach the form.
     */
    private void clearDropped(Form root)
    {
        if (this.applied.equals(this.channels.keySet()))
        {
            return;
        }

        for (String path : this.applied)
        {
            if (!this.channels.containsKey(path))
            {
                this.clearRuntime(root, path);
            }
        }

        this.applied.clear();
        this.applied.addAll(this.channels.keySet());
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

        for (KeyframeSection section : this.sections.getList())
        {
            section.start.set(section.getStart() + tick);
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
            return this.persistEmptyChannels || !channel.isEmpty();
        }

        if (value instanceof KeyframeSections list)
        {
            return !list.getList().isEmpty();
        }

        return super.canPersist(value);
    }

    @Override
    public void fromData(BaseType data)
    {
        this.removeAll();
        this.channels.clear();
        this.segmentCache.clear();
        this.add(this.sections);

        if (!data.isMap())
        {
            this.sections.fromData(new ListType());

            return;
        }

        MapType map = data.asMap();

        if (map.has("sections"))
        {
            this.sections.fromData(map.get("sections"));
        }
        else
        {
            this.sections.fromData(new ListType());
        }

        for (String key : map.keys())
        {
            if (key.equals("sections"))
            {
                continue;
            }

            MapType channelData = map.getMap(key);

            if (channelData.isEmpty())
            {
                continue;
            }

            String normalized = normalizeKey(key);
            KeyframeChannel channel = new KeyframeChannel(normalized, null);

            channel.fromData(channelData);

            if (normalized.endsWith("lighting") && channel.getFactory() == KeyframeFactories.BOOLEAN)
            {
                KeyframeChannel converted = new KeyframeChannel(normalized, KeyframeFactories.FLOAT);

                for (Object o : channel.getKeyframes())
                {
                    Keyframe kf = (Keyframe) o;
                    Boolean value = (Boolean) kf.getValue();
                    Keyframe newKf = new Keyframe(kf.getId(), KeyframeFactories.FLOAT, kf.getTick(), value ? 1F : 0F);

                    newKf.copyOverExtra(kf);
                    converted.add(newKf);
                }

                converted.sort();
                channel = converted;
            }

            if (channel.getFactory() == KeyframeFactories.TRANSFORM && StateProperties.parseBoneKey(normalized) != null)
            {
                KeyframeChannel converted = new KeyframeChannel(normalized, KeyframeFactories.POSE_TRANSFORM);

                for (Object o : channel.getKeyframes())
                {
                    Keyframe kf = (Keyframe) o;
                    Object value = kf.getValue();
                    PoseTransform poseTransform = new PoseTransform();

                    if (value instanceof Transform transform)
                    {
                        poseTransform.copy(transform);
                    }

                    Keyframe newKf = new Keyframe(kf.getId(), KeyframeFactories.POSE_TRANSFORM, kf.getTick(), poseTransform);

                    newKf.copyOverExtra(kf);
                    converted.add(newKf);
                }

                converted.sort();
                channel = converted;
            }

            if (channel.getFactory() != null)
            {
                this.channels.put(normalized, channel);
                this.add(channel);
            }
        }
    }
}
