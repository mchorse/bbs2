package mchorse.bbs_mod.utils.pose;

import mchorse.bbs_mod.cubic.model.ArmorSlot;
import mchorse.bbs_mod.data.DataStorageUtils;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

import org.joml.Matrix3f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The legacy r2 fold: a second rotation from old data collapses into the single
 * rotate as the same composite rotation, and folded keyframes stay euler-continuous
 * with their neighbors so channels interpolate sane arcs (each decomposition alone
 * is correct but canonical, and adjacent canonical branches can be a half turn
 * apart around the gimbal band).
 */
public class TransformLegacyFoldTest
{
    private static final float EPSILON = 0.0001F;

    /* McHorse's report: authored as ZYX (91.5, 61.5, -10) degrees with a 38 degree
     * gizmo-space Y on top (stored radians carry the deg->rad float dust) */
    private static final Vector3f ROTATE = new Vector3f(1.5969821F, 1.0733823F, -0.17453279F);
    private static final Vector3f ROTATE2 = new Vector3f(0F, 0.6632245F, 0F);

    private static MapType transformData(Vector3f rotate, Vector3f rotate2)
    {
        MapType data = new MapType();

        data.put("t", DataStorageUtils.vector3fToData(new Vector3f()));
        data.put("s", DataStorageUtils.vector3fToData(new Vector3f(1F, 1F, 1F)));
        data.put("r", DataStorageUtils.vector3fToData(rotate));

        if (rotate2 != null)
        {
            data.put("r2", DataStorageUtils.vector3fToData(rotate2));
        }

        return data;
    }

    private static Matrix3f compose(Vector3f rotate, Vector3f rotate2)
    {
        Matrix3f matrix = new Matrix3f().rotationZ(rotate.z).rotateY(rotate.y).rotateX(rotate.x);

        if (rotate2 != null)
        {
            matrix.rotateZ(rotate2.z).rotateY(rotate2.y).rotateX(rotate2.x);
        }

        return matrix;
    }

    private static void assertSameRotation(Matrix3f expected, Vector3f euler, String message)
    {
        Matrix3f actual = new Matrix3f().rotationZ(euler.z).rotateY(euler.y).rotateX(euler.x);
        Matrix3f difference = new Matrix3f(expected).transpose().mul(actual);

        /* An identity product means the two rotations coincide */
        assertEquals(3F, difference.m00 + difference.m11 + difference.m22, 0.001F, message);
    }

    @Test
    public void foldedRotationIsTheExactOldComposite()
    {
        Transform transform = new Transform();

        transform.fromData(transformData(ROTATE, ROTATE2));

        assertSameRotation(compose(ROTATE, ROTATE2), transform.rotate, "The fold must reproduce rotate then rotate2, both local");

        /* The canonical decomposition McHorse observed, in degrees */
        assertEquals(139.1118F, MathUtils.toDeg(transform.rotate.x), 0.001F);
        assertEquals(43.2220F, MathUtils.toDeg(transform.rotate.y), 0.001F);
        assertEquals(47.6271F, MathUtils.toDeg(transform.rotate.z), 0.001F);
        assertTrue(transform.foldedRotation, "Folded values carry the flag for the channel continuity pass");
    }

    @Test
    public void dataWithoutR2IsNotFlagged()
    {
        Transform transform = new Transform();

        transform.fromData(transformData(ROTATE, null));

        assertEquals(ROTATE.x, transform.rotate.x, EPSILON);
        assertTrue(!transform.foldedRotation, "No fold, no flag");
    }

    /**
     * The film data from the report: bones by the gimbal band whose r2 animates.
     * Every folded keyframe must keep its composite rotation, and the euler the
     * pass leaves behind must sit no further from its predecessor than the raw
     * canonical decomposition would - the representation is the nearest among the
     * equivalents, so no branch flip ever inflates the interpolated arc.
     */
    @Test
    public void channelLoadKeepsFoldedKeyframesEulerContinuous()
    {
        Vector3f armRotate = new Vector3f(1.6580567F, -1.3177211F, 0.1483529F);
        Vector3f[] rotations = {new Vector3f(1.1955476F, -0.8028505F, 0.10471973F), armRotate, armRotate,
            new Vector3f(0.9424728F, 1.2653582F, -0.20943934F), new Vector3f(0.89011234F, 1.8936766F, -0.20943934F)};
        Vector3f[] rotations2 = {null, new Vector3f(0F, -0.715585F, 0F), new Vector3f(0F, -0.82030475F, 0F),
            null, new Vector3f(0.017453294F, 0.15707964F, 0.40142575F)};

        MapType channelData = new MapType();
        ListType keyframes = new ListType();

        for (int i = 0; i < rotations.length; i++)
        {
            MapType keyframe = new MapType();

            keyframe.putFloat("tick", i * 10);
            keyframe.put("value", transformData(rotations[i], rotations2[i]));
            keyframes.add(keyframe);
        }

        channelData.put("keyframes", keyframes);
        channelData.putString("type", "transform");

        KeyframeChannel<Transform> channel = new KeyframeChannel<>("transform", KeyframeFactories.TRANSFORM);

        channel.fromData(channelData);

        for (int i = 0; i < rotations.length; i++)
        {
            Transform value = channel.get(i).getValue();

            assertSameRotation(compose(rotations[i], rotations2[i]), value.rotate, "Keyframe " + i + " must keep its composite rotation");
            assertTrue(!value.foldedRotation, "The pass consumes the flag");

            if (i > 0 && rotations2[i] != null)
            {
                Vector3f previous = channel.get(i - 1).getValue().rotate;
                Vector3f canonical = compose(rotations[i], rotations2[i]).getEulerAnglesZYX(new Vector3f());
                float distance = distance(value.rotate, previous);

                assertTrue(distance <= distance(canonical, previous) + EPSILON, "Keyframe " + i + " must be no further from its predecessor than the canonical branch");
            }
        }
    }

    /**
     * The report's left leg pair pins the branch flip the pass exists for: the
     * canonical decomposition mirrors x/z by half a turn, while the equivalent
     * continuation runs y past the pole and stays near the previous keyframe.
     */
    @Test
    public void poleCrossingKeyframeContinuesPastThePoleInsteadOfFlipping()
    {
        Vector3f previous = new Vector3f(0.9424728F, 1.2653582F, -0.20943934F);
        Vector3f rotate = new Vector3f(0.89011234F, 1.8936766F, -0.20943934F);
        Vector3f rotate2 = new Vector3f(0.017453294F, 0.15707964F, 0.40142575F);

        MapType channelData = new MapType();
        ListType keyframes = new ListType();

        MapType first = new MapType();

        first.putFloat("tick", 0F);
        first.put("value", transformData(previous, null));
        keyframes.add(first);

        MapType second = new MapType();

        second.putFloat("tick", 10F);
        second.put("value", transformData(rotate, rotate2));
        keyframes.add(second);

        channelData.put("keyframes", keyframes);
        channelData.putString("type", "transform");

        KeyframeChannel<Transform> channel = new KeyframeChannel<>("transform", KeyframeFactories.TRANSFORM);

        channel.fromData(channelData);

        Vector3f folded = channel.get(1).getValue().rotate;

        assertSameRotation(compose(rotate, rotate2), folded, "The continued representation is still the composite rotation");

        /* Canonical would be (158.6, 67.8, 93.0) degrees - x and z mirrored a half
         * turn away from (54, 72.5, -12); the continuation lands on the branch
         * that runs y past the pole instead */
        assertEquals(-21.37F, MathUtils.toDeg(folded.x), 0.01F);
        assertEquals(112.16F, MathUtils.toDeg(folded.y), 0.01F);
        assertEquals(-87.03F, MathUtils.toDeg(folded.z), 0.01F);
    }

    private static float distance(Vector3f euler, Vector3f reference)
    {
        return Math.abs(euler.x - reference.x) + Math.abs(euler.y - reference.y) + Math.abs(euler.z - reference.z);
    }

    /**
     * Modern channels are untouched: an author winding a component past a half
     * turn between keyframes (a deliberate long spin) keeps those exact values.
     */
    @Test
    public void authoredWindingsAreNeverRewritten()
    {
        MapType channelData = new MapType();
        ListType keyframes = new ListType();
        float[] spins = {0F, 5.8F};

        for (int i = 0; i < spins.length; i++)
        {
            MapType keyframe = new MapType();

            keyframe.putFloat("tick", i * 10);
            keyframe.put("value", transformData(new Vector3f(spins[i], 0F, 0F), null));
            keyframes.add(keyframe);
        }

        channelData.put("keyframes", keyframes);
        channelData.putString("type", "transform");

        KeyframeChannel<Transform> channel = new KeyframeChannel<>("transform", KeyframeFactories.TRANSFORM);

        channel.fromData(channelData);

        assertEquals(5.8F, channel.get(1).getValue().rotate.x, EPSILON, "The authored near-full turn stays as written");
    }

    /**
     * Whole-pose channels get the same treatment per bone: each folded bone keeps
     * its composite rotation and lands on the branch nearest its predecessor.
     */
    @Test
    public void poseChannelKeepsPerBoneContinuity()
    {
        Vector3f legRotate = new Vector3f(0.7766683F, -1.4137094F, 0.13962603F);
        Vector3f legRotate2 = new Vector3f(0F, -0.34906587F, 0F);

        MapType first = new MapType();
        MapType firstBone = transformData(new Vector3f(0.7766683F, -1.4137094F, 0.20943917F), null);
        MapType firstPose = new MapType();
        MapType firstValue = new MapType();

        firstPose.put("leg", firstBone);
        firstValue.put("pose", firstPose);
        first.putFloat("tick", 0F);
        first.put("value", firstValue);

        MapType second = new MapType();
        MapType secondBone = transformData(legRotate, legRotate2);
        MapType secondPose = new MapType();
        MapType secondValue = new MapType();

        secondPose.put("leg", secondBone);
        secondValue.put("pose", secondPose);
        second.putFloat("tick", 10F);
        second.put("value", secondValue);

        MapType channelData = new MapType();
        ListType keyframes = new ListType();

        keyframes.add(first);
        keyframes.add(second);
        channelData.put("keyframes", keyframes);
        channelData.putString("type", "pose");

        KeyframeChannel<Pose> channel = new KeyframeChannel<>("pose", KeyframeFactories.POSE);

        channel.fromData(channelData);

        PoseTransform before = channel.get(0).getValue().transforms.get("leg");
        PoseTransform after = channel.get(1).getValue().transforms.get("leg");

        assertSameRotation(compose(legRotate, legRotate2), after.rotate, "The folded bone keeps its composite rotation");
        assertTrue(Math.abs(after.rotate.x - before.rotate.x) < MathUtils.PI / 2F, "x stays continuous across the pose keyframes");
        assertTrue(Math.abs(after.rotate.z - before.rotate.z) < MathUtils.PI / 2F, "z stays continuous across the pose keyframes");
    }

    /**
     * Armor slot files store rotations in degrees; the r2 fold is radian matrix
     * math, so the degrees must convert before the fold composes them.
     */
    @Test
    public void armorSlotFoldsDegreeRotationsInTheRightUnits()
    {
        MapType transform = new MapType();

        transform.put("t", DataStorageUtils.vector3fToData(new Vector3f()));
        transform.put("s", DataStorageUtils.vector3fToData(new Vector3f(1F, 1F, 1F)));
        transform.put("r", DataStorageUtils.vector3fToData(new Vector3f(91.5F, 61.5F, -10F)));
        transform.put("r2", DataStorageUtils.vector3fToData(new Vector3f(0F, 38F, 0F)));

        MapType data = new MapType();

        data.putString("group", "head");
        data.put("transform", transform);

        ArmorSlot slot = new ArmorSlot();

        slot.fromData(data);

        Vector3f expectedRotate = new Vector3f(MathUtils.toRad(91.5F), MathUtils.toRad(61.5F), MathUtils.toRad(-10F));
        Vector3f expectedRotate2 = new Vector3f(0F, MathUtils.toRad(38F), 0F);

        assertSameRotation(compose(expectedRotate, expectedRotate2), slot.transform.rotate, "Degrees convert to radians BEFORE the fold");
        assertEquals("head", slot.group);

        /* And the degree data itself stays untouched for any later re-read */
        assertEquals(38F, DataStorageUtils.vector3fFromData(transform.getList("r2")).y, EPSILON, "The source data is not mutated");
    }
}
