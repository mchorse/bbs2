package mchorse.bbs_mod.forms.renderers.mob;

import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.mixin.client.LivingEntityRendererInvoker;
import mchorse.bbs_mod.utils.pose.Pose;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.util.Mth;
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

        LivingEntity living = (LivingEntity) entity;
        EntityModel model = renderer.getModel();
        LivingEntityRendererInvoker invoker = (LivingEntityRendererInvoker) renderer;
        Map<ModelPart, Transform> saved = new IdentityHashMap<>();
        boolean child = model.young;
        boolean riding = model.riding;
        float handSwingProgress = model.attackTime;
        HumanoidModel biped = model instanceof HumanoidModel bipedModel ? bipedModel : null;
        boolean sneaking = biped != null && biped.crouching;
        float leaningPitch = biped == null ? 0F : biped.swimAmount;
        ArmPose leftArmPose = biped == null ? null : biped.leftArmPose;
        ArmPose rightArmPose = biped == null ? null : biped.rightArmPose;
        Capture previous = current;
        float bodyYaw = Mth.rotLerp(transition, living.yBodyRotO, living.yBodyRot);
        float animationProgress = invoker.bbs$getAnimationCounter(living, transition);

        MobPoseApplier.save(rig, saved);

        try
        {
            VanillaPose.animate(renderer, living, transition);

            MobPoseApplier.apply(rig, pose, saved);

            PoseStack stack = new PoseStack();
            Vec3 offset = renderer.getRenderOffset(living, transition);

            stack.translate(offset.x, offset.y, offset.z);
            invoker.bbs$setupTransforms(living, stack, animationProgress, bodyYaw, transition);
            stack.scale(-1F, -1F, 1F);
            invoker.bbs$scale(living, stack, transition);
            stack.translate(0F, -1.501F, 0F);

            current = new Capture(rig, cache);
            model.renderToBuffer(stack, DISCARD, 0, 0, 1F, 1F, 1F, 1F);
        }
        finally
        {
            current = previous;
            model.young = child;
            model.riding = riding;
            model.attackTime = handSwingProgress;

            if (biped != null)
            {
                biped.crouching = sneaking;
                biped.swimAmount = leaningPitch;
                biped.leftArmPose = leftArmPose;
                biped.rightArmPose = rightArmPose;
            }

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
