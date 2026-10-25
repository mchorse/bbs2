package mchorse.bbs_mod.ui.utils;

import mchorse.bbs_mod.utils.pose.Transform;
import org.joml.AxisAngle4f;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.function.Supplier;

/**
 * Solves a {@link Transform}'s channels so its rendered world matrix reaches a target, driving the
 * transform numerically against a live world-matrix sampler.
 *
 * <p>An analytic decompose can't be trusted here: the renderer composes a bone's pose in its own
 * frame (the cubic /16 pixel scale, a post-applied {@code Ry(180)} that flips local X/Z, parent
 * chains), so the matrix we would decompose lives in a different frame than the channels we
 * write. The same finite-difference approach the gizmo drag uses measures those quirks instead
 * of assuming them away.
 */
public class WorldTransformSolver
{
    private static final int ROTATION_ITERATIONS = 12;

    /** Damped least squares factor (lambda squared) of the rotation step. */
    private static final float DAMPING = 0.01F;

    /**
     * Move {@code transform.translate} so the sampled world position lands on {@code target}. Position is
     * linear in translate, so one Jacobian step is exact. The solved value stays in {@code transform}.
     */
    public static void solvePosition(Transform transform, Supplier<Matrix4f> sampler, Vector3f target)
    {
        Vector3f error = target.sub(sampler.get().getTranslation(new Vector3f()), new Vector3f());

        if (error.lengthSquared() < 1.0E-12F)
        {
            return;
        }

        Matrix3f jacobian = GizmoDrag.computeTranslateJacobian(transform, () -> sampler.get().getTranslation(new Vector3f()));

        if (Math.abs(jacobian.determinant()) > 1.0E-9F)
        {
            jacobian.invert().transform(error);
            transform.translate.add(error);
        }
    }

    /**
     * Turn {@code transform.rotate} until the sampled world orientation matches the orthonormal
     * {@code target}, stepping along the renderer's per-channel rotation axes. The step is damped
     * least squares, so at gimbal lock (the axes matrix is singular) it still moves the channels that
     * can reach the target, and the next pass leaves the lock. The axes are sampled again only while
     * the remaining error is large, because each sample costs three renders. The solved value stays
     * in {@code transform}.
     */
    public static void solveRotation(Transform transform, Supplier<Matrix4f> sampler, Matrix3f target)
    {
        Matrix3f step = null;

        for (int i = 0; i < ROTATION_ITERATIONS; i++)
        {
            Matrix3f current = orthonormalize(sampler.get().get3x3(new Matrix3f()), new Vector3f());
            Vector3f error = rotationError(new Matrix3f(target).mul(current.transpose()));
            float angle = error.length();

            if (angle < 1.0E-6F)
            {
                return;
            }

            if (step == null || angle > 0.05F)
            {
                Matrix3f axes = GizmoDrag.computeRotateAxes(transform, sampler);
                Matrix3f transposed = new Matrix3f(axes).transpose();
                Matrix3f normal = new Matrix3f(transposed).mul(axes);

                normal.m00 += DAMPING;
                normal.m11 += DAMPING;
                normal.m22 += DAMPING;
                step = normal.invert().mul(transposed);
            }

            transform.rotate.add(step.transform(error));
        }
    }

    /**
     * Normalize a basis's columns to unit length, returning the lengths in {@code scaleOut} and
     * leaving the orthonormal rotation in {@code basis}. Assumes a rigid-plus-scale basis (no shear).
     */
    public static Matrix3f orthonormalize(Matrix3f basis, Vector3f scaleOut)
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

    /**
     * Rotation vector (axis times angle, radians) of the rotation {@code delta}. Unlike
     * {@link AxisAngle4f}, which reads the angle from {@code acos} of the trace, it reads the
     * small angles from the antisymmetric part: in float precision {@code acos} can't resolve
     * angles below about 3e-4 radians, and a solve would stop short by that much.
     */
    private static Vector3f rotationError(Matrix3f delta)
    {
        Vector3f sine = new Vector3f(delta.m12 - delta.m21, delta.m20 - delta.m02, delta.m01 - delta.m10).mul(0.5F);
        float cosine = (delta.m00 + delta.m11 + delta.m22 - 1F) * 0.5F;
        float length = sine.length();

        if (cosine < -0.99F)
        {
            AxisAngle4f axisAngle = new AxisAngle4f().set(delta);

            return new Vector3f(axisAngle.x, axisAngle.y, axisAngle.z).mul(axisAngle.angle);
        }

        return length < 1.0E-12F ? sine : sine.mul((float) Math.atan2(length, cosine) / length);
    }
}
