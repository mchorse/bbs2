package mchorse.bbs_mod.forms.renderers.mob;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.model.EntityModel;

public class MobRigs
{
    private static final Map<EntityModel, MobRig> CACHE = new WeakHashMap<>();

    public static MobRig of(EntityModel model)
    {
        if (model == null)
        {
            return null;
        }

        return CACHE.computeIfAbsent(model, MobRig::new);
    }

    public static void clear()
    {
        CACHE.clear();
    }
}
