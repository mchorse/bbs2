package mchorse.bbs_mod.forms.renderers.utils;

import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.renderers.FormRenderer;

import java.util.IdentityHashMap;
import java.util.Map;

public final class FrameMatrixCache
{
    private static int depth;
    private static final Map<IEntity, Entry> ENTRIES = new IdentityHashMap<>();

    private FrameMatrixCache()
    {}

    public static void begin()
    {
        depth += 1;
    }

    public static void end()
    {
        depth -= 1;

        if (depth <= 0)
        {
            depth = 0;
            ENTRIES.clear();
        }
    }

    public static MatrixCache collect(FormRenderer renderer, IEntity entity, float transition)
    {
        if (depth <= 0 || entity == null)
        {
            return renderer.collectMatrices(entity, transition);
        }

        Entry entry = ENTRIES.get(entity);

        if (entry != null && entry.transition == transition)
        {
            return entry.cache;
        }

        MatrixCache cache = renderer.collectMatrices(entity, transition);

        if (entry == null)
        {
            entry = new Entry();
            ENTRIES.put(entity, entry);
        }

        entry.transition = transition;
        entry.cache = cache;

        return cache;
    }

    private static final class Entry
    {
        private float transition;
        private MatrixCache cache;
    }
}
