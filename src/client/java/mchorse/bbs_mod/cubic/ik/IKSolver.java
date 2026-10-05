package mchorse.bbs_mod.cubic.ik;

import com.github.bsideup.jabel.Desugar;
import java.util.Objects;

import mchorse.bbs_mod.utils.joml.Matrices;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;
final class IKSolver
{
    private static final float EPS = 1.0e-6f;

    /* Keep the goal a hair inside reach so the chain never locks dead straight
     * (a fully extended chain has an undefined bend plane and rolls). */
    private static final float REACH_LIMIT = 0.999F;

    private IKSolver()
    {}

    /**
     * Per-bone rotation limit for constrained CCD. {@code restDir} is the bone's
     * local rest direction towards its child (the same vector the renderer uses
     * to reconstruct the bone's local rotation); min/max are euler ZYX degrees.
     */
    @Desugar
    public record Limit(boolean enabled, Vector3f restDir, float minX, float minY, float minZ, float maxX, float maxY, float maxZ)
    {

        @Override
        public boolean equals(Object object)
        {
            if (this == object)
            {
                return true;
            }

            if (!(object instanceof Limit))
            {
                return false;
            }

            Limit other = (Limit) object;

            return this.enabled == other.enabled
                && Objects.equals(this.restDir, other.restDir)
                && Float.compare(this.minX, other.minX) == 0
                && Float.compare(this.minY, other.minY) == 0
                && Float.compare(this.minZ, other.minZ) == 0
                && Float.compare(this.maxX, other.maxX) == 0
                && Float.compare(this.maxY, other.maxY) == 0
                && Float.compare(this.maxZ, other.maxZ) == 0;
        }
    }

    public static List<Vector3f> solve(List<Vector3f> positions, Vector3f target, boolean applyPole, Vector3f polePoint, float poleAngle, float softness, int maxIterations, float tolerance, Limit[] limits, Quaternionf rootParentRotation, Vector3f restHinge)
    {
        int n = positions.size();

        if (n < 2)
        {
            return positions;
        }

        float total = 0F;

        for (int i = 0; i < n - 1; i++)
        {
            total += positions.get(i).distance(positions.get(i + 1));
        }

        if (total <= EPS)
        {
            return positions;
        }

        Vector3f root = new Vector3f(positions.get(0));
        Vector3f goal = clampReach(root, target, total, softness);
        Vector3f hinge;

        if (n == 3)
        {
            hinge = liveBendNormal(positions);

            if (hinge == null)
            {
                hinge = restHinge;
            }

            if (hinge == null)
            {
                Vector3f limb = new Vector3f(positions.get(2)).sub(positions.get(0));
                hinge = normalize(limb) ? sideAxis(limb) : null;
            }
        }
        else
        {
            hinge = applyPole ? captureHingeAxis(positions) : null;
        }

        boolean constrained = limits != null && rootParentRotation != null;
        if (n == 3)
        {
            solveTwoBone(positions, root, goal);
            orientBend(positions, hinge, polePoint, poleAngle);

            if (constrained)
            {
                solveBendForLimits(positions, limits, rootParentRotation);
            }
        }
        else if (constrained)
        {
            solveCCD(positions, root, goal, maxIterations, tolerance, limits, rootParentRotation);
            orientBend(positions, hinge, polePoint, poleAngle);
        }
        else
        {
            solveFabrik(positions, root, goal, maxIterations, tolerance);
            orientBend(positions, hinge, polePoint, poleAngle);
        }

        return positions;
    }

    private static Vector3f clampReach(Vector3f root, Vector3f target, float total, float softness)
    {
        Vector3f goal = new Vector3f(target);
        float dist = root.distance(target);

        if (dist < EPS)
        {
            return goal;
        }

        Vector3f dir = new Vector3f(target).sub(root).div(dist);

        if (softness > EPS)
        {
            float soft = Math.min(softness, 1F) * total;
            float da = total - soft;

            if (dist > da)
            {
                float eff = total - soft * (float) Math.exp(-(dist - da) / soft);
                goal.set(root).fma(Math.min(eff, total * REACH_LIMIT), dir);
            }
        }
        else if (dist > total * REACH_LIMIT)
        {
            goal.set(root).fma(total * REACH_LIMIT, dir);
        }

        return goal;
    }

    public static Vector3f depenetration(List<Vector3f> positions, Vector3f target)
    {
        int n = positions.size();

        if (n < 2 || target == null)
        {
            return null;
        }

        float total = 0F;
        float longest = 0F;

        for (int i = 0; i < n - 1; i++)
        {
            float length = positions.get(i).distance(positions.get(i + 1));

            total += length;
            longest = Math.max(longest, length);
        }

        float minReach = 2F * longest - total;

        if (minReach <= EPS)
        {
            return null;
        }

        Vector3f outward = new Vector3f(positions.get(0)).sub(target);
        float dist = outward.length();

        if (dist >= minReach || dist <= EPS)
        {
            return null;
        }

        return outward.mul((minReach - dist) / dist);
    }

    private static void solveTwoBone(List<Vector3f> p, Vector3f root, Vector3f goal)
    {
        float l1 = root.distance(p.get(1));
        float l2 = p.get(1).distance(p.get(2));
        Vector3f dir = new Vector3f(goal).sub(root);
        float dist = dir.length();

        if (dist < EPS)
        {
            return;
        }

        dir.div(dist);

        float cosA = (l1 * l1 + dist * dist - l2 * l2) / (2F * l1 * dist);
        cosA = Math.max(-1F, Math.min(1F, cosA));
        float sinA = (float) Math.sqrt(Math.max(0F, 1F - cosA * cosA));

        /* Seed the bend on any valid plane; orientBend fixes the direction. */
        Vector3f bend = perpendicular(root, p.get(1), goal);

        if (bend == null)
        {
            bend = new Vector3f();
            anyPerpendicular(dir, bend);
        }

        p.get(1).set(root).fma(l1 * cosA, dir).fma(l1 * sinA, bend);
        p.get(2).set(goal);
    }

    /**
     * Forward-And-Backward Reaching IK for long unconstrained chains: the
     * backward pass drags the chain onto the goal tip-first, the forward pass
     * re-roots it, each preserving bone lengths. Converges in a few passes and
     * spreads the bend evenly along the chain.
     */
    private static void solveFabrik(List<Vector3f> p, Vector3f root, Vector3f goal, int maxIterations, float tolerance)
    {
        int n = p.size();
        float tolSq = tolerance * tolerance;
        float[] lengths = new float[n - 1];

        for (int i = 0; i < n - 1; i++)
        {
            lengths[i] = p.get(i).distance(p.get(i + 1));
        }

        Vector3f dir = new Vector3f();

        for (int iter = 0; iter < maxIterations; iter++)
        {
            if (p.get(n - 1).distanceSquared(goal) <= tolSq)
            {
                break;
            }

            /* Backward: tip on the goal, walk towards the root. */
            p.get(n - 1).set(goal);

            for (int i = n - 2; i >= 0; i--)
            {
                dir.set(p.get(i)).sub(p.get(i + 1));

                if (!normalize(dir))
                {
                    continue;
                }

                p.get(i).set(p.get(i + 1)).fma(lengths[i], dir);
            }

            /* Forward: root back in place, walk towards the tip. */
            p.get(0).set(root);

            for (int i = 0; i < n - 1; i++)
            {
                dir.set(p.get(i + 1)).sub(p.get(i));

                if (!normalize(dir))
                {
                    continue;
                }

                p.get(i + 1).set(p.get(i)).fma(lengths[i], dir);
            }
        }
    }

    private static void solveCCD(List<Vector3f> p, Vector3f root, Vector3f goal, int maxIterations, float tolerance, Limit[] limits, Quaternionf rootParentRotation)
    {
        int n = p.size();
        float tolSq = tolerance * tolerance;
        Quaternionf[] parentWorld = limits == null ? null : new Quaternionf[n];

        for (int iter = 0; iter < maxIterations; iter++)
        {
            if (p.get(n - 1).distanceSquared(goal) <= tolSq)
            {
                break;
            }

            if (limits != null)
            {
                computeParentFrames(p, limits, rootParentRotation, parentWorld);
            }

            ccdSweep(p, goal, limits, parentWorld);
            p.get(0).set(root);
        }
    }

    private static void computeParentFrames(List<Vector3f> p, Limit[] limits, Quaternionf rootParentRotation, Quaternionf[] parentWorld)
    {
        int n = p.size();
        Vector3f dirWorld = new Vector3f();
        Vector3f dirLocal = new Vector3f();
        parentWorld[0] = new Quaternionf(rootParentRotation);

        for (int i = 0; i < n - 1; i++)
        {
            Quaternionf local = localRotation(p, i, limits[i], parentWorld[i], dirWorld, dirLocal);
            parentWorld[i + 1] = new Quaternionf(parentWorld[i]);

            if (local != null)
            {
                Vector3f euler = Matrices.toEulerZYXDegrees(local);
                parentWorld[i + 1].mul(Matrices.toQuaternionZYXDegrees(euler.x, euler.y, euler.z));
            }
        }
    }

    /** Reconstructs joint {@code i}'s local rotation (relative to rest) from its current world direction, the renderer's way. */
    private static Quaternionf localRotation(List<Vector3f> p, int i, Limit lim, Quaternionf parentWorld, Vector3f dirWorld, Vector3f dirLocal)
    {
        if (lim == null || lim.restDir() == null)
        {
            return null;
        }

        dirWorld.set(p.get(i + 1)).sub(p.get(i));

        if (!normalize(dirWorld))
        {
            return null;
        }

        dirLocal.set(dirWorld);
        new Quaternionf(parentWorld).conjugate().transform(dirLocal);

        if (!normalize(dirLocal))
        {
            return null;
        }

        return Matrices.fromToMirroredX(lim.restDir(), dirLocal);
    }

    private static void ccdSweep(List<Vector3f> p, Vector3f goal, Limit[] limits, Quaternionf[] parentWorld)
    {
        int n = p.size();
        Vector3f toEff = new Vector3f();
        Vector3f toGoal = new Vector3f();
        Vector3f dirWorld = new Vector3f();
        Vector3f dirLocal = new Vector3f();
        Vector3f rel = new Vector3f();

        for (int j = n - 2; j >= 0; j--)
        {
            Vector3f pj = p.get(j);

            toEff.set(p.get(n - 1)).sub(pj);
            toGoal.set(goal).sub(pj);

            if (toEff.lengthSquared() < EPS * EPS || toGoal.lengthSquared() < EPS * EPS)
            {
                continue;
            }

            Quaternionf free = new Quaternionf().rotationTo(toEff, toGoal);
            Quaternionf q = free;
            Limit lim = limits == null ? null : limits[j];

            if (lim != null && lim.enabled())
            {
                q = restrictToLimit(p, j, lim, parentWorld[j], free, dirWorld, dirLocal);
            }

            if (q == null)
            {
                continue;
            }

            for (int k = j + 1; k < n; k++)
            {
                rel.set(p.get(k)).sub(pj);
                q.transform(rel);
                p.get(k).set(pj).add(rel);
            }
        }
    }

    /**
     * Restricts a joint's free CCD rotation to its allowed local DOF: takes the
     * candidate local rotation (in the parent's frame), clamps each euler axis to
     * the bone's limits, and returns the WORLD rotation that brings the bone from
     * its current to that clamped orientation (to apply to the downstream chain).
     * A hinge (two axes locked to 0) thus only ever rotates on its free axis.
     */
    private static Quaternionf restrictToLimit(List<Vector3f> p, int j, Limit lim, Quaternionf parentWorld, Quaternionf free, Vector3f dirWorld, Vector3f dirLocal)
    {
        Quaternionf curLocal = localRotation(p, j, lim, parentWorld, dirWorld, dirLocal);

        if (curLocal == null)
        {
            return free;
        }

        Quaternionf invParent = new Quaternionf(parentWorld).conjugate();
        Quaternionf candLocal = new Quaternionf(invParent).mul(free).mul(parentWorld).mul(curLocal);
        Vector3f euler = Matrices.toEulerZYXDegrees(candLocal);

        float cx = clamp(euler.x, lim.minX(), lim.maxX());
        float cy = clamp(euler.y, lim.minY(), lim.maxY());
        float cz = clamp(euler.z, lim.minZ(), lim.maxZ());

        Quaternionf clampedLocal = Matrices.toQuaternionZYXDegrees(cx, cy, cz);
        Quaternionf curBoneWorld = new Quaternionf(parentWorld).mul(curLocal);
        Quaternionf clampedBoneWorld = new Quaternionf(parentWorld).mul(clampedLocal);

        return clampedBoneWorld.mul(curBoneWorld.conjugate());
    }

    private static void solveBendForLimits(List<Vector3f> p, Limit[] limits, Quaternionf rootParentRotation)
    {
        int n = p.size();

        if (n < 3)
        {
            return;
        }

        Vector3f root = new Vector3f(p.get(0));
        Vector3f axis = new Vector3f(p.get(n - 1)).sub(root);

        if (!normalize(axis))
        {
            return;
        }

        float bestPhi = 0F;
        float bestCost = bendCost(p, limits, rootParentRotation, root, axis, 0F);

        if (bestCost > EPS)
        {
            int half = 24;
            float window = (float) (Math.PI / 2.0);

            for (int s = -half; s <= half; s++)
            {
                if (s == 0)
                {
                    continue;
                }

                float phi = window * s / half;
                float cost = bendCost(p, limits, rootParentRotation, root, axis, phi);

                if (cost < bestCost)
                {
                    bestCost = cost;
                    bestPhi = phi;
                }
            }

            /* Refine within one coarse step of the best, staying in the window. */
            float step = window / half;
            float center = bestPhi;

            for (int s = -5; s <= 5; s++)
            {
                float phi = center + step * s / 5F;

                if (Math.abs(phi) > window)
                {
                    continue;
                }

                float cost = bendCost(p, limits, rootParentRotation, root, axis, phi);

                if (cost < bestCost)
                {
                    bestCost = cost;
                    bestPhi = phi;
                }
            }
        }

        if (Math.abs(bestPhi) > EPS)
        {
            Quaternionf q = new Quaternionf().fromAxisAngleRad(axis.x, axis.y, axis.z, bestPhi);
            Vector3f rel = new Vector3f();

            for (int i = 1; i < n - 1; i++)
            {
                rel.set(p.get(i)).sub(root);
                q.transform(rel);
                p.get(i).set(root).add(rel);
            }
        }
    }

    /** Limit violation (degrees) at bend angle {@code phi}, plus a tiny penalty for moving (keeps the pole bend when limits already hold). */
    private static float bendCost(List<Vector3f> p, Limit[] limits, Quaternionf rootParentRotation, Vector3f root, Vector3f axis, float phi)
    {
        return bendViolation(p, limits, rootParentRotation, root, axis, phi) + 0.01F * Math.abs((float) Math.toDegrees(phi));
    }

    /** Sum of how far each constrained joint's euler is outside its limits, if the bend were rotated by {@code phi} about {@code axis}. */
    private static float bendViolation(List<Vector3f> p, Limit[] limits, Quaternionf rootParentRotation, Vector3f root, Vector3f axis, float phi)
    {
        int n = p.size();
        Quaternionf q = new Quaternionf().fromAxisAngleRad(axis.x, axis.y, axis.z, phi);
        Quaternionf parentWorld = new Quaternionf(rootParentRotation);
        Vector3f a = new Vector3f();
        Vector3f b = new Vector3f();
        Vector3f dirWorld = new Vector3f();
        Vector3f dirLocal = new Vector3f();
        Vector3f rel = new Vector3f();
        float violation = 0F;

        for (int i = 0; i < n - 1; i++)
        {
            Limit lim = i < limits.length ? limits[i] : null;

            if (lim == null || lim.restDir() == null)
            {
                continue;
            }

            rotatedJoint(p, i, root, q, rel, a);
            rotatedJoint(p, i + 1, root, q, rel, b);
            dirWorld.set(b).sub(a);

            if (!normalize(dirWorld))
            {
                continue;
            }

            dirLocal.set(dirWorld);
            new Quaternionf(parentWorld).conjugate().transform(dirLocal);

            if (!normalize(dirLocal))
            {
                continue;
            }

            Vector3f euler = Matrices.toEulerZYXDegrees(Matrices.fromToMirroredX(lim.restDir(), dirLocal));

            if (lim.enabled())
            {
                violation += overflow(euler.x, lim.minX(), lim.maxX());
                violation += overflow(euler.y, lim.minY(), lim.maxY());
                violation += overflow(euler.z, lim.minZ(), lim.maxZ());
            }

            parentWorld.mul(Matrices.toQuaternionZYXDegrees(euler.x, euler.y, euler.z));
        }

        return violation;
    }

    private static void rotatedJoint(List<Vector3f> p, int i, Vector3f root, Quaternionf q, Vector3f tmp, Vector3f out)
    {
        if (i == 0 || i == p.size() - 1)
        {
            out.set(p.get(i));

            return;
        }

        tmp.set(p.get(i)).sub(root);
        q.transform(tmp);
        out.set(root).add(tmp);
    }

    private static float overflow(float value, float min, float max)
    {
        if (min > max)
        {
            float t = min;
            min = max;
            max = t;
        }

        if (value < min)
        {
            return min - value;
        }

        return value > max ? value - max : 0F;
    }

    private static void orientBend(List<Vector3f> p, Vector3f hinge, Vector3f polePoint, float poleAngle)
    {
        int n = p.size();

        if (n < 3)
        {
            return;
        }

        Vector3f root = p.get(0);
        Vector3f axis = new Vector3f(p.get(n - 1)).sub(root);

        if (!normalize(axis))
        {
            return;
        }

        Vector3f desired = new Vector3f();

        if (polePoint != null)
        {
            desired.set(polePoint).sub(root);

            if (!project(desired, axis))
            {
                return;
            }
        }
        else if (hinge != null)
        {
            desired.set(axis).cross(hinge);

            if (!project(desired, axis))
            {
                return;
            }
        }
        else
        {
            return;
        }

        /* Pole angle: roll the aimed bend about the limb axis. desired is already
         * perpendicular to axis and rotating about axis keeps it so, so orientBendTo's
         * signed angle stays valid. Applies to the pole and auto-hinge bends alike. */
        if (poleAngle != 0F)
        {
            new Quaternionf().fromAxisAngleRad(axis.x, axis.y, axis.z, poleAngle).transform(desired);
        }

        orientBendTo(p, root, axis, desired);
    }

    /** Rotates the interior joints about the root-to-tip {@code axis} so the bend points at {@code desired} (already perpendicular to the axis). */
    private static void orientBendTo(List<Vector3f> p, Vector3f root, Vector3f axis, Vector3f desired)
    {
        Vector3f current = new Vector3f(p.get(1)).sub(root);

        if (!project(current, axis))
        {
            return;
        }

        float theta = signedAngle(current, desired, axis);

        if (Math.abs(theta) < EPS)
        {
            return;
        }

        Quaternionf q = new Quaternionf().fromAxisAngleRad(axis.x, axis.y, axis.z, theta);
        Vector3f rel = new Vector3f();

        for (int i = 1; i < p.size() - 1; i++)
        {
            rel.set(p.get(i)).sub(root);
            q.transform(rel);
            p.get(i).set(root).add(rel);
        }
    }

    private static Vector3f captureHingeAxis(List<Vector3f> p)
    {
        Vector3f normal = liveBendNormal(p);

        if (normal != null)
        {
            return normal;
        }

        /* Straight limb: derive a stable side axis from the limb direction. */
        Vector3f limb = new Vector3f(p.get(p.size() - 1)).sub(p.get(0));

        return normalize(limb) ? sideAxis(limb) : null;
    }

    private static Vector3f liveBendNormal(List<Vector3f> p)
    {
        if (p.size() < 3)
        {
            return null;
        }

        Vector3f a = p.get(0);
        Vector3f normal = new Vector3f(p.get(1)).sub(a).cross(new Vector3f(p.get(2)).sub(a));

        return normalize(normal) ? normal : null;
    }

    private static Vector3f sideAxis(Vector3f axis)
    {
        Vector3f side = new Vector3f(axis).cross(0F, 0F, 1F);

        if (normalize(side))
        {
            return side;
        }

        side = new Vector3f(axis).cross(0F, 1F, 0F);

        return normalize(side) ? side : null;
    }

    private static float clamp(float value, float min, float max)
    {
        if (min > max)
        {
            float t = min;
            min = max;
            max = t;
        }

        return value < min ? min : Math.min(value, max);
    }

    private static Vector3f perpendicular(Vector3f a, Vector3f b, Vector3f c)
    {
        Vector3f axis = new Vector3f(c).sub(a);

        if (!normalize(axis))
        {
            return null;
        }

        Vector3f out = new Vector3f(b).sub(a);

        return project(out, axis) ? out : null;
    }

    private static void anyPerpendicular(Vector3f axis, Vector3f out)
    {
        Vector3f ref = Math.abs(axis.x) < 0.9F ? new Vector3f(1F, 0F, 0F) : new Vector3f(0F, 1F, 0F);

        out.set(axis).cross(ref);

        if (!normalize(out))
        {
            out.set(0F, 1F, 0F);
        }
    }

    private static float signedAngle(Vector3f from, Vector3f to, Vector3f axis)
    {
        Vector3f cross = new Vector3f(from).cross(to);
        float sin = axis.dot(cross);
        float cos = from.dot(to);

        return (float) Math.atan2(sin, cos);
    }

    private static boolean project(Vector3f v, Vector3f axis)
    {
        float dot = v.dot(axis);
        v.x -= axis.x * dot;
        v.y -= axis.y * dot;
        v.z -= axis.z * dot;

        return normalize(v);
    }

    private static boolean normalize(Vector3f v)
    {
        float lenSq = v.lengthSquared();

        if (lenSq <= EPS * EPS)
        {
            return false;
        }

        v.mul(1F / (float) Math.sqrt(lenSq));

        return true;
    }
}
