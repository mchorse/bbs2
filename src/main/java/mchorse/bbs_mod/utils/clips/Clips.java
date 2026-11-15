package mchorse.bbs_mod.utils.clips;

import mchorse.bbs_mod.camera.clips.ClipFactoryData;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.factory.IFactory;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class Clips extends ValueGroup
{
    private List<Clip> clips = new ArrayList<>();
    private IFactory<Clip, ClipFactoryData> factory;

    public Clips(String id, IFactory<Clip, ClipFactoryData> factory)
    {
        super(id);

        this.factory = factory;
    }

    public IFactory<Clip, ClipFactoryData> getFactory()
    {
        return this.factory;
    }

    public int findFreeLayer(Clip clip)
    {
        int layer = clip.layer.get();

        main: while (true)
        {
            for (Clip newClip : this.clips)
            {
                if (layer == newClip.layer.get() && clip.isInside(newClip))
                {
                    layer += 1;

                    continue main;
                }
            }

            break;
        }

        return layer;
    }

    public void sortLayers()
    {
        for (Clip clip : this.clips)
        {
            clip.layer.set(0);
        }

        for (Clip clip : this.clips)
        {
            for (Clip otherClip : this.clips)
            {
                if (clip == otherClip)
                {
                    continue;
                }

                boolean sameLayer = clip.layer.get() == otherClip.layer.get();
                boolean intersects = clip.isInside(otherClip);

                if (sameLayer && intersects)
                {
                    otherClip.layer.set(otherClip.layer.get() + 1);
                }
            }
        }
    }

    public int getTopLayer()
    {
        int layer = 0;

        for (Clip clip : this.clips)
        {
            layer = Math.max(layer, clip.layer.get());
        }

        return layer;
    }

    /**
     * Calculate total duration of this camera work.
     */
    public int calculateDuration()
    {
        int max = 0;

        for (Clip clip : this.clips)
        {
            max = Math.max(max, clip.tick.get() + clip.duration.get());
        }

        return max;
    }

    public Clip get(int index)
    {
        return index >= 0 && index < this.clips.size() ? this.clips.get(index) : null;
    }

    public Clip getClipAt(int tick, int layer)
    {
        for (Clip clip : this.clips)
        {
            if (clip.isInside(tick) && clip.layer.get() == layer)
            {
                return clip;
            }
        }

        return null;
    }

    public <T extends Clip> List<T> getClips(Class<T> clazz)
    {
        List<T> clips = new ArrayList<>();

        for (Clip clip : this.clips)
        {
            if (clazz.isAssignableFrom(clip.getClass()))
            {
                clips.add(clazz.cast(clip));
            }
        }

        return clips;
    }

    public List<Clip> getClips(int tick)
    {
        return this.getClips(tick, Integer.MAX_VALUE);
    }

    public List<Clip> getClips(int tick, int maxLayer)
    {
        List<Clip> clipList = new ArrayList<>();

        for (Clip clip : this.clips)
        {
            boolean isGlobal = clip.isGlobal() && maxLayer == Integer.MAX_VALUE;

            if ((clip.isInside(tick) || isGlobal) && clip.layer.get() < maxLayer)
            {
                clipList.add(clip);
            }
        }

        clipList.sort(Comparator.comparingInt((a) -> a.layer.get()));

        return clipList;
    }

    /**
     * Get index of a given clip.
     *
     * @return index of a clip in the thing
     */
    public int getIndex(Clip clip)
    {
        return this.clips.indexOf(clip);
    }

    public void addClip(Clip clip)
    {
        this.preNotify();

        this.clips.add(clip);
        this.sync();

        this.postNotify();
    }

    public void remove(Clip clip)
    {
        this.preNotify();

        this.clips.remove(clip);
        this.sync();

        this.postNotify();
    }

    public void copyOver(Clips clips, int tick)
    {
        this.preNotify();

        this.clips.removeIf((next) -> next.tick.get() >= tick);

        for (Clip clip : clips.clips)
        {
            Clip copy = clip.copy();

            copy.tick.set(tick + copy.tick.get());
            this.addClip(copy);
        }

        this.sortLayers();
        this.sync();
        this.postNotify();
    }

    /* New value methods */

    public void sync()
    {
        this.assignUuids();
        this.removeAll();

        for (int i = 0, c = this.clips.size(); i < c; i++)
        {
            Clip clip = this.clips.get(i);

            clip.setId(String.valueOf(i));
            this.add(clip);
        }
    }

    /**
     * Give every clip a UUID that is unique within this list. The first clip keeps a
     * duplicated UUID, so pasted, duplicated and split clips get new ones.
     */
    private void assignUuids()
    {
        Set<String> used = new HashSet<>();
        List<Clip> missing = new ArrayList<>();

        for (Clip clip : this.clips)
        {
            String uuid = clip.uuid.get();

            if (uuid.isEmpty() || !used.add(uuid))
            {
                missing.add(clip);
            }
        }

        for (Clip clip : missing)
        {
            String seed = this.clips.indexOf(clip) + ":" + this.factory.toData(clip);
            String uuid = UUID.nameUUIDFromBytes(seed.getBytes(StandardCharsets.UTF_8)).toString();

            /* Not random: the server and the client load the same old film separately,
             * and both must get the same UUIDs */
            while (!used.add(uuid))
            {
                seed += "+";
                uuid = UUID.nameUUIDFromBytes(seed.getBytes(StandardCharsets.UTF_8)).toString();
            }

            clip.uuid.set(uuid);
        }
    }

    public Clip getClip(String uuid)
    {
        for (Clip clip : this.clips)
        {
            if (clip.uuid.get().equals(uuid))
            {
                return clip;
            }
        }

        return null;
    }

    public List<Clip> get()
    {
        return Collections.unmodifiableList(this.clips);
    }

    public int findNextTick(int tick)
    {
        int output = Integer.MAX_VALUE;

        for (Clip clip : this.clips)
        {
            int left = clip.tick.get() - tick;
            int right = left + clip.duration.get();

            int a = Math.max(left, 0);
            int b = Math.max(right, 0);

            if (a > 0)
            {
                output = Math.min(output, a);
            }
            else if (b > 0)
            {
                output = Math.min(output, b);
            }
        }

        return tick + (output != Integer.MAX_VALUE ? output : 0);
    }

    public int findPreviousTick(int tick)
    {
        int output = Integer.MIN_VALUE;

        for (Clip clip : this.clips)
        {
            int left = clip.tick.get() - tick;
            int right = left + clip.duration.get();

            int a = Math.min(left, -0);
            int b = Math.min(right, -0);

            if (b < -0)
            {
                output = Math.max(output, b);
            }
            else if (a < -0)
            {
                output = Math.max(output, a);
            }
        }

        return tick + (output != Integer.MIN_VALUE ? output : 0);
    }

    public void shift(float tick)
    {
        for (Clip clip : this.clips)
        {
            clip.tick.set(Math.round(clip.tick.get() + tick));
        }
    }

    /**
     * Insert {@code ticks} of empty space at {@code where}: clips starting at or after that
     * point move forward by {@code ticks}, and a clip spanning it stretches to cover the gap.
     * Clips entirely before the point are left untouched. Mirrors
     * {@link mchorse.bbs_mod.utils.keyframes.KeyframeChannel#insertSpace(int, int)} for clip tracks.
     */
    public void insertSpace(int where, int ticks)
    {
        if (ticks <= 0)
        {
            return;
        }

        BaseValue.edit(this, (group) ->
        {
            for (Clip clip : this.clips)
            {
                int start = clip.tick.get();

                if (start >= where)
                {
                    clip.tick.set(start + ticks);
                }
                else if (start + clip.duration.get() > where)
                {
                    clip.duration.set(clip.duration.get() + ticks);
                }
            }
        });
    }

    public void shift(double dx, double dy, double dz)
    {
        for (Clip clip : this.clips)
        {
            clip.shift(dx, dy, dz);
        }
    }

    /* Value implementation */

    @Override
    public BaseType toData()
    {
        ListType list = new ListType();

        for (Clip clip : this.clips)
        {
            list.add(this.factory.toData(clip));
        }

        return list;
    }

    @Override
    public void fromData(BaseType base)
    {
        this.clips.clear();

        for (BaseType type : base.asList())
        {
            if (!type.isMap())
            {
                continue;
            }

            try
            {
                Clip clip = this.factory.fromData(type.asMap());

                if (clip != null)
                {
                    this.clips.add(clip);
                }
            }
            catch (Exception e)
            {
                /* A clip failed to load; skip it (legacy formats are rejected up front) */
            }
        }

        this.sync();
    }
}