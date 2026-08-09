package mchorse.bbs_mod.forms.structure;

import java.util.HashMap;
import java.util.Map;

public final class StructureRenderers
{
    public static final Map<String, StructureRenderer> STRUCTURES = new HashMap<>();

    private StructureRenderers()
    {}

    public static StructureRenderer ensureLoaded(String name)
    {
        if (name == null || name.isEmpty())
        {
            return null;
        }

        long modified = StructureLoader.getLastModified(name);
        StructureRenderer renderer = STRUCTURES.get(name);

        if (modified <= 0L)
        {
            if (renderer != null)
            {
                renderer.delete();
                STRUCTURES.remove(name);
            }

            return null;
        }

        if (renderer != null && renderer.status == StructureStatus.LOADED && renderer.lastModified == modified)
        {
            return renderer;
        }

        StructureData data = StructureLoader.load(name);

        if (data == null)
        {
            if (renderer != null)
            {
                renderer.delete();
                STRUCTURES.remove(name);
            }

            return null;
        }

        if (renderer != null)
        {
            renderer.delete();
        }

        renderer = new StructureRenderer(data, modified);
        STRUCTURES.put(name, renderer);

        return renderer;
    }

    public static void reloadStructures()
    {
        cleanUp();
    }

    public static void cleanUp()
    {
        for (StructureRenderer renderer : STRUCTURES.values())
        {
            renderer.delete();
        }

        STRUCTURES.clear();
    }
}
