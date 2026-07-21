package mchorse.bbs_mod.film;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.ui.film.utils.undo.ValueChangeUndo;
import mchorse.bbs_mod.utils.colors.Colors;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Timeline markers: list mutations (add/remove with id renumbering), exact-tick
 * lookup, serialization round-trip (including the RGB color mask), and the
 * undo/redo shape the film editor produces for them — a {@link ValueChangeUndo}
 * of the whole markers list, resolved against the tree root by path, restoring
 * a marker with its original tick and color.
 */
public class MarkersTest
{
    /**
     * The film editor's undo entries pair {@code value.getPath()} with
     * {@code root.findRecursively(path)}. The fixture mirrors that shape
     * without instantiating {@link Film} (whose constructor pulls in the mod's
     * clip factories). The root id must be non-empty like a repository-loaded
     * film's (the film name): {@code findRecursively} treats segment 0 of a
     * path as the receiver's own id, so under an empty-id root a deep path like
     * {@code markers/0/color} would fast-path onto the direct child "markers"
     * and resolve to the wrong (shallow) value.
     */
    private ValueGroup root;
    private Markers markers;

    private void build()
    {
        this.root = new ValueGroup("film");
        this.markers = new Markers("markers");

        this.root.add(this.markers);
    }

    @Test
    public void testAddSeedsExactTickAndSequentialIds()
    {
        this.build();

        Marker a = this.markers.addMarker(17);
        Marker b = this.markers.addMarker(1234);

        assertEquals(2, this.markers.getList().size());
        assertEquals(17, a.tick.get());
        assertEquals(1234, b.tick.get());
        assertEquals("0", a.getId());
        assertEquals("1", b.getId());
        assertEquals(Marker.DEFAULT_COLOR, a.color.get());
        assertSame(this.markers, a.getParent());
    }

    @Test
    public void testDisplayLabelDefaultsToTickNumber()
    {
        this.build();

        Marker marker = this.markers.addMarker(285);

        assertEquals("285", marker.getDisplayLabel());

        marker.label.set("Intro");

        assertEquals("Intro", marker.getDisplayLabel());

        marker.label.set("");

        assertEquals("285", marker.getDisplayLabel());
    }

    @Test
    public void testGetMarkerMatchesExactTickOnly()
    {
        this.build();

        Marker a = this.markers.addMarker(20);

        assertSame(a, this.markers.getMarker(20));
        assertNull(this.markers.getMarker(19));
        assertNull(this.markers.getMarker(21));
    }

    @Test
    public void testRemoveRenumbersRemainingIds()
    {
        this.build();

        Marker a = this.markers.addMarker(5);
        Marker b = this.markers.addMarker(10);
        Marker c = this.markers.addMarker(15);

        this.markers.remove(b);

        assertEquals(2, this.markers.getList().size());
        assertSame(a, this.markers.getList().get(0));
        assertSame(c, this.markers.getList().get(1));
        assertEquals("0", a.getId());
        assertEquals("1", c.getId());
    }

    @Test
    public void testSerializationRoundTripKeepsTickColorAndLabel()
    {
        this.build();

        Marker a = this.markers.addMarker(42);
        this.markers.addMarker(360);

        a.color.set(0x336699);
        a.label.set("Chorus");

        BaseType data = this.markers.toData();
        Markers restored = new Markers("markers");

        restored.fromData(data);

        assertEquals(2, restored.getList().size());
        assertEquals(42, restored.getList().get(0).tick.get());
        assertEquals(0x336699, restored.getList().get(0).color.get());
        assertEquals("Chorus", restored.getList().get(0).getDisplayLabel());
        assertEquals(360, restored.getList().get(1).tick.get());
        assertEquals(Marker.DEFAULT_COLOR, restored.getList().get(1).color.get());
        assertEquals("360", restored.getList().get(1).getDisplayLabel());
    }

    @Test
    public void testColorMasksToRGBOnLoad()
    {
        this.build();

        Marker a = this.markers.addMarker(0);

        /* set() keeps whatever came in; the color subtype masks on load */
        a.color.set(0xAA336699);

        Markers restored = new Markers("markers");

        restored.fromData(this.markers.toData());

        assertEquals(0xAA336699 & Colors.RGB, restored.getList().get(0).color.get());
    }

    @Test
    public void testUndoRedoCreation()
    {
        this.build();

        BaseType before = this.markers.toData();
        Marker marker = this.markers.addMarker(77);

        marker.color.set(0x112233);

        BaseType after = this.markers.toData();
        ValueChangeUndo undo = new ValueChangeUndo(this.markers.getPath(), before, after);

        undo.undo(this.root);

        assertTrue(this.markers.getList().isEmpty());

        undo.redo(this.root);

        assertEquals(1, this.markers.getList().size());
        assertEquals(77, this.markers.getList().get(0).tick.get());
        assertEquals(0x112233, this.markers.getList().get(0).color.get());
    }

    @Test
    public void testUndoDeletionRestoresOriginalTickAndColor()
    {
        this.build();

        Marker a = this.markers.addMarker(30);
        Marker b = this.markers.addMarker(60);

        b.color.set(0x00FF88);
        b.label.set("Drop");

        BaseType before = this.markers.toData();

        this.markers.remove(b);

        BaseType after = this.markers.toData();
        ValueChangeUndo undo = new ValueChangeUndo(this.markers.getPath(), before, after);

        undo.undo(this.root);

        assertEquals(2, this.markers.getList().size());
        assertEquals(30, this.markers.getList().get(0).tick.get());
        assertEquals(60, this.markers.getList().get(1).tick.get());
        assertEquals(0x00FF88, this.markers.getList().get(1).color.get());
        assertEquals("Drop", this.markers.getList().get(1).label.get());

        /* fromData rebuilds instances: the restored marker equals b's data but is a fresh object */
        assertNotSame(b, this.markers.getList().get(1));
        assertEquals("1", this.markers.getList().get(1).getId());

        undo.redo(this.root);

        assertEquals(1, this.markers.getList().size());
        assertEquals(30, this.markers.getList().get(0).tick.get());
        assertNotSame(a, this.markers.getList().get(0));
    }

    @Test
    public void testLeafUndoKeepsMarkerInstance()
    {
        this.build();

        Marker marker = this.markers.addMarker(10);

        /* A color edit undoes at the leaf path, so the marker instance survives
         * (this is what keeps the marker panel open across value undos) */
        BaseType before = marker.color.toData();

        marker.color.set(0x445566);

        ValueChangeUndo undo = new ValueChangeUndo(marker.color.getPath(), before, marker.color.toData());

        undo.undo(this.root);

        assertSame(marker, this.markers.getList().get(0));
        assertEquals(Marker.DEFAULT_COLOR, marker.color.get());

        undo.redo(this.root);

        assertEquals(0x445566, marker.color.get());
    }
}