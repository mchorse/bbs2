package mchorse.bbs_mod.film;

import mchorse.bbs_mod.settings.values.IValueListener;
import mchorse.bbs_mod.settings.values.core.ValueList;
import mchorse.bbs_mod.utils.CollectionUtils;

public class Markers extends ValueList<Marker>
{
    public Markers(String id)
    {
        super(id);
    }

    public Marker getMarker(int tick)
    {
        for (Marker marker : this.list)
        {
            if (marker.tick.get() == tick)
            {
                return marker;
            }
        }

        return null;
    }

    public Marker addMarker(int tick)
    {
        Marker marker = new Marker(String.valueOf(this.list.size()));

        marker.tick.set(tick);

        this.preNotify(IValueListener.FLAG_UNMERGEABLE);
        this.add(marker);
        this.postNotify(IValueListener.FLAG_UNMERGEABLE);

        return marker;
    }

    public void remove(Marker marker)
    {
        int index = CollectionUtils.getIndex(this.list, marker);

        if (CollectionUtils.inRange(this.list, index))
        {
            this.preNotify(IValueListener.FLAG_UNMERGEABLE);
            this.list.remove(index);
            this.sync();
            this.postNotify(IValueListener.FLAG_UNMERGEABLE);
        }
    }

    @Override
    protected Marker create(String id)
    {
        return new Marker(id);
    }
}