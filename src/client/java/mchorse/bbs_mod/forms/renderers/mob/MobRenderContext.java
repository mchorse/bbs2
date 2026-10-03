package mchorse.bbs_mod.forms.renderers.mob;

import com.mojang.blaze3d.vertex.VertexConsumer;
import mchorse.bbs_mod.graphics.BBSNativeDraw;
import mchorse.bbs_mod.utils.pose.Pose;
import mchorse.bbs_mod.utils.pose.PoseTransform;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.EntityRenderState;

import java.util.IdentityHashMap;
import java.util.Map;

public class MobRenderContext implements BBSNativeDraw.Scope
{
    private static MobRenderContext current;

    private final MobRig rig;
    private final Pose pose;
    private final EntityRenderState state;
    private final boolean picking;
    private final boolean increment;
    private final Map<ModelPart, Transform> saved = new IdentityHashMap<>();
    private final MobRenderContext previous;
    private MobRig activeRig;
    private ModelPart activePart;
    private boolean closed;

    public static MobRenderContext current()
    {
        return current;
    }

    public static MobRenderContext push(EntityRenderState state, MobRig rig, Pose pose, boolean picking, boolean increment)
    {
        MobRenderContext context = new MobRenderContext(state, rig, pose, picking, increment);

        current = context;

        return context;
    }

    private MobRenderContext(EntityRenderState state, MobRig rig, Pose pose, boolean picking, boolean increment)
    {
        this.state = state;
        this.rig = rig;
        this.pose = pose;
        this.picking = picking;
        this.increment = increment;
        this.previous = current;
    }

    public MobRig rig()
    {
        return this.rig;
    }

    public boolean isPicking()
    {
        return this.picking;
    }

    public ModelPart selectPart(ModelPart part)
    {
        ModelPart previous = this.activePart;

        this.activePart = part;

        return previous;
    }

    public PoseTransform getTransform(ModelPart part)
    {
        return this.activeRig == null || this.pose == null ? null : this.activeRig.resolve(this.pose, this.activeRig.name(part));
    }

    public int partLight()
    {
        if (this.rig == null || this.activeRig == null || !this.increment || this.activePart == null)
        {
            return 0;
        }

        String bone = this.activeRig.name(this.activePart);
        int index = this.rig.index(this.rig.part(bone));

        return index < 0 ? 0 : index + 1;
    }

    public void applyPose(Model<?> model, Object state)
    {
        this.restorePose();

        if (this.state == state && model instanceof EntityModel<?> entityModel)
        {
            this.activeRig = MobRigs.of(entityModel);
            MobPoseApplier.apply(this.activeRig, this.pose, this.saved);
        }
    }

    public void restorePose()
    {
        MobPoseApplier.restore(this.saved);
        this.activeRig = null;
        this.activePart = null;
    }

    @Override
    public VertexConsumer wrap(VertexConsumer consumer)
    {
        return new MobPickerVertexConsumer(consumer);
    }

    @Override
    public void close()
    {
        if (this.closed)
        {
            return;
        }

        if (current != this)
        {
            throw new IllegalStateException("Mob render scopes must close in nesting order");
        }

        this.restorePose();
        this.closed = true;
        current = this.previous;
    }
}
