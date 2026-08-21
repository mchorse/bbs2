package mchorse.bbs_mod.camera.clips.modifiers;

import mchorse.bbs_mod.camera.clips.CameraClip;
import mchorse.bbs_mod.camera.clips.CameraClipContext;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.utils.clips.ClipContext;

import java.util.Collections;
import java.util.List;

public abstract class EntityClip extends CameraClip
{
    public final ValueInt selector = new ValueInt("selector", -1);
    public final ValueDouble x = new ValueDouble("x", 0D);
    public final ValueDouble y = new ValueDouble("y", 0D);
    public final ValueDouble z = new ValueDouble("z", 0D);

    public EntityClip()
    {
        super();

        this.add(this.selector);
        this.add(this.x);
        this.add(this.y);
        this.add(this.z);
    }

    public List<IEntity> getEntities(ClipContext context)
    {
        int index = this.selector.get();

        if (context instanceof CameraClipContext cameraClipContext && index >= 0)
        {
            if (cameraClipContext.entities.containsKey(index))
            {
                return Collections.singletonList(cameraClipContext.entities.get(index));
            }
        }

        return Collections.emptyList();
    }
}
