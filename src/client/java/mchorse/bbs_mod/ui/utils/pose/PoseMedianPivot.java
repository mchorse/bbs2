package mchorse.bbs_mod.ui.utils.pose;

import mchorse.bbs_mod.cubic.IBoneHierarchy;
import mchorse.bbs_mod.ui.utils.WorldTransformSolver;
import mchorse.bbs_mod.utils.pose.Transform;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Multi-bone pose edit about the median point of the selected bones' origins, like Blender's
 * Median Point pivot. The primary bone's change is measured in model space, then every driver
 * bone is solved so its origin moves about the median by the same change and, for rotation, its
 * orientation turns with it. The solved values land as per-channel deltas, so the multi-edit
 * keyframe fan-out still applies.
 *
 * <p>Drivers are the primary plus every selected bone that has no ancestor or descendant among
 * the drivers. A selected child follows its selected parent, so it must not be edited again.
 */
public class PoseMedianPivot
{
    private final UIPoseEditor editor;
    private final List<String> drivers;
    private final Map<String, Supplier<Matrix4f>> samplers;

    /**
     * The pivot edit for the editor's current selection, or null for a single bone or a host
     * that can't sample bones (the caller then edits each bone in its own space).
     */
    public static PoseMedianPivot create(UIPoseEditor editor)
    {
        List<String> selected = editor.groups.list.getCurrent();

        if (editor.boneSampler == null || editor.model == null || selected.size() < 2)
        {
            return null;
        }

        List<String> drivers = collectDrivers(editor.model, selected, editor.groups.list.getList());
        Map<String, Supplier<Matrix4f>> samplers = new HashMap<>();

        for (String bone : drivers)
        {
            Supplier<Matrix4f> sampler = editor.boneSampler.sampler(bone, editor.getTransform(bone));

            if (sampler == null)
            {
                return null;
            }

            samplers.put(bone, sampler);
        }

        return new PoseMedianPivot(editor, drivers, samplers);
    }

    private static List<String> collectDrivers(IBoneHierarchy model, List<String> selected, List<String> order)
    {
        List<String> drivers = new ArrayList<>();

        drivers.add(selected.get(0));

        for (String bone : order)
        {
            if (selected.contains(bone) && !isRelatedToAny(model, bone, drivers))
            {
                drivers.add(bone);
            }
        }

        return drivers;
    }

    private static boolean isRelatedToAny(IBoneHierarchy model, String bone, List<String> drivers)
    {
        for (String driver : drivers)
        {
            if (driver.equals(bone) || isAncestor(model, driver, bone) || isAncestor(model, bone, driver))
            {
                return true;
            }
        }

        return false;
    }

    private static boolean isAncestor(IBoneHierarchy model, String ancestor, String bone)
    {
        String parent = model.getParentGroupKey(bone);

        while (parent != null && !parent.isEmpty())
        {
            if (parent.equals(ancestor))
            {
                return true;
            }

            parent = model.getParentGroupKey(parent);
        }

        return false;
    }

    private static Transform snapshot(Transform transform)
    {
        Transform snapshot = new Transform();

        snapshot.copy(transform);

        return snapshot;
    }

    private static Matrix3f rotation(Matrix4f matrix)
    {
        return WorldTransformSolver.orthonormalize(matrix.get3x3(new Matrix3f()), new Vector3f());
    }

    private PoseMedianPivot(UIPoseEditor editor, List<String> drivers, Map<String, Supplier<Matrix4f>> samplers)
    {
        this.editor = editor;
        this.drivers = drivers;
        this.samplers = samplers;
    }

    /**
     * Apply {@code write} (an absolute set of one channel) to the primary bone, and carry the
     * resulting model-space change about the median onto every driver.
     */
    public void apply(Operation operation, Consumer<Transform> write)
    {
        String primary = this.drivers.get(0);
        Map<String, Matrix4f> start = new HashMap<>();
        Vector3f pivot = new Vector3f();

        for (String bone : this.drivers)
        {
            Matrix4f matrix = this.samplers.get(bone).get();

            start.put(bone, matrix);
            pivot.add(matrix.getTranslation(new Vector3f()));
        }

        pivot.div(this.drivers.size());

        Transform live = this.editor.getTransform(primary);
        Transform before = snapshot(live);

        write.accept(live);

        Transform written = snapshot(live);
        Matrix4f after = this.samplers.get(primary).get();

        live.copy(before);

        Matrix4f origin = start.get(primary);
        Matrix3f linear = this.measureLinear(operation, origin, after);
        Vector3f offset = new Vector3f();

        if (operation == Operation.TRANSLATE)
        {
            after.getTranslation(offset).sub(origin.getTranslation(new Vector3f()));
        }

        for (String bone : this.drivers)
        {
            Transform target = this.editor.getTransform(bone);
            Transform old = snapshot(target);
            Supplier<Matrix4f> sampler = this.samplers.get(bone);
            Matrix4f matrix = start.get(bone);

            /* Seed the solve: the primary already has its exact value. Other bones take the
             * primary's channel delta: final for scale, which has no model-space orientation to
             * solve, and exact for rotation of bones in the primary's frame (clean euler values
             * instead of a gimbal-lock trade-off between X and Z) */
            if (bone.equals(primary))
            {
                target.copy(written);
            }
            else if (operation == Operation.SCALE)
            {
                target.scale.add(written.scale).sub(before.scale);
            }
            else if (operation == Operation.ROTATE)
            {
                target.rotate.add(written.rotate).sub(before.rotate);
            }

            if (operation == Operation.ROTATE)
            {
                WorldTransformSolver.solveRotation(target, sampler, new Matrix3f(linear).mul(rotation(matrix)));
            }

            Vector3f position = matrix.getTranslation(new Vector3f()).sub(pivot);

            linear.transform(position);
            WorldTransformSolver.solvePosition(target, sampler, position.add(pivot).add(offset));

            Vector3f translate = new Vector3f(target.translate).sub(old.translate);
            Vector3f rotate = new Vector3f(target.rotate).sub(old.rotate);
            Vector3f scale = new Vector3f(target.scale).sub(old.scale);

            target.copy(old);
            this.editor.applyToBone(bone, new UIPoseEditor.BoneEdit(false, false), (t) ->
            {
                t.translate.add(translate);
                t.rotate.add(rotate);
                t.scale.add(scale);
            });

            /* The solve left the host's sampled state at its last probe; sample the final value */
            sampler.get();
        }
    }

    /** The model-space linear change the primary went through, applied to offsets from the median. */
    private Matrix3f measureLinear(Operation operation, Matrix4f origin, Matrix4f after)
    {
        if (operation == Operation.ROTATE)
        {
            return rotation(after).mul(rotation(origin).transpose());
        }

        Matrix3f inverse = origin.get3x3(new Matrix3f());

        if (operation == Operation.TRANSLATE || Math.abs(inverse.determinant()) < 1.0E-9F)
        {
            return new Matrix3f();
        }

        return after.get3x3(new Matrix3f()).mul(inverse.invert());
    }

    public enum Operation
    {
        TRANSLATE, SCALE, ROTATE
    }
}
