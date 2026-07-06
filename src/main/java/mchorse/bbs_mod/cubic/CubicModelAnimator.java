package mchorse.bbs_mod.cubic;

import mchorse.bbs_mod.cubic.data.animation.Animation;
import mchorse.bbs_mod.cubic.data.animation.AnimationPart;
import mchorse.bbs_mod.cubic.data.animation.MolangVector;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.utils.interps.IInterp;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.interps.Lerps;
import mchorse.bbs_mod.utils.joml.Matrices;
import mchorse.bbs_mod.utils.keyframes.BezierUtils;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.KeyframeSegment;
import mchorse.bbs_mod.utils.pose.Transform;
import org.joml.Vector3d;

public class CubicModelAnimator
{
    private static Vector3d p = new Vector3d();
    private static Vector3d s = new Vector3d();
    private static Vector3d r = new Vector3d();

    /**
     * Sample a vector channel (translate, scale or rotate) at the given
     * frame, evaluating each axis' Molang expression and interpolating with
     * that keyframe's easing (per-axis bezier handles supported).
     */
    public static Vector3d interpolateVector(Vector3d output, KeyframeChannel<MolangVector> channel, float frame, double defaultValue)
    {
        KeyframeSegment<MolangVector> segment = channel.findSegment(frame);

        if (segment == null)
        {
            output.set(defaultValue);

            return output;
        }

        output.x = interpolateComponent(segment, 0, defaultValue);
        output.y = interpolateComponent(segment, 1, defaultValue);
        output.z = interpolateComponent(segment, 2, defaultValue);

        return output;
    }

    private static double interpolateComponent(KeyframeSegment<MolangVector> segment, int axis, double defaultValue)
    {
        double start = component(segment.a.getValue(), axis);
        double destination = component(segment.b.getValue(), axis);

        if (segment.b.getInterpolation().getInterp() == Interpolations.BEZIER)
        {
            return BezierUtils.get(start, destination,
                segment.a.getTick(), segment.b.getTick(),
                segment.a.getRx(axis), segment.a.getRy(axis),
                segment.b.getLx(axis), segment.b.getLy(axis),
                segment.x
            );
        }

        double pre = component(segment.preA.getValue(), axis);
        double post = component(segment.postB.getValue(), axis);

        return segment.b.getInterpolation().interpolate(IInterp.context.set(pre, start, destination, post, segment.x));
    }

    private static double component(MolangVector value, int axis)
    {
        return value == null ? 0D : value.eval(axis);
    }

    public static void animate(Model model, Animation animation, float frame, float blend, boolean skipInitial)
    {
        for (ModelGroup group : model.topGroups)
        {
            animateGroup(group, animation, frame, blend, skipInitial);
        }
    }

    private static void animateGroup(ModelGroup group, Animation animation, float frame, float blend, boolean skipInitial)
    {
        boolean applied = false;

        AnimationPart part = animation.parts.get(group.id);

        if (part != null)
        {
            applyGroupAnimation(group, part, frame, blend);

            applied = true;
        }

        if (!applied && !skipInitial)
        {
            Transform initial = group.initial;
            Transform current = group.current;

            current.translate.lerp(initial.translate, blend);
            current.scale.lerp(initial.scale, blend);

            current.rotate.x = (float) Lerps.lerpYaw(current.rotate.x, initial.rotate.x, blend);
            current.rotate.y = (float) Lerps.lerpYaw(current.rotate.y, initial.rotate.y, blend);
            current.rotate.z = (float) Lerps.lerpYaw(current.rotate.z, initial.rotate.z, blend);
        }

        for (ModelGroup childGroup : group.children)
        {
            animateGroup(childGroup, animation, frame, blend, skipInitial);
        }
    }

    private static void applyGroupAnimation(ModelGroup group, AnimationPart animation, float frame, float blend)
    {
        Vector3d position = interpolateVector(p, animation.translate, frame, 0D);
        Vector3d scale = interpolateVector(s, animation.scale, frame, 1D);
        Vector3d rotation = interpolateVector(r, animation.rotate, frame, 0D);

        scale.sub(1, 1, 1);

        rotation.x *= -1;
        rotation.y *= -1;

        Transform initial = group.initial;
        Transform current = group.current;

        current.translate.x = Lerps.lerp(current.translate.x, (float) position.x + initial.translate.x, blend);
        current.translate.y = Lerps.lerp(current.translate.y, (float) position.y + initial.translate.y, blend);
        current.translate.z = Lerps.lerp(current.translate.z, (float) position.z + initial.translate.z, blend);

        current.scale.x = Lerps.lerp(current.scale.x, (float) scale.x + initial.scale.x, blend);
        current.scale.y = Lerps.lerp(current.scale.y, (float) scale.y + initial.scale.y, blend);
        current.scale.z = Lerps.lerp(current.scale.z, (float) scale.z + initial.scale.z, blend);

        current.rotate.x = (float) Lerps.lerpYaw(current.rotate.x, (float) rotation.x + initial.rotate.x, blend);
        current.rotate.y = (float) Lerps.lerpYaw(current.rotate.y, (float) rotation.y + initial.rotate.y, blend);
        current.rotate.z = (float) Lerps.lerpYaw(current.rotate.z, (float) rotation.z + initial.rotate.z, blend);
    }

    public static void postAnimate(Model model, Animation animation, float tick)
    {
        for (ModelGroup group : model.topGroups)
        {
            animateGroupPost(group, animation, tick);
        }
    }

    private static void animateGroupPost(ModelGroup group, Animation animation, float frame)
    {
        AnimationPart part = animation.parts.get(group.id);

        if (part != null)
        {
            applyGroupAnimationPost(group, part, frame);
        }

        for (ModelGroup childGroup : group.children)
        {
            animateGroupPost(childGroup, animation, frame);
        }
    }

    private static void applyGroupAnimationPost(ModelGroup group, AnimationPart animation, float frame)
    {
        Vector3d position = interpolateVector(p, animation.translate, frame, 0D);
        Vector3d scale = interpolateVector(s, animation.scale, frame, 1D);
        Vector3d rotation = interpolateVector(r, animation.rotate, frame, 0D);

        scale.sub(1, 1, 1);

        rotation.x *= -1;
        rotation.y *= -1;

        Transform current = group.current;

        current.translate.x += (float) position.x;
        current.translate.y += (float) position.y;
        current.translate.z += (float) position.z;

        current.scale.x += (float) scale.x;
        current.scale.y += (float) scale.y;
        current.scale.z += (float) scale.z;

        current.rotate.x += (float) rotation.x;
        current.rotate.y += (float) rotation.y;
        current.rotate.z += (float) rotation.z;

        /* Compose this action's rotation into the bone's orientation quaternion (evaluated in matrices), so
         * stacked layers don't euler-add through the pole. The euler readback above is kept for gizmo/IK. */
        group.composeOrient(Matrices.toQuaternionZYXDegrees((float) rotation.x, (float) rotation.y, (float) rotation.z));
    }
}
