package mchorse.bbs_mod.utils.joml;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link Matrices#lerp(Matrix4f, Matrix4f, float)} backs the anchor transition
 * blend in the film controller ({@code BaseFilmController.getTotalMatrix}): while
 * a form's anchor keyframe segment goes from one target to another, the rendered
 * matrix is {@code lerp(lastTarget, target, x)}, and the moment the segment ends
 * the code path switches to the raw target matrix. The blend must therefore land
 * exactly on its endpoint matrices, otherwise the switch shows up as a visible
 * snap on the transition's last frame. Anchor targets routinely carry scale
 * (form transforms, pose bones, attachment bone matrices), so endpoint exactness
 * has to hold for scaled — and mirrored — matrices, not just rigid ones.
 */
public class MatricesLerpTest
{
    private static final float EPSILON = 1e-4F;

    /* A step of 1e-4 in t legitimately moves the blend by ~span * 1e-4, so the
     * near-endpoint continuity checks allow that much drift — still far below
     * the pre-fix snap, which was on the order of the scale deviation itself */
    private static final float NEAR_EPSILON = 5e-3F;

    private static Matrix4f rigid()
    {
        return new Matrix4f().translation(5F, 2F, 1F).rotateY(0.8F).rotateX(-0.3F);
    }

    private static Matrix4f uniformScaled()
    {
        return rigid().scale(2F);
    }

    private static Matrix4f nonUniformScaled()
    {
        return rigid().scale(0.5F, 2F, 1.25F);
    }

    private static Matrix4f mirrored()
    {
        return rigid().scale(-1.5F, 1.5F, 1.5F);
    }

    private static Matrix4f other()
    {
        return new Matrix4f().translation(-3F, 0F, 4F).rotateZ(1.2F);
    }

    private static void assertMatrixEquals(Matrix4f expected, Matrix4f actual, float epsilon, String message)
    {
        float[] e = expected.get(new float[16]);
        float[] a = actual.get(new float[16]);

        for (int i = 0; i < 16; i++)
        {
            assertTrue(Math.abs(e[i] - a[i]) < epsilon, message + " — element " + i + " expected " + e[i] + " but was " + a[i] + "\nexpected:\n" + expected + "actual:\n" + actual);
        }
    }

    private void assertEndpoints(Matrix4f a, Matrix4f b, String label)
    {
        assertMatrixEquals(a, Matrices.lerp(a, b, 0F), EPSILON, label + ": t=0 must reproduce the first matrix");
        assertMatrixEquals(b, Matrices.lerp(a, b, 1F), EPSILON, label + ": t=1 must reproduce the second matrix");

        /* The film never evaluates the blend at exactly 1 — the segment switches to
         * the raw matrix first — so approaching the end must converge to it too */
        assertMatrixEquals(b, Matrices.lerp(a, b, 0.9999F), NEAR_EPSILON, label + ": t→1 must converge to the second matrix");
        assertMatrixEquals(a, Matrices.lerp(a, b, 0.0001F), NEAR_EPSILON, label + ": t→0 must converge to the first matrix");
    }

    @Test
    public void rigidEndpointsAreExact()
    {
        this.assertEndpoints(other(), rigid(), "rigid");
    }

    @Test
    public void uniformScaleEndpointsAreExact()
    {
        this.assertEndpoints(other(), uniformScaled(), "uniform scale");
    }

    @Test
    public void nonUniformScaleEndpointsAreExact()
    {
        this.assertEndpoints(other(), nonUniformScaled(), "non-uniform scale");
    }

    @Test
    public void mirroredEndpointsAreExact()
    {
        this.assertEndpoints(other(), mirrored(), "mirrored (negative scale)");
    }

    @Test
    public void scaleInterpolatesInsteadOfCollapsing()
    {
        Matrix4f a = rigid().scale(1F);
        Matrix4f b = rigid().scale(3F);
        Matrix4f half = Matrices.lerp(a, b, 0.5F);

        Vector3f scale = half.getScale(new Vector3f());

        assertTrue(Math.abs(scale.x - 2F) < EPSILON, "halfway scale x should be 2, was " + scale.x);
        assertTrue(Math.abs(scale.y - 2F) < EPSILON, "halfway scale y should be 2, was " + scale.y);
        assertTrue(Math.abs(scale.z - 2F) < EPSILON, "halfway scale z should be 2, was " + scale.z);
    }
}
