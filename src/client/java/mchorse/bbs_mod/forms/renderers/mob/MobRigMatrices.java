package mchorse.bbs_mod.forms.renderers.mob;

import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.graphics.RenderSystem;
import net.minecraft.client.renderer.GlStateManager;
import org.joml.Vector3f;

import com.github.bsideup.jabel.Desugar;

import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.mixin.client.LivingEntityRendererInvoker;
import mchorse.bbs_mod.utils.pose.Pose;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.model.ModelRenderer;
import mchorse.bbs_mod.graphics.vertex.VertexConsumer;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.model.ModelBiped.ArmPose;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelBase;
import mchorse.bbs_mod.graphics.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.IdentityHashMap;
import java.util.Map;

public class MobRigMatrices
{
    private static Capture current;

    public static boolean capture(ModelRenderer part)
    {
        if (current == null)
        {
            return false;
        }

        MatrixStack stack = new MatrixStack();

        stack.peek().getPositionMatrix().set(RenderSystem.getModelViewMatrix());
        walk(current.cache, new Matrix4f(), current.rig, stack, part);

        return true;
    }

    public static void put(MatrixCache cache, Matrix4f baseInverse, String bone, ModelRenderer part, Matrix4f parent)
    {
        Matrix4f origin = new Matrix4f(baseInverse).mul(parent);

        origin.translate(part.rotationPointX / 16F, part.rotationPointY / 16F, part.rotationPointZ / 16F);

        Matrix4f matrix = new Matrix4f(origin);

        if (part.rotateAngleX != 0F || part.rotateAngleY != 0F || part.rotateAngleZ != 0F)
        {
            matrix.rotate(new Quaternionf().rotationZYX(part.rotateAngleZ, part.rotateAngleY, part.rotateAngleX));
        }

        if (IBBSModelPart.of(part).bbs$getScale().x != 1F || IBBSModelPart.of(part).bbs$getScale().y != 1F || IBBSModelPart.of(part).bbs$getScale().z != 1F)
        {
            matrix.scale(IBBSModelPart.of(part).bbs$getScale().x, IBBSModelPart.of(part).bbs$getScale().y, IBBSModelPart.of(part).bbs$getScale().z);
        }

        matrix.scale(-1F, -1F, 1F);
        origin.scale(-1F, -1F, 1F);

        cache.put(bone, matrix, origin);
    }

    public static void evaluate(Entity entity, MobRig rig, Pose pose, float transition, MatrixCache cache)
    {
        RenderLivingBase renderer = VanillaPose.renderer(entity);

        if (rig == null || renderer == null)
        {
            return;
        }

        EntityLivingBase living = (EntityLivingBase) entity;
        ModelBase model = renderer.getMainModel();
        LivingEntityRendererInvoker invoker = (LivingEntityRendererInvoker) renderer;
        Map<ModelRenderer, Transform> saved = new IdentityHashMap<>();
        boolean child = model.isChild;
        boolean riding = model.isRiding;
        float handSwingProgress = model.swingProgress;
        ModelBiped biped = model instanceof ModelBiped bipedModel ? bipedModel : null;
        boolean sneaking = biped != null && biped.isSneak;
        ArmPose leftArmPose = biped == null ? null : biped.leftArmPose;
        ArmPose rightArmPose = biped == null ? null : biped.rightArmPose;
        Capture previous = current;
        float bodyYaw = MathUtils.lerpAngleDegrees(transition, living.prevRenderYawOffset, living.renderYawOffset);
        float animationProgress = invoker.bbs$getAnimationCounter(living, transition);

        MobPoseApplier.save(rig, saved);

        try
        {
            VanillaPose.animate(renderer, living, transition);

            MobPoseApplier.apply(rig, pose, saved);

            GlStateManager.pushMatrix();
            GlStateManager.loadIdentity();

            try
            {
                invoker.bbs$setupTransforms(living, animationProgress, bodyYaw, transition);
                GlStateManager.scale(-1F, -1F, 1F);
                invoker.bbs$scale(living, transition);
                GlStateManager.translate(0F, -1.501F, 0F);
                current = new Capture(rig, cache);
                float speed = MathUtils.lerp(transition, living.prevLimbSwingAmount, living.limbSwingAmount);
                float swing = living.limbSwing - living.limbSwingAmount * (1F - transition);

                model.render(living, swing, speed, animationProgress, living.rotationYawHead - bodyYaw, living.rotationPitch, 1F / 16F);
            }
            finally
            {
                GlStateManager.popMatrix();
            }
        }
        finally
        {
            current = previous;
            model.isChild = child;
            model.isRiding = riding;
            model.swingProgress = handSwingProgress;

            if (biped != null)
            {
                biped.isSneak = sneaking;
                biped.leftArmPose = leftArmPose;
                biped.rightArmPose = rightArmPose;
            }

            MobPoseApplier.restore(saved);
        }
    }

    private static void walk(MatrixCache cache, Matrix4f baseInverse, MobRig rig, MatrixStack stack, ModelRenderer part)
    {
        if (part == null || !part.showModel)
        {
            return;
        }

        Map<String, ModelRenderer> children = IBBSModelPart.of(part).bbs$children();

        if (part.cubeList.isEmpty() && children.isEmpty())
        {
            return;
        }

        String bone = rig.name(part);

        if (bone != null)
        {
            put(cache, baseInverse, bone, part, stack.peek().getPositionMatrix());
        }

        stack.push();
        stack.translate(part.offsetX + part.rotationPointX / 16F, part.offsetY + part.rotationPointY / 16F, part.offsetZ + part.rotationPointZ / 16F);
        stack.multiply(new Quaternionf().rotationZYX(part.rotateAngleZ, part.rotateAngleY, part.rotateAngleX));
        Vector3f scale = IBBSModelPart.of(part).bbs$getScale();

        stack.scale(scale.x, scale.y, scale.z);

        for (ModelRenderer child : children.values())
        {
            walk(cache, baseInverse, rig, stack, child);
        }

        stack.pop();
    }

    @Desugar
    private record Capture(MobRig rig, MatrixCache cache)
    {}
}
