package mchorse.bbs_mod.utils.keyframes;

import mchorse.bbs_mod.forms.forms.utils.Anchor;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The value-domain half of the anchor transition: an anchor channel crossing
 * from one target to another emits blend states ({@code previous} + {@code x})
 * whose factor approaches 1 right before the ending keyframe's tick, and hands
 * off to the plain target value (or an {@code x = 0} state resolving to the
 * previous target) at the tick itself. The film controller renders these as
 * {@code lerp(previous, target, x)} vs the raw matrix, so any gap in this
 * sequence would show as a snap on the transition's boundary frames.
 */
public class AnchorChannelTransitionTest
{
    private static final float EPSILON = 1e-3F;

    private KeyframeChannel<Anchor> channel;

    private void build(Anchor first, Anchor second, Anchor third)
    {
        this.channel = new KeyframeChannel<>("anchor", KeyframeFactories.ANCHOR);

        this.channel.insert(0, first);
        this.channel.insert(10, second);
        this.channel.insert(20, third);
    }

    @Test
    public void blendFactorApproachesOneBeforeTheBoundary()
    {
        this.build(new Anchor(0, "", false, false), new Anchor(1, "", false, false), new Anchor(1, "", false, false));

        /* Sample the way playback does — fractional ticks every frame */
        for (float tick = 0.25F; tick < 10F; tick += 0.25F)
        {
            Anchor value = this.channel.interpolate(tick, null);

            assertNotNull(value.previous, "mid-transition value at " + tick + " must carry the previous target");
            assertEquals(0, value.previous.replay, "previous target at " + tick);
            assertEquals(1, value.replay, "new target at " + tick);
            assertEquals(tick / 10F, value.x, EPSILON, "linear blend factor at " + tick);
        }
    }

    @Test
    public void boundaryTickHandsOffToThePlainTarget()
    {
        this.build(new Anchor(0, "", false, false), new Anchor(1, "", false, false), new Anchor(1, "", false, false));

        /* At the ending keyframe's tick the segment [second, third] takes over;
         * same target on both sides means a plain value with no blend state */
        Anchor boundary = this.channel.interpolate(10F, null);

        assertNull(boundary.previous, "same-target segment must not blend");
        assertEquals(1, boundary.replay);

        /* And just before it, the blend still points at the same target with x ~ 1 */
        Anchor before = this.channel.interpolate(9.95F, null);

        assertNotNull(before.previous);
        assertTrue(before.x > 0.99F, "blend factor right before the boundary was " + before.x);
    }

    @Test
    public void chainedTransitionsStartAtThePreviousTarget()
    {
        this.build(new Anchor(0, "", false, false), new Anchor(1, "", false, false), new Anchor(2, "", false, false));

        /* At the middle keyframe's tick, the next transition starts at x = 0 with
         * previous = the just-finished target — the film controller's "only"
         * branch renders exactly that target, seamlessly continuing the blend
         * that just ended at x ~ 1 */
        Anchor boundary = this.channel.interpolate(10F, null);

        assertNotNull(boundary.previous, "chained transition must carry the previous target");
        assertEquals(1, boundary.previous.replay);
        assertEquals(2, boundary.replay);
        assertEquals(0F, boundary.x, EPSILON, "next transition starts at zero");

        Anchor after = this.channel.interpolate(10.25F, null);

        assertEquals(0.025F, after.x, EPSILON, "blend resumes continuously past the boundary");
    }
}
