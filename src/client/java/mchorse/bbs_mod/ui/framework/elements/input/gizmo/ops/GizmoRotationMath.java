package mchorse.bbs_mod.ui.framework.elements.input.gizmo.ops;

import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.utils.Axis;
import mchorse.bbs_mod.utils.MathUtils;
import org.joml.Matrix3f;
import org.joml.Vector3f;

/**
 * Pure rotation math shared between the {@link RotateGizmo} gestures and the numeric-apply path that
 * stays on {@link UIPropTransform}: continuous Euler decomposition, the per-channel Euler axes, and the
 * body-axis compose. Stateless — every input arrives as a parameter.
 */
public class GizmoRotationMath
{
    /**
     * Decompose {@code matrix} into ZYX Euler degrees, returning whichever of the two equivalent Euler
     * solutions sits nearest the reference angles. At the Y=&plusmn;90 gimbal pole
     * {@link Matrix3f#getEulerAnglesZYX} pours the whole turn into X and Z (both near &plusmn;180); the
     * dual solution {@code (x+180, 180-y, z+180)} keeps them near the reference instead. Both rebuild the
     * identical rotation, so this never changes the orientation &mdash; it only keeps the Euler channels
     * continuous frame to frame, which stops keyframes from landing on alternating branches and tearing.
     */
    public static Vector3f continuousEulerZYXDeg(Matrix3f matrix, Vector3f reference)
    {
        float refX = MathUtils.toDeg(reference.x);
        float refY = MathUtils.toDeg(reference.y);
        float refZ = MathUtils.toDeg(reference.z);

        Vector3f euler = matrix.getEulerAnglesZYX(new Vector3f());
        float ax = MathUtils.toDeg(euler.x);
        float ay = MathUtils.toDeg(euler.y);
        float az = MathUtils.toDeg(euler.z);

        float px = unwrapDeg(ax, refX);
        float py = unwrapDeg(ay, refY);
        float pz = unwrapDeg(az, refZ);

        float dx = unwrapDeg(ax + 180F, refX);
        float dy = unwrapDeg(180F - ay, refY);
        float dz = unwrapDeg(az + 180F, refZ);

        float primary = Math.abs(px - refX) + Math.abs(py - refY) + Math.abs(pz - refZ);
        float dual = Math.abs(dx - refX) + Math.abs(dy - refY) + Math.abs(dz - refZ);
        boolean useDual = dual < primary;

        return useDual ? new Vector3f(dx, dy, dz) : new Vector3f(px, py, pz);
    }

    private static float unwrapDeg(float valueDeg, float referenceDeg)
    {
        return valueDeg + Math.round((referenceDeg - valueDeg) / 360F) * 360F;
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
