package mchorse.bbs_mod.ui.framework.elements.bindings;

import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.camera.values.ValuePoint;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.utils.undo.IUndo;
import mchorse.bbs_mod.utils.undo.UndoManager;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class BindingsTest
{
    @Test
    public void floatBindingReadsAuthoredValueNotRuntime()
    {
        ValueFloat value = new ValueFloat("f", 1.5F);
        IBinding<Double> binding = Bindings.value(value);

        /* The evaluator parks runtime overrides on properties; an edit field
         * must keep showing the authored state. */
        value.setRuntimeValue(9F);

        assertEquals(1.5D, binding.read());
    }

    @Test
    public void floatBindingCommitsThroughSet()
    {
        ValueFloat value = new ValueFloat("f", 1.5F);
        IBinding<Double> binding = Bindings.value(value);

        binding.commit(2.5D);

        assertEquals(2.5F, value.getOriginalValue());
    }

    @Test
    public void boundedCommitClamps()
    {
        ValueFloat value = new ValueFloat("f", 0F, 0F, 1F);
        IBinding<Double> binding = Bindings.value(value);

        binding.commit(5D);

        assertEquals(1F, value.getOriginalValue());
    }

    @Test
    public void intBindingTruncates()
    {
        ValueInt value = new ValueInt("i", 0);
        IBinding<Double> binding = Bindings.value(value);

        binding.commit(3.9D);

        assertEquals(3, value.getOriginalValue());
    }

    @Test
    public void setBumpsRevisionExactlyOnce()
    {
        ValueFloat value = new ValueFloat("f", 0F);
        long before = BaseValue.getRevision();

        value.set(1F);

        assertEquals(before + 1, BaseValue.getRevision());
    }

    @Test
    public void childEditBubblesWithoutDoubleBump()
    {
        /* Ancestor bubbling goes through postNotify(BaseValue, int), which must
         * not count the same edit again. */
        ValuePoint point = new ValuePoint("p", new Point(0, 0, 0));
        long before = BaseValue.getRevision();

        point.x.set(1D);

        assertEquals(before + 1, BaseValue.getRevision());
    }

    @Test
    public void undoManagerBumpsOnRawApply()
    {
        /* Undo entries apply through raw fromData() without notifications —
         * the manager itself must make gated displays notice. */
        UndoManager<Object> manager = new UndoManager<>();
        IUndo<Object> undo = new IUndo<>()
        {
            @Override
            public IUndo<Object> noMerging()
            {
                return this;
            }

            @Override
            public boolean isMergeable(IUndo<Object> undo)
            {
                return false;
            }

            @Override
            public void merge(IUndo<Object> undo)
            {}

            @Override
            public void undo(Object context)
            {}

            @Override
            public void redo(Object context)
            {}
        };

        long before = BaseValue.getRevision();

        manager.pushApplyUndo(undo, null);

        assertTrue(BaseValue.getRevision() > before);

        before = BaseValue.getRevision();
        manager.undo(null);

        assertTrue(BaseValue.getRevision() > before);

        before = BaseValue.getRevision();
        manager.redo(null);

        assertTrue(BaseValue.getRevision() > before);
    }
}
