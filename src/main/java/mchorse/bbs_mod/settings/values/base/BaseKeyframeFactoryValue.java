package mchorse.bbs_mod.settings.values.base;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;

/**
 * A typed leaf value that knows its keyframe factory, and can therefore host an
 * optional embedded keyframe track. Without a track it behaves (and serializes)
 * exactly like a plain static value; once a track is attached, the track's
 * interpolated value drives this property during playback while the static value
 * underneath stays untouched.
 */
public class BaseKeyframeFactoryValue <T> extends BaseValueBasic<T>
{
    public static final String TRACK_ID = "track";

    /**
     * Reserved wrapper key for the animated serialization form. No keyframe
     * factory emits a map with a "$"-prefixed key, so a map that contains this
     * key can only be the {value, track} wrapper.
     */
    private static final String ANIMATED_KEY = "$anim";
    private static final String VALUE_KEY = "v";

    private final IKeyframeFactory<T> factory;

    private KeyframeChannel<T> track;

    public BaseKeyframeFactoryValue(String id, IKeyframeFactory<T> factory, T value)
    {
        super(id, value);

        this.factory = factory;
    }

    public IKeyframeFactory<T> getFactory()
    {
        return this.factory;
    }

    /* Embedded track */

    public KeyframeChannel<T> getTrack()
    {
        return this.track;
    }

    public boolean hasTrack()
    {
        return this.track != null;
    }

    /**
     * A property is animated only when its track exists and actually has
     * keyframes. An empty track keeps the static value in charge.
     */
    public boolean isAnimated()
    {
        return this.track != null && !this.track.isEmpty();
    }

    /**
     * Attach a keyframe track to this property (idempotent). Attaching is a
     * structural change, so it goes through pre/post notifications for undo
     * and syncing to pick it up.
     */
    public KeyframeChannel<T> createTrack()
    {
        if (this.track == null)
        {
            this.preNotify();
            this.track = new KeyframeChannel<>(TRACK_ID, this.factory);
            this.track.setParent(this);
            this.postNotify();
        }

        return this.track;
    }

    /**
     * Detach the track, reverting this property to its static value.
     */
    public void removeTrack()
    {
        if (this.track != null)
        {
            this.preNotify();
            this.track.setParent(null);
            this.track = null;
            this.postNotify();
        }
    }

    /**
     * Silently restore the default value and detach the track. Owners whose
     * serialized form omits default-valued properties call this before
     * re-reading data into a live instance, so what the data leaves out resets
     * instead of keeping stale values. No notifications — this runs inside
     * fromData, whose callers already wrap the change.
     */
    public void resetToDefault()
    {
        if (this.track != null)
        {
            this.track.setParent(null);
            this.track = null;
        }

        T defaultValue = this.getDefaultValue();

        this.value = defaultValue == null ? null : this.factory.copy(defaultValue);
    }

    /**
     * Evaluate this property at a tick: the track's interpolated value when
     * animated, the regular value otherwise.
     */
    public T evaluateAt(float tick)
    {
        if (this.isAnimated())
        {
            return this.track.interpolate(tick, this.value);
        }

        return this.get();
    }

    @Override
    public BaseValue getChild(String id)
    {
        if (TRACK_ID.equals(id))
        {
            return this.track;
        }

        return null;
    }

    @Override
    public boolean equals(Object obj)
    {
        if (obj instanceof BaseKeyframeFactoryValue<?> property && property.factory == this.factory)
        {
            if (!this.factory.compare(this.value, property.value))
            {
                return false;
            }

            /* ValueList.equals can't take null, so compare track presence first */
            if (this.track == null || property.track == null)
            {
                return this.track == property.track;
            }

            return this.track.equals(property.track);
        }

        return super.equals(obj);
    }

    @Override
    public BaseType toData()
    {
        /* An empty track doesn't drive anything, so it serializes compactly as
         * if there were no track at all — keeping saves free of dead wrappers */
        if (this.isAnimated())
        {
            MapType wrapper = new MapType();
            MapType anim = new MapType();

            anim.put(VALUE_KEY, this.factory.toData(this.value));
            anim.put(TRACK_ID, this.track.toData());
            wrapper.put(ANIMATED_KEY, anim);

            return wrapper;
        }

        return this.factory.toData(this.value);
    }

    @Override
    public void fromData(BaseType data)
    {
        this.track = null;

        if (data.isMap() && data.asMap().has(ANIMATED_KEY))
        {
            MapType anim = data.asMap().getMap(ANIMATED_KEY);

            this.readValueData(anim.get(VALUE_KEY));

            if (anim.has(TRACK_ID))
            {
                KeyframeChannel<T> track = new KeyframeChannel<>(TRACK_ID, this.factory);

                track.setParent(this);
                track.fromData(anim.get(TRACK_ID));

                this.track = track;
            }
        }
        else
        {
            this.readValueData(data);
        }
    }

    /**
     * Deserialize just the static value portion. Subclasses that must preserve
     * their value's instance identity (in-place mutable values like camera
     * points/angles) override this instead of fromData, keeping the animated
     * wrapper handling in one place.
     */
    protected void readValueData(BaseType data)
    {
        this.value = this.factory.fromData(data);
    }
}
