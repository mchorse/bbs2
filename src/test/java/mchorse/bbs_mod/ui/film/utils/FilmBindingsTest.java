package mchorse.bbs_mod.ui.film.utils;

import mchorse.bbs_mod.camera.clips.modifiers.ShakeClip;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.ui.film.ICursor;
import mchorse.bbs_mod.ui.framework.elements.bindings.IBinding;
import mchorse.bbs_mod.ui.framework.elements.utils.KeyframeAccent;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class FilmBindingsTest
{
    private static class Cursor implements ICursor
    {
        public int tick;
        public boolean autoKey;
        public int tracksChanged;

        @Override
        public int getCursor()
        {
            return this.tick;
        }

        @Override
        public void setCursor(int tick)
        {
            this.tick = tick;
        }

        @Override
        public boolean isAutoKey()
        {
            return this.autoKey;
        }

        @Override
        public void markTracksChanged()
        {
            this.tracksChanged += 1;
        }
    }

    @Test
    public void staticCommitWritesPlainly()
    {
        Cursor cursor = new Cursor();
        ValueFloat value = new ValueFloat("f", 1F);
        IBinding<Double> binding = FilmBindings.value(cursor, value);

        binding.commit(2.5D);

        assertEquals(2.5F, value.getOriginalValue());
        assertFalse(value.isAnimated());
        assertEquals(0, cursor.tracksChanged);
    }

    @Test
    public void autoKeyCommitCreatesTrackAndKeysPlayhead()
    {
        Cursor cursor = new Cursor();
        ValueFloat value = new ValueFloat("f", 1F);
        IBinding<Double> binding = FilmBindings.value(cursor, value);

        cursor.tick = 10;
        cursor.autoKey = true;
        binding.commit(2D);

        assertTrue(value.isAnimated());
        assertEquals(1, value.getTrack().getKeyframes().size());
        assertEquals(10F, value.getTrack().getKeyframes().get(0).getTick());
        assertEquals(2F, value.evaluateAt(10));
        /* The static value stays authored — the edit went into the keyframe */
        assertEquals(1F, value.getOriginalValue());
        assertEquals(1, cursor.tracksChanged);
    }

    @Test
    public void animatedCommitKeysAtPlayheadWithoutTouchingStatic()
    {
        Cursor cursor = new Cursor();
        ValueFloat value = new ValueFloat("f", 1F);
        IBinding<Double> binding = FilmBindings.value(cursor, value);

        value.createTrack().insert(0, 1F);
        cursor.tick = 20;
        binding.commit(3D);

        assertEquals(2, value.getTrack().getKeyframes().size());
        assertEquals(3F, value.evaluateAt(20));
        assertEquals(1F, value.evaluateAt(0));
        assertEquals(1F, value.getOriginalValue());
        /* No track was created by this edit */
        assertEquals(0, cursor.tracksChanged);
    }

    @Test
    public void readEvaluatesAtThePlayhead()
    {
        Cursor cursor = new Cursor();
        ValueFloat value = new ValueFloat("f", 0F);
        IBinding<Double> binding = FilmBindings.value(cursor, value);

        value.createTrack().insert(0, 0F);
        value.getTrack().insert(20, 10F);
        cursor.tick = 10;

        assertEquals((double) value.evaluateAt(10), binding.read());
        assertEquals(10F, binding.displayTick());
    }

    @Test
    public void clipPropertiesUseClampedClipRelativeTicks()
    {
        Cursor cursor = new Cursor();
        ShakeClip clip = new ShakeClip();

        clip.tick.set(10);
        clip.duration.set(20);

        IBinding<Double> binding = FilmBindings.value(cursor, clip.shake);

        cursor.tick = 15;
        assertEquals(5F, binding.displayTick());

        cursor.tick = 100;
        assertEquals(20F, binding.displayTick());

        cursor.tick = 0;
        assertEquals(0F, binding.displayTick());

        /* Auto-keying from film cursor 15 lands the keyframe at clip tick 5 */
        cursor.tick = 15;
        cursor.autoKey = true;
        binding.commit(3D);

        assertEquals(5F, clip.shake.getTrack().getKeyframes().get(0).getTick());
    }

    @Test
    public void accentTracksPlayheadKeyframes()
    {
        Cursor cursor = new Cursor();
        ValueFloat value = new ValueFloat("f", 1F);
        IBinding<Double> binding = FilmBindings.value(cursor, value);

        assertEquals(KeyframeAccent.NONE, binding.accent());

        value.createTrack().insert(5, 1F);

        cursor.tick = 5;
        assertEquals(KeyframeAccent.KEYFRAME, binding.accent());

        cursor.tick = 6;
        assertEquals(KeyframeAccent.KEYFRAMABLE, binding.accent());
    }

    @Test
    public void supplierResolutionMakesFieldInert()
    {
        Cursor cursor = new Cursor();
        ValueFloat[] slot = {null};
        IBinding<Double> binding = FilmBindings.floatValue(cursor, () -> slot[0]);

        assertNull(binding.resolve());
        assertEquals(KeyframeAccent.NONE, binding.accent());

        /* Commit against nothing is a no-op, not a crash */
        binding.commit(5D);

        slot[0] = new ValueFloat("f", 1F);

        assertSame(slot[0], binding.resolve());

        binding.commit(5D);

        assertEquals(5F, slot[0].getOriginalValue());
    }
}
