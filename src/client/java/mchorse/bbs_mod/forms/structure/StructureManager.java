package mchorse.bbs_mod.forms.structure;

import java.util.HashMap;
import java.util.Map;

public class StructureManager
{
    public final Map<String, StructureRenderer> structures = new HashMap<>();

    public StructureRenderer get(String name)
    {
        if (name == null || name.isEmpty())
        {
            return null;
        }

        long modified = StructureLoader.getLastModified(name);
        StructureRenderer renderer = this.structures.get(name);

        if (modified <= 0L)
        {
            if (renderer != null)
            {
                renderer.delete();
                this.structures.remove(name);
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
                this.structures.remove(name);
            }

            return null;
        }

        if (renderer != null)
        {
            renderer.delete();
        }

        renderer = new StructureRenderer(data, modified);
        this.structures.put(name, renderer);

        return renderer;
    }

    public void reload()
    {
        this.delete();
    }

    public void invalidateMeshes()
    {
        for (StructureRenderer renderer : this.structures.values())
        {
            renderer.invalidateMeshes();
        }
    }

    public void delete()
    {
        for (StructureRenderer renderer : this.structures.values())
        {
            renderer.delete();
        }

        this.structures.clear();
    }
}
