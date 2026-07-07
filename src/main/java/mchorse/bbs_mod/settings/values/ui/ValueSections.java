package mchorse.bbs_mod.settings.values.ui;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.settings.values.base.BaseValue;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Persists a map of identifier to boolean flag. Used to remember the open/closed state of
 * collapsible {@link mchorse.bbs_mod.ui.framework.elements.UISection}s across sessions: each
 * section is keyed by a stable id and only the ones the user has actually toggled get an entry
 * (untouched sections fall back to their code default).
 *
 * <p>Registered invisibly in the settings, so every toggle saves off the main thread through the
 * regular settings pipeline without showing up in the settings UI. The backing map is concurrent
 * because the settings thread serializes it ({@link #toData()}) while the UI thread mutates it.</p>
 */
public class ValueSections extends BaseValue
{
    private final Map<String, Boolean> states = new ConcurrentHashMap<>();

    public ValueSections(String id)
    {
        super(id);
    }

    public boolean get(String id, boolean fallback)
    {
        Boolean value = this.states.get(id);

        return value == null ? fallback : value;
    }

    public void set(String id, boolean value)
    {
        Boolean current = this.states.get(id);

        /* Skip the write (and the save it would trigger) when nothing actually changes, e.g. when a
         * rebuilt section restores the state it already had. */
        if (current != null && current == value)
        {
            return;
        }

        this.preNotify();
        this.states.put(id, value);
        this.postNotify();
    }

    @Override
    public BaseType toData()
    {
        MapType map = new MapType();

        for (Map.Entry<String, Boolean> entry : this.states.entrySet())
        {
            map.putBool(entry.getKey(), entry.getValue());
        }

        return map;
    }

    @Override
    public void fromData(BaseType data)
    {
        this.states.clear();

        if (!data.isMap())
        {
            return;
        }

        MapType map = data.asMap();

        for (String key : map.keys())
        {
            this.states.put(key, map.getBool(key));
        }
    }
}
