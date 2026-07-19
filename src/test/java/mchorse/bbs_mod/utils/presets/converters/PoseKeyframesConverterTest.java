package mchorse.bbs_mod.utils.presets.converters;

import mchorse.bbs_mod.data.DataToString;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import mchorse.bbs_mod.utils.pose.PoseTransform;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The keyframe preset conversion layer: a whole-pose channel saved by an older
 * version is split into a channel per bone, keyed by the bone's property path
 * and typed for the per-bone factory, with every bone keyed at every tick of
 * the original (a bone missing from a pose meant the default transform).
 */
public class PoseKeyframesConverterTest
{
    private static final float EPSILON = 0.0001F;

    /**
     * A trimmed run of the old format: three hermite keyframes, where the head
     * and body are posed throughout but the left shin only shows up at the
     * second tick.
     */
    private static final String LEGACY = """
        {
            "pose": {
                "type": "pose",
                "keyframes": [
                    {
                        "interp": "hermite",
                        "tick": 66.0,
                        "value": {
                            "pose": {
                                "1_head": {
                                    "r": [0.061086528, 0.25307262, 0.0],
                                    "s": [1.0, 1.0, 1.0],
                                    "t": [0.0, 0.0, 0.0],
                                    "fix": 0.0,
                                    "color": -1,
                                    "lighting": 0.0
                                },
                                "2_body": {
                                    "r": [0.0, 0.06981318, 0.0],
                                    "s": [1.0, 1.0, 1.0],
                                    "t": [0.0, 0.0, 0.0],
                                    "fix": 0.0,
                                    "color": -1,
                                    "lighting": 0.0
                                }
                            }
                        }
                    },
                    {
                        "interp": "hermite",
                        "tick": 67.153564,
                        "value": {
                            "pose": {
                                "1_head": {
                                    "r": [-0.18325934, 0.0, 0.0],
                                    "s": [1.0, 1.0, 1.0],
                                    "t": [0.0, 0.0, 0.0],
                                    "fix": 0.0,
                                    "color": -1,
                                    "lighting": 0.0
                                },
                                "2_body": {
                                    "r": [0.09599311, 0.0, 0.0],
                                    "s": [1.0, 1.0, 1.0],
                                    "t": [0.0, 0.0, 0.0],
                                    "fix": 0.0,
                                    "color": -1,
                                    "lighting": 0.0
                                },
                                "5_left_leg2": {
                                    "r": [-0.20071281, 0.0, 0.0],
                                    "s": [1.0, 1.0, 1.0],
                                    "t": [0.0, 0.0, 0.0],
                                    "fix": 0.0,
                                    "color": -1,
                                    "lighting": 0.0
                                }
                            }
                        }
                    },
                    {
                        "interp": "hermite",
                        "tick": 68.30712,
                        "value": {
                            "pose": {
                                "1_head": {
                                    "r": [-0.26179904, 0.0, 0.0],
                                    "s": [1.0, 1.0, 1.0],
                                    "t": [0.0, 0.0, 0.0],
                                    "fix": 0.0,
                                    "color": -1,
                                    "lighting": 0.0
                                },
                                "2_body": {
                                    "r": [0.0610865, 0.0, 0.0],
                                    "s": [1.0, 1.0, 1.0],
                                    "t": [0.0, 0.0, 0.0],
                                    "fix": 0.0,
                                    "color": -1,
                                    "lighting": 0.0
                                },
                                "5_left_leg2": {
                                    "r": [-0.43633196, 0.0, 0.0],
                                    "s": [1.0, 1.0, 1.0],
                                    "t": [0.0, 0.0, 0.0],
                                    "fix": 0.0,
                                    "color": -1,
                                    "lighting": 0.0
                                }
                            }
                        }
                    }
                ]
            }
        }
        """;

    private final PoseKeyframesConverter converter = new PoseKeyframesConverter();

    @Test
    public void currentDataIsLeftAloneAndConvertingTwiceChangesNothing()
    {
        MapType current = DataToString.mapFromString("{\"color\": {\"type\": \"color\", \"keyframes\": []}}");

        assertFalse(this.converter.isOld(current), "Nothing to convert without a pose channel");

        MapType once = this.converter.convert(DataToString.mapFromString(LEGACY));
        MapType twice = this.converter.convert(once);

        assertEquals(once.keys(), twice.keys(), "Converting twice gives the same result as once");
    }

    @Test
    public void wholePoseChannelBecomesOneChannelPerBone()
    {
        MapType legacy = DataToString.mapFromString(LEGACY);

        assertTrue(this.converter.isOld(legacy), "A pose typed channel is the old format");

        MapType converted = this.converter.convert(legacy);

        assertEquals(4, converted.size(), "One channel per posed bone, plus the original");

        for (String bone : new String[] {"1_head", "2_body", "5_left_leg2"})
        {
            MapType channel = converted.getMap("pose/" + bone);

            assertNotNull(channel, "Bone channels are keyed by their property path");
            assertEquals("pose_transform", channel.getString("type"), "Bones animate per transform now");
        }
    }

    /**
     * Mob forms and animation states still animate a pose as one whole channel,
     * and nothing in the data says which of the two a preset was saved for, so
     * the original stays on offer next to the bone tracks.
     */
    @Test
    public void theWholePoseChannelIsKeptForFormsThatStillUseIt()
    {
        MapType converted = this.converter.convert(DataToString.mapFromString(LEGACY));
        MapType pose = converted.getMap("pose");

        assertNotNull(pose, "The whole pose channel is still there");
        assertEquals("pose", pose.getString("type"));
        assertEquals(3, pose.getList("keyframes").size(), "Untouched");
    }

    @Test
    public void everyBoneIsKeyedAtEveryTickOfTheOriginalChannel()
    {
        MapType converted = this.converter.convert(DataToString.mapFromString(LEGACY));

        for (String bone : new String[] {"1_head", "2_body", "5_left_leg2"})
        {
            KeyframeChannel<PoseTransform> channel = read(converted, bone);

            assertEquals(3, channel.getKeyframes().size(), bone + " is keyed at every tick");
            assertEquals(66F, channel.get(0).getTick(), EPSILON);
            assertEquals(67.153564F, channel.get(1).getTick(), EPSILON);
            assertEquals(68.30712F, channel.get(2).getTick(), EPSILON);
        }
    }

    @Test
    public void aBoneMissingFromAPoseGetsTheDefaultTransform()
    {
        MapType converted = this.converter.convert(DataToString.mapFromString(LEGACY));
        KeyframeChannel<PoseTransform> shin = read(converted, "5_left_leg2");

        assertTrue(shin.get(0).getValue().isDefault(), "The shin eases out of the default it used to interpolate from");
        assertEquals(-0.20071281F, shin.get(1).getValue().rotate.x, EPSILON);
        assertEquals(-0.43633196F, shin.get(2).getValue().rotate.x, EPSILON);
    }

    @Test
    public void transformsAndKeyframeSettingsCarryOver()
    {
        MapType converted = this.converter.convert(DataToString.mapFromString(LEGACY));
        KeyframeChannel<PoseTransform> head = read(converted, "1_head");
        Keyframe<PoseTransform> first = head.get(0);

        assertEquals(0.061086528F, first.getValue().rotate.x, EPSILON);
        assertEquals(0.25307262F, first.getValue().rotate.y, EPSILON);
        assertEquals(Interpolations.HERMITE, first.getInterpolation().getInterp(), "Interpolation survives the split");
    }

    @Test
    public void bodyPartPosesKeepTheirFormPath()
    {
        MapType legacy = DataToString.mapFromString(LEGACY);
        MapType nested = new MapType();

        nested.put("0/pose", legacy.get("pose"));

        MapType converted = this.converter.convert(nested);

        assertNotNull(converted.getMap("0/pose/1_head"), "Bones stay on the form the pose belonged to");
        assertNull(converted.get("pose/1_head"));
    }

    /**
     * The bone tracks of a model's pose and the whole-pose channel of a mob form
     * never resolve to the same property, so a preset can carry both and each
     * side attaches only where it belongs.
     */
    @Test
    public void bonePathsNeverCollideWithTheWholePosePath()
    {
        MapType converted = this.converter.convert(DataToString.mapFromString(LEGACY));

        for (String key : converted.keys())
        {
            assertTrue(key.equals("pose") || key.startsWith("pose/"), key + " addresses the pose it came from");
        }
    }

    @Test
    public void otherEntriesPassThroughUntouched()
    {
        MapType legacy = DataToString.mapFromString(LEGACY);

        legacy.putBool("_CopyKeyframes", true);
        legacy.put("color", DataToString.mapFromString("{\"type\": \"color\", \"keyframes\": []}"));

        MapType converted = this.converter.convert(legacy);

        assertTrue(converted.getBool("_CopyKeyframes"), "The clipboard's verification key is kept");
        assertEquals("color", converted.getMap("color").getString("type"), "Current channels are carried over as they are");
    }

    private static KeyframeChannel<PoseTransform> read(MapType converted, String bone)
    {
        KeyframeChannel<PoseTransform> channel = new KeyframeChannel<>(bone, null);

        channel.fromData(converted.getMap("pose/" + bone));

        assertEquals(KeyframeFactories.POSE_TRANSFORM, channel.getFactory());

        return channel;
    }
}
