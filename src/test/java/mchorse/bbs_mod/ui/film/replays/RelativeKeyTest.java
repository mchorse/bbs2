package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.camera.values.ValuePoint;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * The dope sheet's track keys: a property's path under the value that owns the rows, with that
 * owner's own segment dropped. Direct children keep their plain id; a nested leaf carries its
 * parent. That nesting is what keeps a replay's shadow offset apart from its position — flattening
 * the compound values left both as leaves named "x", "y" and "z", and keying them by id alone gave
 * two identical dope sheet rows and two identical entries in the add-track picker.
 */
public class RelativeKeyTest
{
    /** Stands in for a replay: a position axis beside a nested offset point, exactly the colliding shape. */
    private static class Owner extends ValueGroup
    {
        public final ValueDouble x = new ValueDouble("x", 0D);
        public final ValuePoint offset = new ValuePoint("shadow_offset", new Point(0, 0, 0));

        public Owner()
        {
            super("0");

            this.add(this.x);
            this.add(this.offset);
        }
    }

    @Test
    public void directChildKeepsItsId()
    {
        Owner owner = new Owner();

        assertEquals("x", UIReplaysEditor.relativeKey(owner, owner.x));
    }

    @Test
    public void nestedLeafCarriesItsParent()
    {
        Owner owner = new Owner();

        assertEquals("shadow_offset/x", UIReplaysEditor.relativeKey(owner, owner.offset.x));
        assertEquals("shadow_offset/y", UIReplaysEditor.relativeKey(owner, owner.offset.y));
        assertEquals("shadow_offset/z", UIReplaysEditor.relativeKey(owner, owner.offset.z));
    }

    @Test
    public void sameNamedAxesStayDistinct()
    {
        Owner owner = new Owner();

        assertNotEquals(
            UIReplaysEditor.relativeKey(owner, owner.x),
            UIReplaysEditor.relativeKey(owner, owner.offset.x),
            "a position axis and an offset axis of the same name must not share a key"
        );
    }

    @Test
    public void unrelatedOwnerFallsBackToTheId()
    {
        Owner owner = new Owner();

        assertEquals("x", UIReplaysEditor.relativeKey(new Owner(), owner.x), "a value outside the owner keeps its plain id");
    }
}
