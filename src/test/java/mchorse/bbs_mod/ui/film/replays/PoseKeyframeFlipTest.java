package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeShape;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import mchorse.bbs_mod.utils.pose.Pose;
import mchorse.bbs_mod.utils.pose.PoseTransform;
import mchorse.bbs_mod.utils.pose.Transform;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * The pose keyframe flip's data primitives: the transform mirror, the flip
 * partner name resolution, the tick-preserving keyframe content swap, and the
 * per-axis bezier handle treatment of {@link UIReplaysEditorUtils#flipPoseKeyframe}.
 */
public class PoseKeyframeFlipTest
{
    private static final float EPSILON = 0.0001F;

    private static PoseTransform poseTransform(float tx, float ty, float tz, float rx, float ry, float rz)
    {
        PoseTransform transform = new PoseTransform();

        transform.translate.set(tx, ty, tz);
        transform.rotate.set(rx, ry, rz);

        return transform;
    }

    @Test
    public void transformFlipMirrorsAcrossSymmetryPlane()
    {
        Transform transform = poseTransform(1F, 2F, 3F, 0.5F, 0.25F, -0.75F);

        transform.scale.set(2F, 3F, 4F);
        transform.flip();

        assertEquals(-1F, transform.translate.x, EPSILON);
        assertEquals(2F, transform.translate.y, EPSILON);
        assertEquals(3F, transform.translate.z, EPSILON);
        assertEquals(0.5F, transform.rotate.x, EPSILON);
        assertEquals(-0.25F, transform.rotate.y, EPSILON);
        assertEquals(0.75F, transform.rotate.z, EPSILON);
        assertEquals(2F, transform.scale.x, EPSILON);
        assertEquals(3F, transform.scale.y, EPSILON);
        assertEquals(4F, transform.scale.z, EPSILON);
    }

    @Test
    public void flipPartnerResolvesExplicitMapInBothDirections()
    {
        Map<String, String> flippedParts = new HashMap<>();

        flippedParts.put("left_arm", "right_custom");

        assertEquals("right_custom", Pose.getFlipPartner(flippedParts, "left_arm"));
        assertEquals("left_arm", Pose.getFlipPartner(flippedParts, "right_custom"));

        /* A bone the map doesn't cover falls back to the left/right name patterns */
        assertEquals("right_leg", Pose.getFlipPartner(flippedParts, "left_leg"));
    }

    @Test
    public void flipPartnerFallsBackToNamePatterns()
    {
        assertEquals("right_arm", Pose.getFlipPartner(null, "left_arm"));
        assertEquals("arm_l", Pose.getFlipPartner(null, "arm_r"));
        assertNull(Pose.getFlipPartner(null, "body"));
        assertNull(Pose.getFlipPartner(null, null));
    }

    @Test
    public void poseFlipStillSwapsAndMirrorsPairs()
    {
        Pose pose = new Pose();

        pose.transforms.put("left_arm", poseTransform(1F, 0F, 0F, 0F, 0.5F, 0F));
        pose.transforms.put("right_arm", poseTransform(2F, 0F, 0F, 0F, 0.25F, 0F));
        pose.transforms.put("body", poseTransform(3F, 0F, 0F, 1F, 1F, 1F));

        pose.flip(null);

        /* The pair trades places and mirrors, the centre bone mirrors in place */
        assertEquals(-2F, pose.transforms.get("left_arm").translate.x, EPSILON);
        assertEquals(-0.25F, pose.transforms.get("left_arm").rotate.y, EPSILON);
        assertEquals(-1F, pose.transforms.get("right_arm").translate.x, EPSILON);
        assertEquals(-0.5F, pose.transforms.get("right_arm").rotate.y, EPSILON);
        assertEquals(-3F, pose.transforms.get("body").translate.x, EPSILON);
        assertEquals(1F, pose.transforms.get("body").rotate.x, EPSILON);
        assertEquals(-1F, pose.transforms.get("body").rotate.y, EPSILON);
        assertEquals(-1F, pose.transforms.get("body").rotate.z, EPSILON);
    }

    @Test
    public void swapContentTradesEverythingButTheTick()
    {
        PoseTransform valueA = poseTransform(1F, 0F, 0F, 0F, 0F, 0F);
        PoseTransform valueB = poseTransform(2F, 0F, 0F, 0F, 0F, 0F);
        Keyframe<PoseTransform> a = new Keyframe<>("", KeyframeFactories.POSE_TRANSFORM, 5F, valueA);
        Keyframe<PoseTransform> b = new Keyframe<>("", KeyframeFactories.POSE_TRANSFORM, 9F, valueB);

        a.setDuration(2F);
        a.setShape(KeyframeShape.CIRCLE);
        a.setColor(Color.rgb(0xFF0000));
        a.getInterpolation().setInterp(Interpolations.BEZIER);
        a.setLy(0, 2F);

        a.swapContent(b);

        assertEquals(5F, a.getTick(), EPSILON);
        assertEquals(9F, b.getTick(), EPSILON);

        /* The value objects trade by reference */
        assertSame(valueB, a.getValue());
        assertSame(valueA, b.getValue());

        assertEquals(0F, a.getDuration(), EPSILON);
        assertEquals(2F, b.getDuration(), EPSILON);
        assertEquals(KeyframeShape.SQUARE, a.getShape());
        assertEquals(KeyframeShape.CIRCLE, b.getShape());
        assertNull(a.getColor());
        assertEquals(0xFF0000, b.getColor().getRGBColor());
        assertEquals(Interpolations.LINEAR, a.getInterpolation().getInterp());
        assertEquals(Interpolations.BEZIER, b.getInterpolation().getInterp());

        /* The per-axis handle lists moved over whole (a materialized them, b had none) */
        assertNull(a.ly_m);
        assertEquals(2F, b.getLy(0), EPSILON);
    }

    @Test
    public void flipPoseKeyframeMirrorsValueAndFlippedAxisHandles()
    {
        Keyframe<PoseTransform> keyframe = new Keyframe<>("", KeyframeFactories.POSE_TRANSFORM, 0F, poseTransform(1F, 2F, 3F, 0.5F, 0.25F, -0.75F));

        /* Value offsets on a flipped (tx, ry) and an unflipped (ty) axis, and a time offset */
        keyframe.setLy(0, 2F);
        keyframe.setRy(7, 3F);
        keyframe.setLy(1, 4F);
        keyframe.setLx(0, 8F);

        UIReplaysEditorUtils.flipPoseKeyframe(keyframe);

        assertEquals(-1F, keyframe.getValue().translate.x, EPSILON);
        assertEquals(-0.25F, keyframe.getValue().rotate.y, EPSILON);
        assertEquals(0.75F, keyframe.getValue().rotate.z, EPSILON);

        /* Only the sign-changing components' value offsets follow; time offsets stay */
        assertEquals(-2F, keyframe.getLy(0), EPSILON);
        assertEquals(-3F, keyframe.getRy(7), EPSILON);
        assertEquals(4F, keyframe.getLy(1), EPSILON);
        assertEquals(8F, keyframe.getLx(0), EPSILON);
    }

    @Test
    public void flipPoseKeyframeKeepsFlatHandlesUnmaterialized()
    {
        Keyframe<PoseTransform> keyframe = new Keyframe<>("", KeyframeFactories.POSE_TRANSFORM, 0F, poseTransform(1F, 0F, 0F, 0F, 0F, 0F));

        UIReplaysEditorUtils.flipPoseKeyframe(keyframe);

        assertEquals(-1F, keyframe.getValue().translate.x, EPSILON);
        assertNull(keyframe.ly_m);
    }
}
