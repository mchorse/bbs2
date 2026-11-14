package mchorse.bbs_mod.utils.pose;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.data.DataStorageUtils;
import mchorse.bbs_mod.data.IMapSerializable;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.utils.interps.AutoBezier;
import mchorse.bbs_mod.utils.interps.IInterp;
import mchorse.bbs_mod.utils.interps.Lerps;
import mchorse.bbs_mod.utils.joml.Matrices;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class Transform implements IMapSerializable
{
    private static final Vector3f DEFAULT_SCALE = new Vector3f(1F, 1F, 1F);

    public static final int COMPONENTS = 9;
    public static final int[] FLIPPED_COMPONENTS = {0, 7, 8};
    public static final Transform DEFAULT = new Transform();

    public final Vector3f translate = new Vector3f();
    public final Vector3f scale = new Vector3f(DEFAULT_SCALE);
    public final Vector3f rotate = new Vector3f();

    public transient boolean combinedR2;

    public static boolean isEulerNormalized()
    {
        return BBSSettings.normalizeEulerInterpolation.get();
    }

    /** Returns radian angle {@code b} shifted by full turns to be within 180 degrees of {@code a}. */
    public static float normalizeEuler(float a, float b)
    {
        return (float) Math.toRadians(Lerps.normalizeYaw(Math.toDegrees(a), Math.toDegrees(b)));
    }

    private static Vector3f normalizeEuler(Vector3f reference, Vector3f rotation)
    {
        if (!isEulerNormalized())
        {
            return rotation;
        }

        return new Vector3f(normalizeEuler(reference.x, rotation.x), normalizeEuler(reference.y, rotation.y), normalizeEuler(reference.z, rotation.z));
    }

    public float getComponent(int component)
    {
        Vector3f vector = this.getComponentVector(component);

        return switch (component % 3)
        {
            case 0 -> vector.x;
            case 1 -> vector.y;
            default -> vector.z;
        };
    }

    public void setComponent(int component, float value)
    {
        Vector3f vector = this.getComponentVector(component);

        switch (component % 3)
        {
            case 0 -> vector.x = value;
            case 1 -> vector.y = value;
            default -> vector.z = value;
        }
    }

    private Vector3f getComponentVector(int component)
    {
        return component < 3 ? this.translate : (component < 6 ? this.scale : this.rotate);
    }

    public void flip()
    {
        this.translate.mul(-1F, 1F, 1F);
        this.rotate.mul(1F, -1F, -1F);
    }

    public void lerp(Transform transform, float a)
    {
        this.translate.lerp(transform.translate, a);
        this.scale.lerp(transform.scale, a);
        this.rotate.lerp(normalizeEuler(this.rotate, transform.rotate), a);
    }

    public void lerp(Transform preA, Transform a, Transform b, Transform postB, IInterp interp, float x)
    {
        this.lerp(this.translate, preA.translate, a.translate, b.translate, postB.translate, interp, x);
        this.lerp(this.scale, preA.scale, a.scale, b.scale, postB.scale, interp, x);
        Vector3f rotateB = normalizeEuler(a.rotate, b.rotate);

        this.lerp(this.rotate, normalizeEuler(a.rotate, preA.rotate), a.rotate, rotateB, normalizeEuler(rotateB, postB.rotate), interp, x);
    }

    private void lerp(Vector3f target, Vector3f preA, Vector3f a, Vector3f b, Vector3f postB, IInterp interp, float x)
    {
        target.x = (float) interp.interpolate(IInterp.context.set(preA.x, a.x, b.x, postB.x, x));
        target.y = (float) interp.interpolate(IInterp.context.set(preA.y, a.y, b.y, postB.y, x));
        target.z = (float) interp.interpolate(IInterp.context.set(preA.z, a.z, b.z, postB.z, x));
    }

    public void autoLerp(Transform preA, Transform a, Transform b, Transform postB, float pt, float at, float bt, float qt, boolean clamped, float x)
    {
        this.autoLerp(this.translate, preA.translate, a.translate, b.translate, postB.translate, pt, at, bt, qt, clamped, x);
        this.autoLerp(this.scale, preA.scale, a.scale, b.scale, postB.scale, pt, at, bt, qt, clamped, x);
        Vector3f rotateB = normalizeEuler(a.rotate, b.rotate);

        this.autoLerp(this.rotate, normalizeEuler(a.rotate, preA.rotate), a.rotate, rotateB, normalizeEuler(rotateB, postB.rotate), pt, at, bt, qt, clamped, x);
    }

    private void autoLerp(Vector3f target, Vector3f preA, Vector3f a, Vector3f b, Vector3f postB, float pt, float at, float bt, float qt, boolean clamped, float x)
    {
        target.x = (float) AutoBezier.get(preA.x, a.x, b.x, postB.x, pt, at, bt, qt, clamped, x);
        target.y = (float) AutoBezier.get(preA.y, a.y, b.y, postB.y, pt, at, bt, qt, clamped, x);
        target.z = (float) AutoBezier.get(preA.z, a.z, b.z, postB.z, pt, at, bt, qt, clamped, x);
    }

    public void add(Transform transform)
    {
        this.translate.add(transform.translate);
        this.scale.mul(transform.scale);
        this.rotate.add(transform.rotate);
    }

    public void addOverlay(Transform overlay, float weight)
    {
        this.translate.add(overlay.translate.x * weight, overlay.translate.y * weight, overlay.translate.z * weight);
        this.scale.add((overlay.scale.x - 1F) * weight, (overlay.scale.y - 1F) * weight, (overlay.scale.z - 1F) * weight);
        this.rotate.add(overlay.rotate.x * weight, overlay.rotate.y * weight, overlay.rotate.z * weight);
    }

    /** Become the overlay that {@link #addOverlay} at full weight turns {@code base} into {@code value} with. */
    public void setOverlay(Transform value, Transform base)
    {
        this.translate.set(value.translate).sub(base.translate);
        this.scale.set(value.scale).sub(base.scale).add(1F, 1F, 1F);
        this.rotate.set(value.rotate).sub(base.rotate);
    }

    public void identity()
    {
        this.translate.set(0, 0, 0);
        this.scale.set(1, 1, 1);
        this.rotate.set(0, 0, 0);
        this.combinedR2 = false;
    }

    public Matrix3f createRotationMatrix()
    {
        Matrix3f matrix = new Matrix3f();

        matrix.rotateZ(this.rotate.z);
        matrix.rotateY(this.rotate.y);
        matrix.rotateX(this.rotate.x);

        return matrix;
    }

    public Matrix4f createMatrix()
    {
        return this.setupMatrix(Matrices.TEMP_4F.identity());
    }

    public Matrix4f setupMatrix(Matrix4f matrix)
    {
        matrix.translate(this.translate);
        matrix.rotateZ(this.rotate.z);
        matrix.rotateY(this.rotate.y);
        matrix.rotateX(this.rotate.x);
        matrix.scale(this.scale);

        return matrix;
    }

    /** Matrices with shear can only be approximated by translation, rotation and scale. */
    public void fromMatrix(Matrix4f matrix)
    {
        Matrix3f basis = matrix.get3x3(new Matrix3f());
        Vector3f axis = new Vector3f();

        matrix.getTranslation(this.translate);
        matrix.getScale(this.scale);

        if (basis.determinant() < 0F)
        {
            this.scale.x = -this.scale.x;
        }

        for (int i = 0; i < 3; i++)
        {
            float length = i == 0 ? this.scale.x : (i == 1 ? this.scale.y : this.scale.z);

            if (Math.abs(length) < 1E-6F)
            {
                axis.set(i == 0 ? 1F : 0F, i == 1 ? 1F : 0F, i == 2 ? 1F : 0F);
            }
            else
            {
                basis.getColumn(i, axis).div(length);
            }

            basis.setColumn(i, axis);
        }

        new Quaternionf().setFromNormalized(basis).normalize().get(basis);

        double cosineY = Math.hypot(basis.m00(), basis.m01());
        Vector3f rotation = new Vector3f();

        rotation.y = (float) Math.atan2(-basis.m02(), cosineY);

        if (cosineY > 1E-6D)
        {
            rotation.x = (float) Math.atan2(basis.m12(), basis.m22());
            rotation.z = (float) Math.atan2(basis.m01(), basis.m00());
        }
        else
        {
            rotation.x = this.rotate.x;
            rotation.z = (float) Math.atan2(-basis.m10(), basis.m11()) + Math.copySign(1F, -basis.m02()) * rotation.x;
        }

        Matrices.makeEulerContinuousZYX(rotation, this.rotate);
        this.rotate.set(rotation);
    }

    @Override
    public boolean equals(Object obj)
    {
        if (super.equals(obj))
        {
            return true;
        }

        if (obj instanceof Transform)
        {
            Transform transform = (Transform) obj;

            return this.translate.equals(transform.translate)
                && this.scale.equals(transform.scale)
                && this.rotate.equals(transform.rotate);
        }

        return false;
    }

    public Transform copy()
    {
        Transform transform = new Transform();

        transform.copy(this);

        return transform;
    }

    public void copy(Transform transform)
    {
        this.translate.set(transform.translate);
        this.scale.set(transform.scale);
        this.rotate.set(transform.rotate);
    }

    public boolean isDefault()
    {
        return this.equals(DEFAULT);
    }

    @Override
    public void toData(MapType data)
    {
        if (!this.isDefault())
        {
            data.put("t", DataStorageUtils.vector3fToData(this.translate));
            data.put("s", DataStorageUtils.vector3fToData(this.scale));
            data.put("r", DataStorageUtils.vector3fToData(this.rotate));
        }
    }

    @Override
    public void fromData(MapType data)
    {
        this.identity();

        this.translate.set(DataStorageUtils.vector3fFromData(data.getList("t")));
        this.scale.set(DataStorageUtils.vector3fFromData(data.getList("s"), DEFAULT_SCALE));
        this.rotate.set(DataStorageUtils.vector3fFromData(data.getList("r")));

        /* Combine r and r2 */
        if (data.has("r2"))
        {
            Vector3f r2 = DataStorageUtils.vector3fFromData(data.getList("r2"));

            if (r2.x != 0F || r2.y != 0F || r2.z != 0F)
            {
                new Matrix3f()
                    .rotationZ(this.rotate.z).rotateY(this.rotate.y).rotateX(this.rotate.x)
                    .rotateZ(r2.z).rotateY(r2.y).rotateX(r2.x)
                    .getEulerAnglesZYX(this.rotate);

                this.combinedR2 = true;
            }
        }
    }
}
