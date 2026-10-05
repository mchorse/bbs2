package mchorse.bbs_mod.cubic.animation;

import mchorse.bbs_mod.cubic.IModel;
import mchorse.bbs_mod.cubic.IModelInstance;
import mchorse.bbs_mod.cubic.data.animation.Animation;
import mchorse.bbs_mod.cubic.data.animation.Animations;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.interps.Lerps;
import mchorse.bbs_mod.forms.entities.EntityPose;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3f;
import org.joml.Vector3f;

import java.util.Arrays;
import java.util.List;

public class ProceduralAnimator implements IAnimator
{
    public ActionPlayback basePre;
    public ActionPlayback basePost;

    private IModelInstance model;

    @Override
    public List<String> getActions()
    {
        return Arrays.asList("base_pre", "base_post");
    }

    @Override
    public void setup(IModelInstance model, ActionsConfig actions, boolean fade)
    {
        this.model = model;

        this.basePre = this.createAction(this.basePre, actions.getConfig("base_pre"), true);
        this.basePost = this.createAction(this.basePost, actions.getConfig("base_post"), true);
    }

    /**
     * Create an action with default priority
     */
    public ActionPlayback createAction(ActionPlayback old, ActionConfig config, boolean looping)
    {
        return this.createAction(old, config, looping, 1);
    }

    /**
     * Create an action playback based on given arguments. This method
     * is used for creating actions so it was easier to tell which
     * actions are missing. Besides that, you can pass an old action so
     * in form merging situation it wouldn't interrupt animation.
     */
    public ActionPlayback createAction(ActionPlayback old, ActionConfig config, boolean looping, int priority)
    {
        Animations animations = this.model == null ? null : this.model.getAnimations();

        if (animations == null)
        {
            return null;
        }

        Animation action = animations.get(config.name);

        /* If given action is missing, then omit creation of ActionPlayback */
        if (action == null)
        {
            return null;
        }

        /* If old is the same, then there is no point creating a new one */
        if (old != null && old.action == action)
        {
            old.config = config;
            old.setSpeed(1);

            return old;
        }

        return new ActionPlayback(action, config, looping, priority);
    }

    @Override
    public void update(IEntity entity)
    {
        /* Update primary actions */
        if (this.basePre != null)
        {
            this.basePre.update();
        }

        if (this.basePost != null)
        {
            this.basePost.update();
        }
    }

    @Override
    public void applyActions(IEntity target, IModelInstance armature, float transition)
    {
        if (target == null)
        {
            return;
        }

        if (this.basePre != null)
        {
            this.basePre.apply(target, armature.getModel(), transition, 1F, false);
        }

        IModel model = armature.getModel();
        ItemStack main = target.getEquipmentStack(EntityEquipmentSlot.MAINHAND);
        ItemStack offhand = target.getEquipmentStack(EntityEquipmentSlot.OFFHAND);

        boolean isRolling = target.getRoll() > 4;
        boolean isInSwimmingPose = target.getEntityPose() == EntityPose.SWIMMING;

        /* Common variables */
        float handSwingProgress = target.getHandSwingProgress(transition);
        float age = target.getAge() + transition;
        float yaw = target.getRenderNetHeadYaw(transition);
        float pitch = Lerps.lerp(target.getPrevPitch(), target.getPitch(), transition);
        float limbSpeed = target.getLimbSpeed(transition);
        float limbPhase = target.getLimbPos(transition);
        float leaningPitch = target.getLeaningPitch(transition);

        float coefficient = 1F;

        if (isRolling)
        {
            coefficient = (float) target.getVelocity().lengthSquared();
            coefficient /= 0.2F;
            coefficient *= coefficient * coefficient;
        }

        if (coefficient < 1F)
        {
            coefficient = 1F;
        }

        model.resetPose();

        /* For regular models */
        if (model instanceof Model)
        {
            ModelGroup leftArm = null;
            ModelGroup rightArm = null;
            ModelGroup leftLeg = null;
            ModelGroup rightLeg = null;
            ModelGroup torso = null;

            for (ModelGroup group : model.getAllGroups())
            {
                if (group.id.equals("anchor"))
                {
                    if (target.isUsingRiptide())
                    {
                        group.current.rotate.x = -90F - pitch;
                    }

                    if (target.isFallFlying())
                    {
                        /* PlayerEntityRenderer.setupTransforms: Rx then Ry. rotateGroup is ZYX. */
                        float k = (float) target.getRoll() + transition;
                        float l = MathHelper.clamp(k * k / 100F, 0F, 1F);
                        float xRot = target.isUsingRiptide() ? group.current.rotate.x : l * (-90F - pitch);
                        Matrix3f matrix = new Matrix3f().rotationX(MathUtils.toRad(xRot));
                        Vec3d vec3d = target.getRotationVec(transition);
                        Vec3d vec3d2 = target.lerpVelocity(transition);
                        double d = (vec3d2.x * vec3d2.x + vec3d2.z * vec3d2.z);
                        double e = (vec3d.x * vec3d.x + vec3d.z * vec3d.z);

                        if (d > 0D && e > 0D)
                        {
                            double m = (vec3d2.x * vec3d.x + vec3d2.z * vec3d.z) / Math.sqrt(d * e);
                            double n = vec3d2.x * vec3d.z - vec3d2.z * vec3d.x;

                            matrix.rotateY((float) (Math.signum(n) * Math.acos(MathHelper.clamp(m, -1D, 1D))));
                        }

                        Vector3f euler = matrix.getEulerAnglesZYX(new Vector3f());

                        group.current.rotate.set(MathUtils.toDeg(euler.x), MathUtils.toDeg(euler.y), MathUtils.toDeg(euler.z));
                    }
                    else if (leaningPitch > 0F)
                    {
                        float newPitch = target.isTouchingWater() ? -90F - pitch : -90F;

                        group.current.rotate.x = MathUtils.lerp(leaningPitch, 0F, newPitch);

                        if (target.getEntityPose() == EntityPose.SWIMMING)
                        {
                            group.current.translate.y -= 0.5F * 16F;
                            group.current.translate.z += 0.3F * 16F;
                        }
                    }

                    /* The spin turns about the anchor's own Y axis, so it composes
                     * after the branches above are done writing the euler channels. */
                    if (target.isUsingRiptide())
                    {
                        Vector3f r = group.current.rotate;
                        Vector3f spun = new Matrix3f()
                            .rotationZ(MathUtils.toRad(r.z)).rotateY(MathUtils.toRad(r.y)).rotateX(MathUtils.toRad(r.x))
                            .rotateY(MathUtils.toRad(age * -75F))
                            .getEulerAnglesZYX(new Vector3f());

                        r.set(MathUtils.toDeg(spun.x), MathUtils.toDeg(spun.y), MathUtils.toDeg(spun.z));
                    }
                }
                else if (group.id.equals("head"))
                {
                    group.current.rotate.y = -yaw;

                    if (isRolling)
                    {
                        group.current.rotate.x = 45;
                    }
                    else if (leaningPitch > 0F)
                    {
                        group.current.rotate.x = this.lerpAngle(leaningPitch, group.current.rotate.x, isInSwimmingPose ? 45 : -pitch);
                    }
                    else
                    {
                        group.current.rotate.x = -pitch;
                    }
                }
                else if (group.id.equals("right_arm"))
                {
                    group.current.rotate.x += MathUtils.toDeg(MathHelper.cos(limbPhase * 0.6662F) * 2F * limbSpeed * 0.5F / coefficient);
                    group.current.rotate.z += MathUtils.toDeg(1F * (MathHelper.cos(-age * 0.09F) * 0.05F + 0.05F));
                    group.current.rotate.x += MathUtils.toDeg(1F * MathHelper.sin(-age * 0.067F) * 0.05F);

                    if (target.isRiding())
                    {
                        group.current.rotate.x += 36F;
                    }

                    if (!main.isEmpty())
                    {
                        group.current.rotate.x = group.current.rotate.x * 0.5F + 18F;
                    }

                    rightArm = group;
                }
                else if (group.id.equals("left_arm"))
                {
                    group.current.rotate.x += MathUtils.toDeg(MathHelper.cos(limbPhase * 0.6662F + 3.1415927F) * 2.0F * limbSpeed * 0.5F / coefficient);
                    group.current.rotate.z += MathUtils.toDeg(-1F * (MathHelper.cos(-age * 0.09F) * 0.05F + 0.05F));
                    group.current.rotate.x += MathUtils.toDeg(-1F * MathHelper.sin(-age * 0.067F) * 0.05F);

                    if (target.isRiding())
                    {
                        group.current.rotate.x += 36F;
                    }

                    if (!offhand.isEmpty())
                    {
                        group.current.rotate.x = group.current.rotate.x * 0.5F + 18F;
                    }

                    leftArm = group;
                }
                else if (group.id.equals("torso"))
                {
                    torso = group;
                }
                else if (group.id.equals("right_leg"))
                {
                    if (target.isRiding())
                    {
                        group.current.rotate.x = 81F;
                        group.current.rotate.y = -18F;
                        group.current.rotate.z = -4.5F;
                    }
                    else
                    {
                        group.current.rotate.x = MathUtils.toDeg(MathHelper.cos(limbPhase * 0.6662F + 3.1415927F) * 1.4F * limbSpeed / coefficient);
                    }

                    rightLeg = group;
                }
                else if (group.id.equals("left_leg"))
                {
                    if (target.isRiding())
                    {
                        group.current.rotate.x = 81F;
                        group.current.rotate.y = 18F;
                        group.current.rotate.z = 4.5F;
                    }
                    else
                    {
                        group.current.rotate.x = MathUtils.toDeg(MathHelper.cos(limbPhase * 0.6662F) * 1.4F * limbSpeed / coefficient);
                    }

                    leftLeg = group;
                }
            }

            this.applySwimPose(leftArm, rightArm, leftLeg, rightLeg, leaningPitch, limbPhase, handSwingProgress);

            if (handSwingProgress > 0F && torso != null && leftArm != null && rightArm != null)
            {
                ModelGroup group;
                float swingFactor = handSwingProgress;

                torso.current.rotate.y = -MathUtils.toDeg(MathHelper.sin(MathHelper.sqrt(swingFactor) * MathUtils.PI * 2F) * 0.2F);

                leftArm.current.translate.z += (float) Math.sin(MathUtils.toRad(torso.current.rotate.y)) * 5F;
                leftArm.current.translate.x += (float) Math.cos(MathUtils.toRad(torso.current.rotate.y)) * 5F - 5F;
                rightArm.current.translate.z -= (float) Math.sin(MathUtils.toRad(torso.current.rotate.y)) * 5F;
                rightArm.current.translate.x -= (float) Math.cos(MathUtils.toRad(torso.current.rotate.y)) * 5F - 5F;

                group = rightArm;
                group.current.rotate.y += torso.current.rotate.y;
                group = leftArm;
                group.current.rotate.y += torso.current.rotate.y;
                group = leftArm;
                group.current.rotate.x += torso.current.rotate.y;

                swingFactor = 1F - handSwingProgress;
                swingFactor *= swingFactor;
                swingFactor *= swingFactor;
                swingFactor = 1F - swingFactor;

                float headPitch = 0F;
                float swing1 = MathHelper.sin(swingFactor * MathUtils.PI);
                float swign2 = MathHelper.sin(handSwingProgress * MathUtils.PI) * -(headPitch - 0.7F) * 0.75F;
                rightArm.current.rotate.x = group.current.rotate.x + MathUtils.toDeg(swing1 * 1.2F + swign2);
                rightArm.current.rotate.y += torso.current.rotate.y * 2F;
                rightArm.current.rotate.z += MathUtils.toDeg(MathHelper.sin(handSwingProgress * MathUtils.PI) * -0.4F);
            }
        }

        /* Apply the sneaking pose AFTER the procedural rotations, not before.
         * composeOrient() seeds each posed bone's orientation quaternion from the
         * euler the loop just wrote (the head look and limb swing) and layers the
         * crouch on top of it. Applying it first instead makes the renderer use the
         * pose's orient quaternion and silently drop those later euler writes (see
         * ICubicRenderer.rotateGroup / BOBJBone), freezing the model in the pose. */
        if (target.isSneaking())
        {
            model.applyPose(armature.getSneakingPose());
        }

        if (this.basePost != null)
        {
            this.basePost.postApply(target, armature.getModel(), transition);
        }
    }

    @Override
    public void playAnimation(String name)
    {}

    /**
     * Crawl / swim limb pose from {@code BipedEntityModel.setAngles} (leaningPitch
     * block), converted to degrees for {@code rotateGroup}.
     */
    private void applySwimPose(ModelGroup leftArm, ModelGroup rightArm, ModelGroup leftLeg, ModelGroup rightLeg, float leaningPitch, float limbPhase, float handSwingProgress)
    {
        if (leaningPitch <= 0F)
        {
            return;
        }

        float cycle = limbPhase % 26F;

        if (cycle < 0F)
        {
            cycle += 26F;
        }

        float rightFactor = handSwingProgress > 0F ? 0F : leaningPitch;
        float leftFactor = leaningPitch;
        float stroke = 107.2F;

        if (leftArm != null && rightArm != null)
        {
            if (cycle < 14F)
            {
                float t = this.swimStroke(cycle) / this.swimStroke(14F);

                leftArm.current.rotate.x = this.lerpAngle(leftFactor, leftArm.current.rotate.x, 0F);
                rightArm.current.rotate.x = MathUtils.lerp(rightFactor, rightArm.current.rotate.x, 0F);
                leftArm.current.rotate.y = this.lerpAngle(leftFactor, leftArm.current.rotate.y, 180F);
                rightArm.current.rotate.y = MathUtils.lerp(rightFactor, rightArm.current.rotate.y, 180F);
                leftArm.current.rotate.z = this.lerpAngle(leftFactor, leftArm.current.rotate.z, 180F + stroke * t);
                rightArm.current.rotate.z = MathUtils.lerp(rightFactor, rightArm.current.rotate.z, 180F - stroke * t);
            }
            else if (cycle < 22F)
            {
                float o = (cycle - 14F) / 8F;

                leftArm.current.rotate.x = this.lerpAngle(leftFactor, leftArm.current.rotate.x, -90F * o);
                rightArm.current.rotate.x = MathUtils.lerp(rightFactor, rightArm.current.rotate.x, -90F * o);
                leftArm.current.rotate.y = this.lerpAngle(leftFactor, leftArm.current.rotate.y, 180F);
                rightArm.current.rotate.y = MathUtils.lerp(rightFactor, rightArm.current.rotate.y, 180F);
                leftArm.current.rotate.z = this.lerpAngle(leftFactor, leftArm.current.rotate.z, 180F + stroke - stroke * o);
                rightArm.current.rotate.z = MathUtils.lerp(rightFactor, rightArm.current.rotate.z, 180F - stroke + stroke * o);
            }
            else if (cycle < 26F)
            {
                float o = (cycle - 22F) / 4F;

                leftArm.current.rotate.x = this.lerpAngle(leftFactor, leftArm.current.rotate.x, -90F + 90F * o);
                rightArm.current.rotate.x = MathUtils.lerp(rightFactor, rightArm.current.rotate.x, -90F + 90F * o);
                leftArm.current.rotate.y = this.lerpAngle(leftFactor, leftArm.current.rotate.y, 180F);
                rightArm.current.rotate.y = MathUtils.lerp(rightFactor, rightArm.current.rotate.y, 180F);
                leftArm.current.rotate.z = this.lerpAngle(leftFactor, leftArm.current.rotate.z, 180F);
                rightArm.current.rotate.z = MathUtils.lerp(rightFactor, rightArm.current.rotate.z, 180F);
            }
        }

        if (leftLeg != null && rightLeg != null)
        {
            leftLeg.current.rotate.x = MathUtils.lerp(leaningPitch, leftLeg.current.rotate.x, 17.2F * MathHelper.cos(limbPhase * 0.33333334F + MathUtils.PI));
            rightLeg.current.rotate.x = MathUtils.lerp(leaningPitch, rightLeg.current.rotate.x, 17.2F * MathHelper.cos(limbPhase * 0.33333334F));
        }
    }

    private float swimStroke(float f)
    {
        return -65F * f + f * f;
    }

    protected float lerpAngle(float a, float b, float magnitude)
    {
        float factor = (magnitude - b) % (360);

        if (factor < -180) factor += 360;
        if (factor >= 180) factor -= 360;

        return b + a * factor;
    }
}
