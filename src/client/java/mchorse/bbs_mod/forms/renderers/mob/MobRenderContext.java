package mchorse.bbs_mod.forms.renderers.mob;

import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import mchorse.bbs_mod.utils.pose.Pose;
import mchorse.bbs_mod.utils.pose.PoseTransform;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.Entity;

import java.util.IdentityHashMap;
import java.util.Map;

public class MobRenderContext
{
    private static MobRenderContext current;

    private final MobRig rig;
    private final Pose pose;
    private final Entity entity;
    private final Map<ModelRenderer, Transform> saved = new IdentityHashMap<>();

    private StencilMap stencilMap;
    private MobRenderContext previous;

    public static MobRenderContext current()
    {
        return current;
    }

    public static MobRenderContext push(Entity entity, MobRig rig, Pose pose)
    {
        MobRenderContext context = new MobRenderContext(entity, rig, pose);

        context.previous = current;
        current = context;

        return context;
    }

    private MobRenderContext(Entity entity, MobRig rig, Pose pose)
    {
        this.entity = entity;
        this.rig = rig;
        this.pose = pose;
    }

    public MobRig rig()
    {
        return this.rig;
    }

    public MobRenderContext picking(StencilMap stencilMap)
    {
        this.stencilMap = stencilMap;

        return this;
    }

    public boolean isPicking()
    {
        return this.stencilMap != null;
    }

    public PoseTransform getTransform(ModelRenderer part)
    {
        return this.rig == null || this.pose == null ? null : this.rig.resolve(this.pose, this.rig.name(part));
    }

    public boolean needsPartRendering()
    {
        if (this.isPicking())
        {
            return true;
        }

        for (PoseTransform transform : this.pose.transforms.values())
        {
            if (transform.color.getARGBColor() != -1 || transform.lighting != 0F)
            {
                return true;
            }
        }

        return false;
    }

    public int partLight(ModelRenderer part)
    {
        if (this.rig == null || this.stencilMap == null || !this.stencilMap.increment)
        {
            return 0;
        }

        int index = this.rig.index(part);

        return index < 0 ? 0 : index + 1;
    }

    public void applyPose(Entity entity)
    {
        if (this.entity != entity || this.rig == null || this.pose == null || !this.saved.isEmpty())
        {
            return;
        }

        MobPoseApplier.apply(this.rig, this.pose, this.saved);
    }

    public void restorePose(Entity entity)
    {
        if (this.entity == entity)
        {
            MobPoseApplier.restore(this.saved);
        }
    }

    public void pop()
    {
        MobPoseApplier.restore(this.saved);

        current = this.previous;
        this.previous = null;
    }
}
