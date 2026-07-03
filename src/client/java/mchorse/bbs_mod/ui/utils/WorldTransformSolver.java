package mchorse.bbs_mod.ui.utils;

import mchorse.bbs_mod.utils.pose.Transform;
import org.joml.AxisAngle4f;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.function.Supplier;

/**
 * Solves a {@link Transform}'s channels so its rendered world matrix matches a captured target,
 * driving the transform numerically against a live world-matrix sampler. Extracted out of the
 * transform editor widget so the algebra stays self-contained and testable.
 */
public class WorldTransformSolver
{
    /** Refinement passes for the non-linear (rotation/scale) part of a world paste. */
    private static final int ITERATIONS = 6;

    /**
     * Drive {@code transform} until its sampled world matrix matches {@code target}, returning the
     * solved channels (rotation in radians) as a fresh {@link Transform}. The passed transform is
     * used as scratch during the solve and restored to its incoming values before returning, so the
     * caller can apply the result through its own path (undo, notify, multi-bone).
     *
     * <p>An analytic decompose can't be trusted here: the renderer composes a bone's pose in its own
     * frame (the cubic /16 pixel scale, a post-applied {@code Ry(180)} that flips local X/Z, parent
     * chains), so the matrix we would decompose lives in a different frame than the channels we
     * write. Instead we solve numerically against a live world-matrix sampler, the same
     * finite-difference approach the gizmo drag uses, which measures those quirks instead of
     * assuming them away.
     *
     * <p>Translation is linear in {@code translate} and independent of rotation/scale, so it solves
     * exactly in one step through the local→world Jacobian. Rotation and scale are non-linear, so
     * they are refined over a few passes around the current pose using the renderer's true
     * per-channel rotation axes.
     */
    public static Transform solve(Transform transform, Supplier<Matrix4f> sampler, Matrix4f target)
    {
        Vector3f startTranslate = new Vector3f(transform.translate);
        Vector3f startRotate = new Vector3f(transform.rotate);
        Vector3f startScale = new Vector3f(transform.scale);

        Vector3f targetScale = new Vector3f();
        Matrix3f targetRotation = orthonormalize(target.get3x3(new Matrix3f()), targetScale);
        Vector3f targetPosition = target.getTranslation(new Vector3f());

        Matrix3f jacobian = GizmoDrag.computeTranslateJacobian(transform, () -> sampler.get().getTranslation(new Vector3f()));

        if (Math.abs(jacobian.determinant()) > 1.0E-9F)
        {
            Vector3f error = targetPosition.sub(sampler.get().getTranslation(new Vector3f()), new Vector3f());

            jacobian.invert().transform(error);
            transform.translate.add(error);
        }

        for (int i = 0; i < ITERATIONS; i++)
        {
            Matrix3f axes = GizmoDrag.computeRotateAxes(transform, sampler);

            if (Math.abs(axes.determinant()) > 1.0E-9F)
            {
                Matrix3f current = orthonormalize(sampler.get().get3x3(new Matrix3f()), new Vector3f());
                Matrix3f delta = new Matrix3f(targetRotation).mul(current.invert());
                AxisAngle4f axisAngle = new AxisAngle4f().set(delta);
                Vector3f error = new Vector3f(axisAngle.x, axisAngle.y, axisAngle.z).mul(axisAngle.angle);

                axes.invert().transform(error);
                transform.rotate.add(error);
            }

            solveScale(transform, sampler, targetScale);
        }

        Transform result = new Transform();

        result.translate.set(transform.translate);
        result.rotate.set(transform.rotate);
        result.scale.set(transform.scale);

        transform.translate.set(startTranslate);
        transform.rotate.set(startRotate);
        transform.scale.set(startScale);

        return result;
    }

    /**
     * Nudge each scale channel so the world basis column lengths reach {@code targetScale},
     * measuring each channel's effect on its world column numerically (one extra sample per axis).
     */
    private static void solveScale(Transform transform, Supplier<Matrix4f> sampler, Vector3f targetScale)
    {
        float epsilon = 0.05F;
        Vector3f current = new Vector3f();

        orthonormalize(sampler.get().get3x3(new Matrix3f()), current);

        for (int axis = 0; axis < 3; axis++)
        {
            float saved = transform.scale.get(axis);

            transform.scale.setComponent(axis, saved + epsilon);

            Vector3f perturbed = new Vector3f();

            orthonormalize(sampler.get().get3x3(new Matrix3f()), perturbed);
            transform.scale.setComponent(axis, saved);

            float slope = (perturbed.get(axis) - current.get(axis)) / epsilon;

            if (Math.abs(slope) > 1.0E-6F)
            {
                transform.scale.setComponent(axis, saved + (targetScale.get(axis) - current.get(axis)) / slope);
            }
        }
    }

    /**
     * Normalize a basis's columns to unit length, returning the lengths in {@code scaleOut} and
     * leaving the orthonormal rotation in {@code basis}. Assumes a rigid-plus-scale basis (no shear).
     */
    private static Matrix3f orthonormalize(Matrix3f basis, Vector3f scaleOut)
    {
        Vector3f column = new Vector3f();

        float sx = basis.getColumn(0, column).length();
        float sy = basis.getColumn(1, column).length();
        float sz = basis.getColumn(2, column).length();

        scaleOut.set(sx, sy, sz);

        if (sx > 1.0E-6F) basis.setColumn(0, basis.getColumn(0, column).div(sx));
        if (sy > 1.0E-6F) basis.setColumn(1, basis.getColumn(1, column).div(sy));
        if (sz > 1.0E-6F) basis.setColumn(2, basis.getColumn(2, column).div(sz));

        return basis;
    }
}
