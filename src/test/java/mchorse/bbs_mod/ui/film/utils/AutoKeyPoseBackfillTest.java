package mchorse.bbs_mod.ui.film.utils;

import mchorse.bbs_mod.film.replays.ReplayKeyframes;
import mchorse.bbs_mod.settings.values.core.ValuePoseTransform;
import mchorse.bbs_mod.settings.values.core.ValuePoseTree;
import mchorse.bbs_mod.ui.film.ICursor;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import mchorse.bbs_mod.utils.pose.PoseTransform;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * Auto-key pose column backfill: when auto-key mode creates a new pose bone channel,
 * the new channel receives a keyframe at every tick where any sibling bone of the same
 * pose is already keyed, seeded with the new bone's current state — and nothing else
 * changes (no duplicates, no edits to existing channels, no-op with auto-key off).
 */
public class AutoKeyPoseBackfillTest
{
    private static final float EPSILON = 0.0001F;

    private static final ICursor AUTO_KEY_ON = new ICursor()
    {
        @Override
        public int getCursor()
        {
            return 0;
        }

        @Override
        public void setCursor(int tick)
        {}

        @Override
        public boolean isAutoKey()
        {
            return true;
        }
    };

    private static final ICursor AUTO_KEY_OFF = new ICursor()
    {
        @Override
        public int getCursor()
        {
            return 0;
        }

        @Override
        public void setCursor(int tick)
        {}
    };

    /* Fixture mirroring the request's example: an arm track keyed at 0/10/20 and a leg
     * track keyed at 5/20 (20 overlaps), then a head track is added seeded at tick 3. */

    private ValuePoseTree pose;
    private ValuePoseTransform head;
    private ReplayKeyframes animation;
    private KeyframeChannel<PoseTransform> armChannel;
    private KeyframeChannel<PoseTransform> legChannel;
    private KeyframeChannel<PoseTransform> headChannel;
    private PoseTransform headSeedValue;

    @SuppressWarnings("unchecked")
    private void build(float... armAndLegTicks)
    {
        this.pose = new ValuePoseTree("pose");

        ValuePoseTransform arm = this.pose.getOrCreateBone("arm");
        ValuePoseTransform leg = this.pose.getOrCreateBone("leg");

        this.head = this.pose.getOrCreateBone("head");
        this.animation = new ReplayKeyframes("keyframes");

        this.armChannel = this.animation.registerChannel("pose/arm", KeyframeFactories.POSE_TRANSFORM);
        this.legChannel = this.animation.registerChannel("pose/leg", KeyframeFactories.POSE_TRANSFORM);

        /* The freshly created head channel, seeded at the playhead like every new
         * track is — with the bone's current state (marked so tests can recognize it) */
        this.headChannel = this.animation.registerChannel("pose/head", KeyframeFactories.POSE_TRANSFORM);
        this.headSeedValue = new PoseTransform();
        this.headSeedValue.translate.x = 7F;
        this.headChannel.insert(3F, this.headSeedValue);
    }

    private void keyExample()
    {
        this.armChannel.insert(0F, new PoseTransform());
        this.armChannel.insert(10F, new PoseTransform());
        this.armChannel.insert(20F, new PoseTransform());
        this.legChannel.insert(5F, new PoseTransform());
        this.legChannel.insert(20F, new PoseTransform());
    }

    private static List<Float> ticks(KeyframeChannel<?> channel)
    {
        List<Float> ticks = new ArrayList<>();

        for (Keyframe<?> keyframe : channel.getKeyframes())
        {
            ticks.add(keyframe.getTick());
        }

        return ticks;
    }

    private static void assertTicks(KeyframeChannel<?> channel, float... expected)
    {
        List<Float> actual = ticks(channel);

        assertEquals(expected.length, actual.size(), "keyframe count of " + channel.getId());

        for (int i = 0; i < expected.length; i++)
        {
            assertEquals(expected[i], actual.get(i), EPSILON, "tick " + i + " of " + channel.getId());
        }
    }

    @Test
    public void backfillKeysTheUnionOfSiblingTicksWithoutTouchingSiblings()
    {
        this.build();
        this.keyExample();

        AutoKey.backfillPoseColumns(AUTO_KEY_ON, this.animation, this.head, this.headChannel);

        /* union of arm (0/10/20) and leg (5/20) plus the head's own seed at 3 */
        assertTicks(this.headChannel, 0, 3, 5, 10, 20);
        assertTicks(this.armChannel, 0, 10, 20);
        assertTicks(this.legChannel, 5, 20);
    }

    @Test
    public void backfilledKeyframesKeepTheNewBonesState()
    {
        this.build();
        this.keyExample();

        AutoKey.backfillPoseColumns(AUTO_KEY_ON, this.animation, this.head, this.headChannel);

        for (Keyframe<PoseTransform> keyframe : this.headChannel.getKeyframes())
        {
            /* every column holds the seed's pose (as an independent copy, so editing
             * one keyframe later can't smear into the others) */
            assertEquals(7F, keyframe.getValue().translate.x, EPSILON, "value at tick " + keyframe.getTick());

            if (keyframe.getTick() != 3F)
            {
                assertNotSame(this.headSeedValue, keyframe.getValue());
            }
        }
    }

    @Test
    public void poseWithNoExistingKeyframesBackfillsNothing()
    {
        this.build();

        AutoKey.backfillPoseColumns(AUTO_KEY_ON, this.animation, this.head, this.headChannel);

        assertTicks(this.headChannel, 3);
    }

    @Test
    public void existingKeyframesAtCollectedTicksAreKeptNotDuplicated()
    {
        this.build();
        this.keyExample();

        /* the head is seeded exactly on a column (10) — that keyframe must survive as-is */
        Keyframe<PoseTransform> seeded = this.headChannel.get(this.headChannel.insert(10F, this.headSeedValue));

        AutoKey.backfillPoseColumns(AUTO_KEY_ON, this.animation, this.head, this.headChannel);

        assertTicks(this.headChannel, 0, 3, 5, 10, 20);

        List<Keyframe<PoseTransform>> keyframes = this.headChannel.getKeyframes();

        assertSame(seeded, keyframes.get(3));
        assertSame(this.headSeedValue, keyframes.get(3).getValue());
    }

    @Test
    public void autoKeyOffLeavesTheNewTrackAlone()
    {
        this.build();
        this.keyExample();

        AutoKey.backfillPoseColumns(AUTO_KEY_OFF, this.animation, this.head, this.headChannel);

        assertTicks(this.headChannel, 3);
        assertTicks(this.armChannel, 0, 10, 20);
        assertTicks(this.legChannel, 5, 20);
    }

    @Test
    public void nonPosePropertiesAreIgnored()
    {
        this.build();
        this.keyExample();

        /* a bone that is not parented to a pose tree (no pose to mirror) is a no-op */
        ValuePoseTransform detached = new ValuePoseTransform("stray");
        KeyframeChannel<PoseTransform> channel = this.animation.registerChannel("stray", KeyframeFactories.POSE_TRANSFORM);

        channel.insert(3F, new PoseTransform());

        AutoKey.backfillPoseColumns(AUTO_KEY_ON, this.animation, detached, channel);

        assertTicks(channel, 3);
    }
}
