package mchorse.bbs_mod.ui.framework.elements.bindings;

import mchorse.bbs_mod.settings.values.base.BaseValueBasic;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Sync.render ignores the UIContext, so the freshness behavior is exercised
 * headlessly by rendering with null.
 */
public class SyncTest
{
    /* Mutable test binding: target swappable, tick steerable, reads/commits a ValueFloat. */
    private static class TestBinding implements IBinding<Double>
    {
        public ValueFloat target;
        public float tick;

        public TestBinding(ValueFloat target)
        {
            this.target = target;
        }

        @Override
        public BaseValueBasic<?> resolve()
        {
            return this.target;
        }

        @Override
        public Double read()
        {
            return this.target.getOriginalValue().doubleValue();
        }

        @Override
        public void commit(Double value)
        {
            this.target.set(value.floatValue());
        }

        @Override
        public float displayTick()
        {
            return this.tick;
        }
    }

    private boolean busy;

    @Test
    public void refreshesOnceUntilEdited()
    {
        ValueFloat value = new ValueFloat("f", 1F);
        TestBinding binding = new TestBinding(value);
        List<Double> displayed = new ArrayList<>();
        Sync<Double> sync = new Sync<>(binding, () -> false, displayed::add);

        sync.render(null);
        sync.render(null);
        sync.render(null);

        assertEquals(List.of(1D), displayed);

        value.set(2F);
        sync.render(null);
        sync.render(null);

        assertEquals(List.of(1D, 2D), displayed);
    }

    @Test
    public void tickMoveRefreshesWithoutEdit()
    {
        ValueFloat value = new ValueFloat("f", 1F);
        TestBinding binding = new TestBinding(value);
        List<Double> displayed = new ArrayList<>();
        Sync<Double> sync = new Sync<>(binding, () -> false, displayed::add);

        sync.render(null);
        sync.render(null);

        binding.tick = 5;
        sync.render(null);
        sync.render(null);

        assertEquals(List.of(1D, 1D), displayed);
    }

    @Test
    public void busyDefersRefreshUntilReleased()
    {
        ValueFloat value = new ValueFloat("f", 1F);
        TestBinding binding = new TestBinding(value);
        List<Double> displayed = new ArrayList<>();
        Sync<Double> sync = new Sync<>(binding, () -> this.busy, displayed::add);

        sync.render(null);
        assertEquals(List.of(1D), displayed);

        this.busy = true;
        value.set(2F);
        sync.render(null);

        /* Nothing pushed while interacting; the cache stays unmarked... */
        assertEquals(List.of(1D), displayed);

        this.busy = false;
        sync.render(null);

        /* ...so the pending change lands as soon as the interaction ends. */
        assertEquals(List.of(1D, 2D), displayed);
    }

    @Test
    public void nullTargetIsInertAndRecovers()
    {
        ValueFloat value = new ValueFloat("f", 1F);
        TestBinding binding = new TestBinding(value);
        List<Double> displayed = new ArrayList<>();
        Sync<Double> sync = new Sync<>(binding, () -> false, displayed::add);

        sync.render(null);
        assertEquals(List.of(1D), displayed);

        binding.target = null;
        sync.render(null);
        sync.render(null);
        assertEquals(List.of(1D), displayed);

        /* Re-resolving after inertness refreshes even with no edit in between. */
        binding.target = value;
        sync.render(null);
        assertEquals(List.of(1D, 1D), displayed);
    }

    @Test
    public void targetSwapRefreshesWithoutEdit()
    {
        ValueFloat a = new ValueFloat("a", 1F);
        ValueFloat b = new ValueFloat("b", 2F);
        TestBinding binding = new TestBinding(a);
        List<Double> displayed = new ArrayList<>();
        Sync<Double> sync = new Sync<>(binding, () -> false, displayed::add);

        sync.render(null);
        binding.target = b;
        sync.render(null);

        assertEquals(List.of(1D, 2D), displayed);
    }
}
