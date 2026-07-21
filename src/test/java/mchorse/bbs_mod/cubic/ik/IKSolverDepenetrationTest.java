package mchorse.bbs_mod.cubic.ik;

import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * One-sided depenetration of an IK chain out of its controller: a chain can fold
 * its tip no closer to the root than {@code 2 * longest - total}, so a root
 * pushed nearer the target than that makes the surplus length overshoot THROUGH
 * the controller. {@link IKSolver#depenetration} must return the minimum rigid
 * displacement of the whole chain (along the target-to-root axis) that puts the
 * overshooting end back on the controller — and nothing at all when the chain is
 * outside, so it never behaves like an attachment or sticky contact.
 */
public class IKSolverDepenetrationTest
{
    private static final float EPSILON = 1.0e-4f;

    private static List<Vector3f> chain(Vector3f... points)
    {
        List<Vector3f> list = new ArrayList<>(points.length);

        for (Vector3f point : points)
        {
            list.add(new Vector3f(point));
        }

        return list;
    }

    /** A two-bone limb with unequal bones (2 and 1), hanging down -Y: fold limit 1. */
    private static List<Vector3f> unevenLimb()
    {
        return chain(new Vector3f(0F, 0F, 0F), new Vector3f(0F, -2F, 0F), new Vector3f(0F, -3F, 0F));
    }

    /**
     * The tip the renderer reconstructs from a solve: rest bone lengths walked
     * along the solved segment directions — solved positions are only read as
     * directions by the orientation pass, so this is what lands on screen.
     */
    private static Vector3f renderedTip(List<Vector3f> solved, float... restLengths)
    {
        Vector3f tip = new Vector3f(solved.get(0));

        for (int i = 0; i < restLengths.length; i++)
        {
            Vector3f dir = new Vector3f(solved.get(i + 1)).sub(solved.get(i)).normalize();

            tip.fma(restLengths[i], dir);
        }

        return tip;
    }

    private static List<Vector3f> solve(List<Vector3f> positions, Vector3f target)
    {
        return IKSolver.solve(positions, target, false, null, 0F, 0F, 12, 1.0e-4f, null, null, null);
    }

    private static void assertVector(float x, float y, float z, Vector3f actual)
    {
        assertEquals(x, actual.x, EPSILON, "x");
        assertEquals(y, actual.y, EPSILON, "y");
        assertEquals(z, actual.z, EPSILON, "z");
    }

    @Test
    public void pushesTheWholeChainOutByTheMinimum()
    {
        List<Vector3f> positions = unevenLimb();

        /* Root 0.4 from the target, fold limit 1: penetration 0.6, outward is +Y. */
        Vector3f push = IKSolver.depenetration(positions, new Vector3f(0F, -0.4F, 0F));

        assertNotNull(push);
        assertVector(0F, 0.6F, 0F, push);
    }

    @Test
    public void renderedTipLandsOnTheControllerWithThePush()
    {
        List<Vector3f> positions = unevenLimb();
        Vector3f target = new Vector3f(0F, -0.4F, 0F);
        Vector3f push = IKSolver.depenetration(positions, target);

        assertNotNull(push);

        for (Vector3f position : positions)
        {
            position.add(push);
        }

        /* The push is rigid: the root moved with the chain, bone lengths intact. */
        assertVector(0F, 0.6F, 0F, positions.get(0));
        assertEquals(2F, positions.get(0).distance(positions.get(1)), EPSILON);
        assertEquals(1F, positions.get(1).distance(positions.get(2)), EPSILON);

        Vector3f tip = renderedTip(solve(positions, target), 2F, 1F);

        assertVector(target.x, target.y, target.z, tip);
    }

    @Test
    public void renderedTipOvershootsThroughTheControllerWithoutThePush()
    {
        List<Vector3f> positions = unevenLimb();
        Vector3f target = new Vector3f(0F, -0.4F, 0F);
        Vector3f tip = renderedTip(solve(positions, target), 2F, 1F);

        /* The uncorrected fold pokes the surplus (fold limit 1 minus distance 0.4)
         * out the far side of the controller — the artifact the push resolves. */
        assertVector(0F, -1F, 0F, tip);
    }

    @Test
    public void noCorrectionWhenTheChainIsOutsideTheController()
    {
        /* Comfortably reachable, and far out of reach: outside either way. */
        assertNull(IKSolver.depenetration(unevenLimb(), new Vector3f(0F, -1.5F, 0F)));
        assertNull(IKSolver.depenetration(unevenLimb(), new Vector3f(0F, -10F, 0F)));
    }

    @Test
    public void correctionFadesInContinuouslyAtTheBoundary()
    {
        /* On the fold boundary: no push — leaving the controller costs nothing. */
        assertNull(IKSolver.depenetration(unevenLimb(), new Vector3f(0F, -1F, 0F)));

        /* A hair inside: a push of that same hair, so crossing the boundary
         * cannot snap the chain. */
        Vector3f push = IKSolver.depenetration(unevenLimb(), new Vector3f(0F, -0.999F, 0F));

        assertNotNull(push);
        assertEquals(0.001F, push.length(), EPSILON);
        assertTrue(push.y > 0F);
    }

    @Test
    public void chainsThatFoldFlatNeverCorrect()
    {
        /* Equal bones fold to zero: the target can't fall into a hollow core. */
        List<Vector3f> even = chain(new Vector3f(0F, 0F, 0F), new Vector3f(0F, -1F, 0F), new Vector3f(0F, -2F, 0F));

        assertNull(IKSolver.depenetration(even, new Vector3f(0F, -0.01F, 0F)));

        List<Vector3f> rope = chain(new Vector3f(0F, 0F, 0F), new Vector3f(1F, 0F, 0F), new Vector3f(2F, 0F, 0F), new Vector3f(3F, 0F, 0F));

        assertNull(IKSolver.depenetration(rope, new Vector3f(0.5F, 0F, 0F)));
    }

    @Test
    public void aSingleRigidBoneActsAsAStrut()
    {
        List<Vector3f> bone = chain(new Vector3f(0F, 0F, 0F), new Vector3f(0F, -2F, 0F));
        Vector3f push = IKSolver.depenetration(bone, new Vector3f(0F, -0.5F, 0F));

        assertNotNull(push);
        assertVector(0F, 1.5F, 0F, push);
    }

    @Test
    public void rootExactlyOnTheControllerIsLeftAlone()
    {
        /* No outward axis exists — the degenerate case keeps the plain solve. */
        assertNull(IKSolver.depenetration(unevenLimb(), new Vector3f(0F, 0F, 0F)));
    }

    @Test
    public void pushFollowsTheControllerToRootAxis()
    {
        List<Vector3f> positions = chain(new Vector3f(0F, 0F, 0F), new Vector3f(3F, 0F, 0F), new Vector3f(4F, 0F, 0F));

        /* Fold limit 2, distance 1: pushed 1 along target-to-root (-X). */
        Vector3f push = IKSolver.depenetration(positions, new Vector3f(1F, 0F, 0F));

        assertNotNull(push);
        assertVector(-1F, 0F, 0F, push);
    }

    @Test
    public void longestSegmentDominatesTheFoldLimit()
    {
        List<Vector3f> tail = chain(new Vector3f(0F, 0F, 0F), new Vector3f(0F, -5F, 0F), new Vector3f(0F, -6F, 0F), new Vector3f(0F, -7F, 0F));

        /* Lengths 5+1+1: the long bone folds back on the short ones, limit 3. */
        Vector3f push = IKSolver.depenetration(tail, new Vector3f(0F, -2F, 0F));

        assertNotNull(push);
        assertVector(0F, 1F, 0F, push);
    }
}
