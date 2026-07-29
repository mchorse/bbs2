package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.ui.film.replays.UIReplaysEditorUtils.TrackCandidate;
import mchorse.bbs_mod.utils.clips.Clip;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What the dope sheet's add-track picker offers for a camera clip: the clip's own animatable
 * properties (nested groups included) plus the envelope's keyframes-mode factor, never the
 * timeline metrics the clips timeline owns, and never a property that already has a track.
 */
public class ClipTrackCandidatesTest
{
    private static class TestGroup extends ValueGroup
    {
        public final ValueDouble shift = new ValueDouble("shift", 0D);

        public TestGroup(String id)
        {
            super(id);

            this.add(this.shift);
        }
    }

    private static class TestClip extends Clip
    {
        public final ValueDouble x = new ValueDouble("x", 0D);
        public final ValueDouble fov = new ValueDouble("fov", 70D);
        public final TestGroup group = new TestGroup("group");

        public TestClip()
        {
            this.add(this.x);
            this.add(this.fov);
            this.add(this.group);
        }

        @Override
        protected Clip create()
        {
            return new TestClip();
        }
    }

    private static List<String> labels(Clip clip)
    {
        List<String> labels = new ArrayList<>();

        for (TrackCandidate candidate : UIReplaysEditorUtils.collectClipTrackCandidates(clip))
        {
            labels.add(candidate.label);
        }

        return labels;
    }

    @Test
    public void offersOwnProperties()
    {
        List<String> labels = labels(new TestClip());

        assertTrue(labels.contains("x"), "clip's own property is offered");
        assertTrue(labels.contains("fov"), "clip's own property is offered");
        assertTrue(labels.contains("group/shift"), "a nested group's leaf is offered by its path");
    }

    @Test
    public void offersEnvelopeFactorOnly()
    {
        List<String> labels = labels(new TestClip());

        assertTrue(labels.contains("envelope/factor"), "the keyframes-mode envelope factor is offered");
        assertFalse(labels.contains("envelope/enabled"), "the envelope's structural fields are not");
        assertFalse(labels.contains("envelope/mode"), "the envelope's structural fields are not");
        assertFalse(labels.contains("envelope/fadeIn"), "the envelope's structural fields are not");
        assertFalse(labels.contains("envelope/fadeOut"), "the envelope's structural fields are not");
    }

    @Test
    public void skipsTimelineMetrics()
    {
        List<String> labels = labels(new TestClip());

        assertFalse(labels.contains("enabled"), "clip metrics belong to the clips timeline");
        assertFalse(labels.contains("title"), "clip metrics belong to the clips timeline");
        assertFalse(labels.contains("layer"), "clip metrics belong to the clips timeline");
        assertFalse(labels.contains("tick"), "clip metrics belong to the clips timeline");
        assertFalse(labels.contains("duration"), "clip metrics belong to the clips timeline");
    }

    @Test
    public void reportsWhetherAPropertyIsAlreadyAnimated()
    {
        TestClip clip = new TestClip();

        clip.x.createTrack();

        int animated = 0;
        int plain = 0;

        for (TrackCandidate candidate : UIReplaysEditorUtils.collectClipTrackCandidates(clip))
        {
            /* Clip properties keep embedded tracks, so no cluster is involved */
            if (candidate.hasTrack(null))
            {
                animated += 1;

                assertEquals("x", candidate.label, "only the property given a track reports one");
            }
            else
            {
                plain += 1;
            }
        }

        assertEquals(1, animated);
        assertTrue(plain > 0, "the rest stay on offer");
    }
}
