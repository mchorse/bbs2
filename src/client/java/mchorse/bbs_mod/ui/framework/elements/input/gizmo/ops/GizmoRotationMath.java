package mchorse.bbs_mod.ui.framework.elements.input.gizmo.ops;

import mchorse.bbs_mod.utils.Axis;
import mchorse.bbs_mod.utils.MathUtils;
import org.joml.Matrix3f;
import org.joml.Vector3f;

public class GizmoRotationMath
{
    /** Below this |cos Y| the matrix is treated as the exact gimbal pole. */
    private static final float POLE_EPSILON = 1.0E-4F;

    /**
     * Decompose {@code matrix} into ZYX Euler degrees continuous with {@code reference}.
     * Same as {@link #continuousEulerZYXDeg(Matrix3f, Vector3f, Vector3f)} with one anchor
     * for both the euler family and the whole-turn winding.
     */
    public static Vector3f continuousEulerZYXDeg(Matrix3f matrix, Vector3f reference)
    {
        return continuousEulerZYXDeg(matrix, reference, reference);
    }

    /**
     * ZYX Euler degrees of {@code matrix}. {@code branchRef} (radians) picks the euler family
     * (principal vs {@code x+180, 180-y, z+180}) so a pole passage self-recovers; {@code windingRef}
     * (radians) picks whole turns so a sweep past 180 stays a growing number. Grab pose for the
     * branch, live channels for the winding.
     */
    public static Vector3f continuousEulerZYXDeg(Matrix3f matrix, Vector3f branchRef, Vector3f windingRef)
    {
        Vector3f raw = eulerZYXRaw(matrix, branchRef, new Vector3f());
        Vector3f rad = compatibleEulerZYX(raw, branchRef, windingRef, new Vector3f());

        return new Vector3f(MathUtils.toDeg(rad.x), MathUtils.toDeg(rad.y), MathUtils.toDeg(rad.z));
    }

    /**
     * Premultiply {@code deltaLocal} onto {@code Rz·Ry·Rx(baseEuler)} and read ZYX degrees back
     * with the grab as the branch and {@code liveEuler} as the winding.
     */
    public static Vector3f applyLocalDeltaDeg(Matrix3f deltaLocal, Vector3f baseEuler, Vector3f liveEuler)
    {
        Matrix3f rotation = new Matrix3f(deltaLocal).mul(eulerZYX(baseEuler));

        return continuousEulerZYXDeg(rotation, baseEuler, liveEuler);
    }

    public static Matrix3f eulerZYX(Vector3f radians)
    {
        return new Matrix3f().rotationZ(radians.z).rotateY(radians.y).rotateX(radians.x);
    }

    /**
     * Principal ZYX (radians). At the exact pole the matrix only determines {@code x±z};
     * the leftover freedom is split from {@code reference} so the readback stays continuous.
     */
    private static Vector3f eulerZYXRaw(Matrix3f m, Vector3f reference, Vector3f dest)
    {
        float sy = Math.max(-1F, Math.min(1F, -m.m02));
        float cy = (float) Math.sqrt(1F - sy * sy);

        if (cy > POLE_EPSILON)
        {
            return dest.set(
                (float) Math.atan2(m.m12, m.m22),
                (float) Math.atan2(sy, cy),
                (float) Math.atan2(m.m01, m.m00)
            );
        }

        boolean north = sy > 0F;
        float determined = north
            ? (float) Math.atan2(m.m10, m.m20)
            : (float) Math.atan2(-m.m10, -m.m20);
        float combo = north ? reference.x - reference.z : reference.x + reference.z;
        float residual = wrapHalfTurn(determined - combo);

        return dest.set(
            reference.x + residual / 2F,
            north ? MathUtils.PI / 2F : -MathUtils.PI / 2F,
            north ? reference.z - residual / 2F : reference.z + residual / 2F
        );
    }

    private static Vector3f compatibleEulerZYX(Vector3f raw, Vector3f branchReference, Vector3f windingReference, Vector3f dest)
    {
        float halfTurn = MathUtils.PI;
        float fullTurn = halfTurn * 2F;

        float ax = unwrapNear(raw.x, branchReference.x, fullTurn);
        float ay = unwrapNear(raw.y, branchReference.y, fullTurn);
        float az = unwrapNear(raw.z, branchReference.z, fullTurn);

        float bx = unwrapNear(raw.x + halfTurn, branchReference.x, fullTurn);
        float by = unwrapNear(halfTurn - raw.y, branchReference.y, fullTurn);
        float bz = unwrapNear(raw.z + halfTurn, branchReference.z, fullTurn);

        boolean flip = offsetL1(bx, by, bz, branchReference) < offsetL1(ax, ay, az, branchReference);
        float x = flip ? raw.x + halfTurn : raw.x;
        float y = flip ? halfTurn - raw.y : raw.y;
        float z = flip ? raw.z + halfTurn : raw.z;

        return dest.set(
            unwrapNear(x, windingReference.x, fullTurn),
            unwrapNear(y, windingReference.y, fullTurn),
            unwrapNear(z, windingReference.z, fullTurn)
        );
    }

    private static float unwrapNear(float value, float reference, float period)
    {
        return value + Math.round((reference - value) / period) * period;
    }

    private static float wrapHalfTurn(float angle)
    {
        float fullTurn = MathUtils.PI * 2F;

        return angle - Math.round(angle / fullTurn) * fullTurn;
    }

    private static float offsetL1(float x, float y, float z, Vector3f reference)
    {
        return Math.abs(x - reference.x) + Math.abs(y - reference.y) + Math.abs(z - reference.z);
    }

    /**
     * Columns of the returned matrix are the (parent-frame) axes that {@code rotate.x}, {@code rotate.y}
     * and {@code rotate.z} rotate around for the renderer's {@code Rz * Ry * Rx} order. They are
     * orthonormal at rest but skew as the bone turns, which is exactly why the decomposition has to be
     * re-evaluated against the live pose rather than a frozen snapshot.
     */
    public static Matrix3f eulerAxes(Vector3f rotateRadians)
    {
        Matrix3f axes = new Matrix3f();

        axes.setColumn(0, new Matrix3f().rotationZ(rotateRadians.z).rotateY(rotateRadians.y).transform(new Vector3f(1F, 0F, 0F)));
        axes.setColumn(1, new Matrix3f().rotationZ(rotateRadians.z).transform(new Vector3f(0F, 1F, 0F)));
        axes.setColumn(2, new Vector3f(0F, 0F, 1F));

        return axes;
    }

    public static void rotateBodyAxis(Matrix3f rotation, float rad, Axis axis)
    {
        if (axis == Axis.X) rotation.rotateX(rad);
        else if (axis == Axis.Y) rotation.rotateY(rad);
        else rotation.rotateZ(rad);
    }
}
