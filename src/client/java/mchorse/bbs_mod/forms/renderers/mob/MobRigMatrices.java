package mchorse.bbs_mod.forms.renderers.mob;

import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.utils.pose.Pose;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.IdentityHashMap;
import java.util.Map;

public class MobRigMatrices
{
    private static final VertexConsumer DISCARD = new MobPickerVertexConsumer(null);

    private static Capture current;

    public static boolean capture(ModelPart part, PoseStack stack)
    {
        if (current == null)
        {
            return false;
        }

        walk(current.cache, new Matrix4f(), current.rig, stack, part);

        return true;
    }

    public static void put(MatrixCache cache, Matrix4f baseInverse, String bone, ModelPart part, Matrix4f parent)
    {
        Matrix4f origin = new Matrix4f(baseInverse).mul(parent);

        origin.translate(part.x / 16F, part.y / 16F, part.z / 16F);

        Matrix4f matrix = new Matrix4f(origin);

        if (part.xRot != 0F || part.yRot != 0F || part.zRot != 0F)
        {
            matrix.rotate(new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot));
        }

        if (part.xScale != 1F || part.yScale != 1F || part.zScale != 1F)
        {
            matrix.scale(part.xScale, part.yScale, part.zScale);
        }

        matrix.scale(-1F, -1F, 1F);
        origin.scale(-1F, -1F, 1F);

        cache.put(bone, matrix, origin);
    }

    public static void evaluate(Entity entity, MobRig rig, Pose pose, float transition, MatrixCache cache)
    {
        LivingEntityRenderer renderer = VanillaPose.renderer(entity);

        if (rig == null || renderer == null)
        {
            return;
        }

        LivingEntityRenderState state = (LivingEntityRenderState) renderer.createRenderState((LivingEntity) entity, transition);
        state.isInvisible = false;
        state.isInvisibleToPlayer = false;

        EntityModel<?> model = VanillaPose.selectModel(renderer, state);
        MobRig activeRig = MobRigs.of(model);
        Map<ModelPart, Transform> saved = new IdentityHashMap<>();
        Capture previous = current;
        PoseStack stack = new PoseStack();
        Vec3 offset = renderer.getRenderOffset(state);

        stack.translate(offset.x, offset.y, offset.z);
        MobPoseApplier.save(activeRig, saved);

        try
        {
            current = new Capture(activeRig, cache);
            renderer.submit(state, stack, new SubmitNodeStorage()
            {
                private boolean captured;

                @Override
                public <S> void submitModel(Model<? super S> submittedModel, S renderState, PoseStack matrices, RenderType renderType, int light, int overlay, int color, UvMapping mapping, int outline)
                {
                    if (submittedModel == model && !this.captured)
                    {
                        this.captured = true;
                        submittedModel.setupAnim(renderState);
                        MobPoseApplier.apply(activeRig, pose, saved);
                        submittedModel.renderToBuffer(matrices, DISCARD, light, overlay, color);
                    }
                }
            }, new CameraRenderState());
        }
        finally
        {
            current = previous;
            MobPoseApplier.restore(saved);
        }
    }

    private static void walk(MatrixCache cache, Matrix4f baseInverse, MobRig rig, PoseStack stack, ModelPart part)
    {
        if (part == null || !part.visible)
        {
            return;
        }

        Map<String, ModelPart> children = IBBSModelPart.of(part).bbs$children();

        if (part.isEmpty() && children.isEmpty())
        {
            return;
        }

        String bone = rig.name(part);

        if (bone != null)
        {
            put(cache, baseInverse, bone, part, stack.last().pose());
        }

        stack.pushPose();
        part.translateAndRotate(stack);

        for (ModelPart child : children.values())
        {
            walk(cache, baseInverse, rig, stack, child);
        }

        stack.popPose();
    }

    private record Capture(MobRig rig, MatrixCache cache)
    {}
}
