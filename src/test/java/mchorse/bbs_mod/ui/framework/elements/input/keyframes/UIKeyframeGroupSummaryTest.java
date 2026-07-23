package mchorse.bbs_mod.ui.framework.elements.input.keyframes;

import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.graphs.IUIKeyframeGraph;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.graphs.KeyframeType;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The summary keyframe model: a group's header row carries one summary keyframe per
 * column (per distinct tick used anywhere in the group, nested subgroups included),
 * and each stands for every keyframe of the group at that tick. These tests cover the
 * group side (column enumeration, selection, removal) and the shared bulk operations
 * a summary press drives — dragging through the graph's setTick/moveSelectedBy,
 * removal, and clipboard duplication — asserting relative timing is preserved.
 */
public class UIKeyframeGroupSummaryTest
{
    private static final float EPSILON = 0.0001F;

    /* Fixture: a group with two direct sheets and one sheet nested in a child group,
     * plus an unrelated sheet outside the group. Ticks overlap so the columns are
     * 0 (all three sheets), 10 (x and y), 20 (x only) and 30 (nested z only).
     *
     * limb/x: 0, 10, 20
     * limb/y: 0, 10
     * limb/child/z: 0, 30 (nested)
     * other: 0, 7
     */

    private UIKeyframeSheet x;
    private UIKeyframeSheet y;
    private UIKeyframeSheet z;
    private UIKeyframeSheet other;

    private UIKeyframeGroup group()
    {
        this.x = sheet("limb/x", 0, 10, 20);
        this.y = sheet("limb/y", 0, 10);
        this.z = sheet("limb/child/z", 0, 30);
        this.other = sheet("other", 0, 7);

        UIKeyframeGroup group = new UIKeyframeGroup(IKey.constant("limb"), 0xff8800);
        UIKeyframeGroup child = new UIKeyframeGroup(IKey.constant("child"), 0x88ff00);

        group.add(this.x);
        group.add(this.y);
        group.add(child);
        child.add(this.z);

        return group;
    }

    private TestGraph graph()
    {
        return new TestGraph(this.other, this.x, this.y, this.z);
    }

    private static UIKeyframeSheet sheet(String id, float... ticks)
    {
        KeyframeChannel<Float> channel = new KeyframeChannel<>(id, KeyframeFactories.FLOAT);

        for (float tick : ticks)
        {
            channel.insert(tick, tick);
        }

        return new UIKeyframeSheet(id, IKey.constant(id), 0xffffff, false, channel, null);
    }

    private static List<Float> ticks(UIKeyframeSheet sheet)
    {
        List<Float> ticks = new ArrayList<>();

        for (Object o : sheet.channel.getKeyframes())
        {
            ticks.add(((Keyframe) o).getTick());
        }

        return ticks;
    }

    private static void assertTicks(UIKeyframeSheet sheet, float... expected)
    {
        List<Float> actual = ticks(sheet);

        assertEquals(expected.length, actual.size(), "keyframe count of " + sheet.id);

        for (int i = 0; i < expected.length; i++)
        {
            assertEquals(expected[i], actual.get(i), EPSILON, "tick " + i + " of " + sheet.id);
        }
    }

    private static List<Float> selectedTicks(UIKeyframeSheet sheet)
    {
        List<Float> ticks = new ArrayList<>();

        for (Keyframe keyframe : sheet.selection.getSelected())
        {
            ticks.add(keyframe.getTick());
        }

        ticks.sort(Float::compare);

        return ticks;
    }

    /* Summary columns (derived markers) */

    @Test
    public void summaryColumnsAreTheDistinctTicksAcrossTheGroupIncludingNestedSheets()
    {
        UIKeyframeGroup group = this.group();
        Map<Float, Boolean> columns = group.getSummaryColumns();

        assertEquals(new HashSet<>(Arrays.asList(0F, 10F, 20F, 30F)), columns.keySet());
        assertFalse(columns.values().contains(true));
    }

    @Test
    public void summaryColumnsOfAnEmptyGroupAreEmpty()
    {
        UIKeyframeGroup group = new UIKeyframeGroup(IKey.constant("empty"), 0);

        group.add(sheet("empty/a"));

        assertTrue(group.getSummaryColumns().isEmpty());
        assertFalse(group.isColumnSelected(0F));
    }

    @Test
    public void groupSheetsIncludeNestedGroupsSheets()
    {
        UIKeyframeGroup group = this.group();

        assertEquals(Arrays.asList(this.x, this.y, this.z), group.getSheets());
    }

    /* Selection through a summary keyframe */

    @Test
    public void selectColumnSelectsEveryKeyframeAtThatTickAndNothingElse()
    {
        UIKeyframeGroup group = this.group();

        group.selectColumn(0F);

        assertEquals(Arrays.asList(0F), selectedTicks(this.x));
        assertEquals(Arrays.asList(0F), selectedTicks(this.y));
        assertEquals(Arrays.asList(0F), selectedTicks(this.z));
        assertFalse(this.other.selection.hasAny());

        assertTrue(group.isColumnSelected(0F));
        assertFalse(group.isColumnSelected(10F));

        Map<Float, Boolean> columns = group.getSummaryColumns();

        assertTrue(columns.get(0F));
        assertFalse(columns.get(10F));
        assertFalse(columns.get(20F));
        assertFalse(columns.get(30F));
    }

    @Test
    public void isColumnSelectedRequiresTheWholeColumn()
    {
        UIKeyframeGroup group = this.group();

        /* tick 10 exists on both x and y; selecting it on x alone is not the column */
        this.x.selection.add(1);

        assertFalse(group.isColumnSelected(10F));

        this.y.selection.add(1);

        assertTrue(group.isColumnSelected(10F));
        assertFalse(group.isColumnSelected(99F));
    }

    @Test
    public void selectAllSelectsEveryKeyframeInTheGroupAndNothingElse()
    {
        UIKeyframeGroup group = this.group();

        group.selectAll();

        assertEquals(3, this.x.selection.getSelected().size());
        assertEquals(2, this.y.selection.getSelected().size());
        assertEquals(2, this.z.selection.getSelected().size());
        assertFalse(this.other.selection.hasAny());
    }

    @Test
    public void selectAfterScopesToTheGroup()
    {
        UIKeyframeGroup group = this.group();

        group.selectAfter(10F, 1);

        assertEquals(Arrays.asList(10F, 20F), selectedTicks(this.x));
        assertEquals(Arrays.asList(10F), selectedTicks(this.y));
        assertEquals(Arrays.asList(30F), selectedTicks(this.z));
        assertFalse(this.other.selection.hasAny());
    }

    /* Dragging: the graphs' setTick() moves the whole selection by one shared delta,
     * anchored on getSelected() — with a column selected that is the summary drag */

    @Test
    public void draggingAColumnSelectionMovesTheColumnTogether()
    {
        UIKeyframeGroup group = this.group();
        TestGraph graph = this.graph();

        group.selectColumn(10F);

        /* The dope sheet's dragKeyframes computes the pressed keyframe's target tick and
         * calls setTick; the anchor is the graph's first selected keyframe (x at tick 10) */
        Keyframe anchor = graph.getSelected();

        assertSame(this.x.channel.get(1), anchor);

        graph.setTick(anchor.getTick() + 5F, false);

        assertTicks(this.x, 0, 15, 20);
        assertTicks(this.y, 0, 15);
        assertTicks(this.z, 0, 30);
        assertTicks(this.other, 0, 7);
    }

    @Test
    public void draggingMultipleColumnsPreservesRelativeOffsets()
    {
        UIKeyframeGroup group = this.group();
        TestGraph graph = this.graph();

        group.selectColumn(0F);
        group.selectColumn(10F);
        graph.moveSelectedBy(2F, false);

        assertTicks(this.x, 2, 12, 20);
        assertTicks(this.y, 2, 12);
        assertTicks(this.z, 2, 30);
        assertTicks(this.other, 0, 7);
    }

    /* Deletion */

    @Test
    public void removeSelectedAfterColumnSelectionDeletesTheColumnOnly()
    {
        UIKeyframeGroup group = this.group();
        TestGraph graph = this.graph();

        group.selectColumn(0F);
        graph.removeSelected();

        assertTicks(this.x, 10, 20);
        assertTicks(this.y, 10);
        assertTicks(this.z, 30);
        assertTicks(this.other, 0, 7);
    }

    @Test
    public void removeColumnWipesTheColumnAndNotifiesEachTouchedChannel()
    {
        UIKeyframeGroup group = this.group();
        int[] notified = new int[1];
        boolean[] firstNotify = new boolean[1];
        boolean[] selectionIntactAtFirstNotify = new boolean[1];

        for (UIKeyframeSheet sheet : group.getSheets())
        {
            sheet.channel.postCallback((value, flag) -> notified[0]++);
        }

        this.other.channel.postCallback((value, flag) -> notified[0] += 100);

        /* The undo system snapshots the editor's selection at the FIRST channel
         * notification; the column must still be fully selected at that point, or
         * undo restores the first sheet's keyframes unselected */
        this.x.channel.preCallback((value, flag) ->
        {
            if (!firstNotify[0])
            {
                firstNotify[0] = true;
                selectionIntactAtFirstNotify[0] = group.isColumnSelected(0F);
            }
        });

        group.selectColumn(0F);
        group.removeColumn(0F);

        assertTrue(firstNotify[0]);
        assertTrue(selectionIntactAtFirstNotify[0]);

        assertTicks(this.x, 10, 20);
        assertTicks(this.y, 10);
        assertTicks(this.z, 30);
        assertFalse(this.x.selection.hasAny());
        assertTicks(this.other, 0, 7);

        /* one post notification per touched channel — the seam undo/dirty tracking hangs on */
        assertEquals(3, notified[0]);
    }

    /* Duplication / copy-paste: serialize the selection, parse it back and paste it at
     * a target tick — the earliest keyframe lands there, everything keeps its distance */

    @Test
    public void duplicatingColumnsThroughTheClipboardPreservesRelativeTiming()
    {
        UIKeyframeGroup group = this.group();
        TestGraph graph = this.graph();

        group.selectColumn(0F);
        group.selectColumn(10F);

        MapType data = UIKeyframes.serializeKeyframes(graph.getSheets());
        Map<String, UIKeyframes.PastedKeyframes> parsed = UIKeyframes.parseKeyframes(data);

        assertEquals(3, parsed.size());

        UIKeyframes.pasteAllKeyframes(graph.getSheets(), parsed, 100F);

        /* originals plus the copies, shifted so the earliest selected tick (0) sits at 100 */
        assertTicks(this.x, 0, 10, 20, 100, 110);
        assertTicks(this.y, 0, 10, 100, 110);
        assertTicks(this.z, 0, 30, 100);
        assertTicks(this.other, 0, 7);

        /* values ride along (each fixture keyframe's value equals its original tick) */
        assertEquals(0F, (Float) this.x.channel.get(3).getValue(), EPSILON);
        assertEquals(10F, (Float) this.x.channel.get(4).getValue(), EPSILON);
        assertEquals(0F, (Float) this.z.channel.get(2).getValue(), EPSILON);

        /* the pasted keyframes are selected, ready for a follow-up drag */
        assertTrue(this.x.selection.has(3));
        assertTrue(this.x.selection.has(4));
        assertTrue(this.y.selection.has(2));
        assertTrue(this.y.selection.has(3));
        assertTrue(this.z.selection.has(2));
    }

    /**
     * Minimal graph over a fixed sheet list. Only the data-driven parts of the interface
     * are exercised (the selection and bulk-edit default methods); everything requiring a
     * rendering context is a stub.
     */
    private static class TestGraph implements IUIKeyframeGraph
    {
        private final List<UIKeyframeSheet> sheets;

        public TestGraph(UIKeyframeSheet... sheets)
        {
            this.sheets = new ArrayList<>(Arrays.asList(sheets));
        }

        @Override
        public List<UIKeyframeSheet> getSheets()
        {
            return this.sheets;
        }

        @Override
        public UIKeyframeSheet getLastSheet()
        {
            return null;
        }

        @Override
        public void resetView()
        {}

        @Override
        public void selectByX(int mouseX)
        {}

        @Override
        public void selectInArea(Area area)
        {}

        @Override
        public UIKeyframeSheet getSheet(int mouseY)
        {
            return null;
        }

        @Override
        public Keyframe addKeyframe(int mouseX, int mouseY)
        {
            return null;
        }

        @Override
        public Pair<Keyframe, KeyframeType> findKeyframe(int mouseX, int mouseY)
        {
            return null;
        }

        @Override
        public int getKeyframeY(Keyframe keyframe)
        {
            return 0;
        }

        @Override
        public void pickKeyframe(Keyframe keyframe)
        {}

        @Override
        public void selectKeyframe(Keyframe keyframe)
        {}

        @Override
        public void resize()
        {}

        @Override
        public boolean mouseClicked(UIContext context)
        {
            return false;
        }

        @Override
        public void mouseReleased(UIContext context)
        {}

        @Override
        public void mouseScrolled(UIContext context)
        {}

        @Override
        public void handleMouse(UIContext context, int lastX, int lastY)
        {}

        @Override
        public void dragKeyframes(UIContext context, Pair<Keyframe, KeyframeType> type, int originalX, int originalY, float originalT, Object originalV)
        {}

        @Override
        public void render(UIContext context)
        {}

        @Override
        public void postRender(UIContext context)
        {}

        @Override
        public void saveState(MapType extra)
        {}

        @Override
        public void restoreState(MapType extra)
        {}
    }
}
