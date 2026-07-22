package mchorse.bbs_mod.utils.joml;

import org.joml.Matrix3d;
import org.joml.Matrix3f;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class Matrices
{
    public static final Matrix3f EMPTY_3F = new Matrix3f();
    public static final Matrix3d EMPTY_3D = new Matrix3d();
    public static final Matrix4f EMPTY_4F = new Matrix4f();
    public static final Matrix4d EMPTY_4D = new Matrix4d();

    /* Temporary matrices that can be used to avoid allocations */
    public static final Matrix3f TEMP_3F = new Matrix3f();
    public static final Matrix3d TEMP_3D = new Matrix3d();
    public static final Matrix4f TEMP_4F = new Matrix4f();
    public static final Matrix4d TEMP_4D = new Matrix4d();

    private static final Matrix3f rotation = new Matrix3f();
    private static final Vector3f forward = new Vector3f();

    private static final Matrix3f lerpA = new Matrix3f();
    private static final Matrix3f lerpB = new Matrix3f();
    private static final Quaternionf lerpQa = new Quaternionf();
    private static final Quaternionf lerpQb = new Quaternionf();
    private static final Vector3f lerpVa = new Vector3f();
    private static final Vector3f lerpVb = new Vector3f();
    private static final Vector3f lerpSa = new Vector3f();
    private static final Vector3f lerpSb = new Vector3f();

    private static final float MIN_LERP_SCALE = 1e-5F;

    public static Vector3f rotate(Vector3f vector, float pitch, float yaw)
    {
        rotation.identity();
        rotation.rotateY(yaw);
        rotation.rotateX(pitch);
        rotation.transform(vector);

        return vector;
    }

    public static Vector3f rotation(float pitch, float yaw)
    {
        return rotate(forward.set(0, 0, 1), pitch, yaw);
    }

    public static Matrix3f direction(Vector3f forward)
    {
        Matrix3f direction = new Matrix3f();
        Vector3f right = new Vector3f(0, 1, 0);
        Vector3f up = new Vector3f(forward);

        if (right.equals(forward))
        {
            right.set(1, 0, 0);
        }

        right.cross(forward);
        up.cross(right);

        direction.m00 = right.x;
        direction.m01 = right.y;
        direction.m02 = right.z;
        direction.m10 = forward.x;
        direction.m11 = forward.y;
        direction.m12 = forward.z;
        direction.m20 = up.x;
        direction.m21 = up.y;
        direction.m22 = up.z;

        return direction;
    }

    public static Matrix4f lerp(Matrix4f a, Matrix4f b, float t)
    {
        return lerp(a, b, t, new Matrix4f());
    }

    /**
     * Blend two affine matrices by decomposing each into translation, rotation
     * and scale, and interpolating the parts separately. The endpoints reproduce
     * the input matrices exactly, which callers rely on: the film's anchor
     * transition switches from this blend to the raw target matrix when the
     * segment ends, and anchor targets routinely carry scale (form transforms,
     * pose bones), so a rotation-only reassembly would snap there.
     */
    public static Matrix4f lerp(Matrix4f a, Matrix4f b, float t, Matrix4f dest)
    {
        Quaternionf q1 = unscaledRotation(lerpA.set(a), a.getScale(lerpSa), lerpQa);
        Quaternionf q2 = unscaledRotation(lerpB.set(b), b.getScale(lerpSb), lerpQb);

        q1.slerp(q2, t);

        Vector3f translation = a.getTranslation(lerpVa).lerp(b.getTranslation(lerpVb), t);

        return dest.translationRotateScale(translation, q1, lerpSa.lerp(lerpSb, t));
    }

    /**
     * Extract the unit rotation out of a possibly scaled (or mirrored) 3x3 by
     * dividing the scale back out of its columns. A mirrored matrix folds its
     * flip into the scale's X sign, so {@code rotation * scale} still rebuilds
     * the original matrix. Degenerate (near-zero) scales can't hold a rotation,
     * so they fall back to identity — such a matrix renders collapsed anyway.
     */
    private static Quaternionf unscaledRotation(Matrix3f m, Vector3f scale, Quaternionf q)
    {
        if (m.determinant() < 0F)
        {
            scale.x = -scale.x;
        }

        if (Math.abs(scale.x) < MIN_LERP_SCALE || Math.abs(scale.y) < MIN_LERP_SCALE || Math.abs(scale.z) < MIN_LERP_SCALE)
        {
            return q.identity();
        }

        m.scale(1F / scale.x, 1F / scale.y, 1F / scale.z);

        return q.setFromUnnormalized(m);
    }

    public static String toString(Matrix3f m)
    {
        return m.m00() + ", " + m.m10() + ", " + m.m20() + "\n" +
            m.m01() + ", " + m.m11() + ", " + m.m21() + "\n" +
            m.m02() + ", " + m.m12() + ", " + m.m22();
    }

    public static String toString(Matrix4f m)
    {
        return m.m00() + ", " + m.m10() + ", " + m.m20() + ", " + m.m30() + "\n" +
            m.m01() + ", " + m.m11() + ", " + m.m21() + ", " + m.m31() + "\n" +
            m.m02() + ", " + m.m12() + ", " + m.m22() + ", " + m.m32() + "\n" +
            m.m03() + ", " + m.m13() + ", " + m.m23() + ", " + m.m33() + "\n";
    }

    public static Vector3f getEulerXYZ(Matrix3f m)
    {
        double yaw = Math.atan2(m.m02, Math.sqrt(m.m00 * m.m00 + m.m01 * m.m01));
        double pitch = Math.atan2(m.m12, m.m22);
        double roll = Math.atan2(m.m01, m.m00);

        if (m.m00 < 0)
        {
            yaw = -yaw + Math.PI;
            pitch = -pitch;
        }
        else
        {
            yaw += Math.PI;
        }

        return new Vector3f((float) pitch, (float) yaw, (float) roll);
    }

    public static Quaternionf toQuaternionZYXDegrees(float xDeg, float yDeg, float zDeg)
    {
        float x = (float) (xDeg * Math.PI / 180.0);
        float y = (float) (yDeg * Math.PI / 180.0);
        float z = (float) (zDeg * Math.PI / 180.0);

        return new Quaternionf().rotationZYX(z, y, x);
    }

    public static Quaternionf toQuaternionZYXRadians(float x, float y, float z)
    {
        return new Quaternionf().rotationZYX(z, y, x);
    }

    public static Vector3f toEulerZYXDegrees(Quaternionf q)
    {
        Vector3f radZYX = new Vector3f();

        new Quaternionf(q).normalize().getEulerAnglesZYX(radZYX);

        return radZYX.mul((float) (180.0 / Math.PI));
    }

    public static Quaternionf fromToMirroredX(Vector3f restDirLocal, Vector3f desiredDirLocal)
    {
        Vector3f restM = new Vector3f(restDirLocal);
        Vector3f desM = new Vector3f(desiredDirLocal);

        restM.x = -restM.x;
        desM.x = -desM.x;

        restM.normalize();
        desM.normalize();

        Quaternionf qMir = new Quaternionf().rotationTo(restM, desM);

        Matrix3f rotMir = TEMP_3F.identity().set(qMir);
        Matrix3f mirror = new Matrix3f().scaling(-1F, 1F, 1F);
        Matrix3f rot = new Matrix3f(mirror).mul(rotMir).mul(mirror);

        return new Quaternionf().setFromNormalized(rot);
    }

    /**
     * The local rotation taking the rest frame {@code (restDir, restNormal)} to the
     * target frame {@code (toDir, toNormal)}, where each frame is an orthonormal
     * basis with its first axis along the direction and its roll fixed by the normal.
     * Unlike {@link #fromToMirroredX} — which only aligns the directions and picks the
     * shortest arc for the roll (so it flips at a 180° swing) — the normal pins the
     * roll, so the result never flips and carries a defined twist (the IK bend plane).
     *
     * <p>Both frames are built in the cubic model's X-mirrored space and the result is
     * conjugated back, exactly as {@link #fromToMirroredX} does, so the cubic geometry
     * bends the correct way. With {@code toDir == restDir} and {@code toNormal} sharing
     * {@code restNormal}'s plane the result is identity (no baseline twist at rest).
     */
    public static Quaternionf orientMirroredX(Vector3f restDir, Vector3f restNormal, Vector3f toDir, Vector3f toNormal)
    {
        Matrix3f rest = mirroredFrame(restDir, restNormal);
        Matrix3f to = mirroredFrame(toDir, toNormal);
        Matrix3f rotMir = to.mul(rest.transpose());

        Matrix3f mirror = new Matrix3f().scaling(-1F, 1F, 1F);
        Matrix3f rot = new Matrix3f(mirror).mul(rotMir).mul(mirror);

        return new Quaternionf().setFromNormalized(rot);
    }

    /**
     * Orthonormal right-handed basis in X-mirrored space: first column along the
     * mirrored direction, the mirrored normal fixing the roll (its perpendicular
     * component). Falls back to an arbitrary perpendicular when the normal is parallel
     * to the direction (degenerate roll).
     */
    private static Matrix3f mirroredFrame(Vector3f dir, Vector3f normal)
    {
        Vector3f u = new Vector3f(-dir.x, dir.y, dir.z).normalize();
        Vector3f w = new Vector3f(u).cross(-normal.x, normal.y, normal.z);

        if (w.lengthSquared() < 1.0e-12f)
        {
            Vector3f ref = Math.abs(u.x) < 0.9F ? new Vector3f(1F, 0F, 0F) : new Vector3f(0F, 1F, 0F);

            w.set(u).cross(ref);
        }

        w.normalize();

        Vector3f v = new Vector3f(w).cross(u);
        Matrix3f m = new Matrix3f();

        m.m00 = u.x; m.m01 = u.y; m.m02 = u.z;
        m.m10 = v.x; m.m11 = v.y; m.m12 = v.z;
        m.m20 = w.x; m.m21 = w.y; m.m22 = w.z;

        return m;
    }

    /**
     * Rewrite a ZYX euler triple into the equivalent representation nearest the
     * reference (the euler filter). A rotation has two ZYX solution families —
     * {@code (x, y, z)} and {@code (x + PI, PI - y, z + PI)} — each shiftable by
     * full turns per axis; a decomposition picks its canonical one with no regard
     * for neighbors, so consecutive decomposed keyframes can jump branches and
     * interpolate through garbage even though every single one is correct. Both
     * vectors are radians; {@code euler} is adjusted in place.
     */
    public static void makeEulerContinuousZYX(Vector3f euler, Vector3f reference)
    {
        float pi = (float) Math.PI;

        float x = nearestTurn(euler.x, reference.x);
        float y = nearestTurn(euler.y, reference.y);
        float z = nearestTurn(euler.z, reference.z);
        float flippedX = nearestTurn(euler.x + pi, reference.x);
        float flippedY = nearestTurn(pi - euler.y, reference.y);
        float flippedZ = nearestTurn(euler.z + pi, reference.z);

        float distance = Math.abs(x - reference.x) + Math.abs(y - reference.y) + Math.abs(z - reference.z);
        float flippedDistance = Math.abs(flippedX - reference.x) + Math.abs(flippedY - reference.y) + Math.abs(flippedZ - reference.z);

        if (flippedDistance < distance)
        {
            euler.set(flippedX, flippedY, flippedZ);
        }
        else
        {
            euler.set(x, y, z);
        }
    }

    /**
     * The angle shifted by whole turns to land nearest the reference.
     */
    private static float nearestTurn(float angle, float reference)
    {
        float turn = (float) (Math.PI * 2D);

        return angle - turn * Math.round((angle - reference) / turn);
    }

    /**
     * Extracts the component of {@code q} that rotates around {@code axis}
     * (the swing-twist decomposition's twist part). {@code axis} must be
     * normalized. Returns identity when the twist is undefined (180° swing).
     */
    public static Quaternionf twistAbout(Quaternionf q, Vector3f axis)
    {
        float dot = q.x * axis.x + q.y * axis.y + q.z * axis.z;
        Quaternionf twist = new Quaternionf(axis.x * dot, axis.y * dot, axis.z * dot, q.w);

        if (twist.lengthSquared() < 1.0e-12f)
        {
            return new Quaternionf();
        }

        return twist.normalize();
    }
}
