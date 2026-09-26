package mchorse.bbs_mod.forms.renderers.mob;

import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.mixin.client.LivingEntityRendererInvoker;
import mchorse.bbs_mod.utils.pose.Pose;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel.ArmPose;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.IdentityHashMap;
import java.util.Map;

public class MobRigMatrices
{
    private static final VertexConsumer DISCARD = new MobPickerVertexConsumer(null);

    private static Capture current;

    public static boolean capture(ModelPart part, MatrixStack stack)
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

        origin.translate(part.pivotX / 16F, part.pivotY / 16F, part.pivotZ / 16F);

        Matrix4f matrix = new Matrix4f(origin);

        if (part.pitch != 0F || part.yaw != 0F || part.roll != 0F)
        {
            matrix.rotate(new Quaternionf().rotationZYX(part.roll, part.yaw, part.pitch));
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
        boolean child = model.child;
        boolean riding = model.riding;
        float handSwingProgress = model.handSwingProgress;
        BipedEntityModel biped = model instanceof BipedEntityModel bipedModel ? bipedModel : null;
        boolean sneaking = biped != null && biped.sneaking;
        float leaningPitch = biped == null ? 0F : biped.leaningPitch;
        ArmPose leftArmPose = biped == null ? null : biped.leftArmPose;
        ArmPose rightArmPose = biped == null ? null : biped.rightArmPose;
        Capture previous = current;
        float bodyYaw = MathHelper.lerpAngleDegrees(transition, living.prevBodyYaw, living.bodyYaw);
        float animationProgress = invoker.bbs$getAnimationProgress(living, transition);

        MobPoseApplier.save(rig, saved);

        try
        {
            VanillaPose.animate(renderer, living, transition);

            MobPoseApplier.apply(rig, pose, saved);

            MatrixStack stack = new MatrixStack();
            Vec3d offset = renderer.getPositionOffset(living, transition);
            float scale = living.getScale();

            stack.translate(offset.x, offset.y, offset.z);
            stack.scale(scale, scale, scale);
            invoker.bbs$setupTransforms(living, stack, animationProgress, bodyYaw, transition, scale);
            stack.scale(-1F, -1F, 1F);
            invoker.bbs$scale(living, stack, transition);
            stack.translate(0F, -1.501F, 0F);

            current = new Capture(rig, cache);
            model.render(stack, DISCARD, 0, 0);
        }
        finally
        {
            current = previous;
            model.child = child;
            model.riding = riding;
            model.handSwingProgress = handSwingProgress;

            if (biped != null)
            {
                biped.sneaking = sneaking;
                biped.leaningPitch = leaningPitch;
                biped.leftArmPose = leftArmPose;
                biped.rightArmPose = rightArmPose;
            }

            MobPoseApplier.restore(saved);
        }
    }

    private static void walk(MatrixCache cache, Matrix4f baseInverse, MobRig rig, MatrixStack stack, ModelPart part)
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
            put(cache, baseInverse, bone, part, stack.peek().getPositionMatrix());
        }

        stack.push();
        part.rotate(stack);

        for (ModelPart child : children.values())
        {
            walk(cache, baseInverse, rig, stack, child);
        }

        stack.pop();
    }

    private record Capture(MobRig rig, MatrixCache cache)
    {}
}
