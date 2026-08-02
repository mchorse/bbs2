package mchorse.bbs_mod.utils.pose;

import mchorse.bbs_mod.data.DataStorageUtils;
import mchorse.bbs_mod.data.IMapSerializable;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.utils.interps.AutoBezier;
import mchorse.bbs_mod.utils.interps.IInterp;
import mchorse.bbs_mod.utils.joml.Matrices;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public class Transform implements IMapSerializable
{
    private static final Vector3f DEFAULT_SCALE = new Vector3f(1F, 1F, 1F);

    public static final Transform DEFAULT = new Transform();

    /**
     * How many scalar components a transform has when addressed by index:
     * translate x/y/z (0-2), scale x/y/z (3-5), rotate x/y/z (6-8). The order
     * is shared by the graph editor's component switches and the per-axis
     * bezier handles stored on keyframes.
     */
    public static final int COMPONENTS = 9;

    /**
     * Component indexes whose values change sign when a transform is mirrored
     * by {@link #flip()}: translate X (0), rotate Y (7) and rotate Z (8).
     */
    public static final int[] FLIPPED_COMPONENTS = {0, 7, 8};

    public final Vector3f translate = new Vector3f();
    public final Vector3f scale = new Vector3f(DEFAULT_SCALE);
    public final Vector3f rotate = new Vector3f();

    /* Set when fromData folded a legacy r2 into rotate: the decomposition picks a
     * canonical euler branch with no regard for neighboring keyframes, so channel
     * loading runs an euler-continuity pass over flagged values (and only those -
     * hand-authored multi-turn eulers must never be rewritten). Never serialized. */
    public transient boolean foldedRotation;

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

    /**
     * Mirror this transform across the model's symmetry plane: the X translation
     * and the Y and Z rotations change sign. This is the per-bone half of a pose
     * flip (see {@link Pose#flip(java.util.Map)}).
     */
    public void flip()
    {
        this.translate.mul(-1F, 1F, 1F);
        this.rotate.mul(1F, -1F, -1F);
    }

    public void lerp(Transform transform, float a)
    {
        this.translate.lerp(transform.translate, a);
        this.scale.lerp(transform.scale, a);
        this.rotate.lerp(transform.rotate, a);
    }

    public void lerp(Transform preA, Transform a, Transform b, Transform postB, IInterp interp, float x)
    {
        this.lerp(this.translate, preA.translate, a.translate, b.translate, postB.translate, interp, x);
        this.lerp(this.scale, preA.scale, a.scale, b.scale, postB.scale, interp, x);
        this.lerp(this.rotate, preA.rotate, a.rotate, b.rotate, postB.rotate, interp, x);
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
        this.autoLerp(this.rotate, preA.rotate, a.rotate, b.rotate, postB.rotate, pt, at, bt, qt, clamped, x);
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

    /**
     * Fold an additive overlay (an offset transform) onto this one, scaled by
     * weight: translation and rotation add, scale adds around its 1 identity.
     * This is the film animation-layer / legacy pose-overlay blend, distinct from
     * {@link #add(Transform)} which composes hierarchically (scale multiplies).
     */
    public void addOverlay(Transform overlay, float weight)
    {
        this.translate.add(overlay.translate.x * weight, overlay.translate.y * weight, overlay.translate.z * weight);
        this.scale.add((overlay.scale.x - 1F) * weight, (overlay.scale.y - 1F) * weight, (overlay.scale.z - 1F) * weight);
        this.rotate.add(overlay.rotate.x * weight, overlay.rotate.y * weight, overlay.rotate.z * weight);
    }

    public void identity()
    {
        this.translate.set(0, 0, 0);
        this.scale.set(1, 1, 1);
        this.rotate.set(0, 0, 0);
        this.foldedRotation = false;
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

        /* Legacy second rotation ("gizmo space" edits) folds into the single rotate,
         * matching the removed render order (rotate first, then rotate2, both local).
         * NB: matrix trig means radians - degree-storing consumers (armor slots)
         * must convert the data before handing it here. */
        if (data.has("r2"))
        {
            Vector3f r2 = DataStorageUtils.vector3fFromData(data.getList("r2"));

            if (r2.x != 0F || r2.y != 0F || r2.z != 0F)
            {
                new Matrix3f()
                    .rotationZ(this.rotate.z).rotateY(this.rotate.y).rotateX(this.rotate.x)
                    .rotateZ(r2.z).rotateY(r2.y).rotateX(r2.x)
                    .getEulerAnglesZYX(this.rotate);

                this.foldedRotation = true;
            }
        }
    }
}