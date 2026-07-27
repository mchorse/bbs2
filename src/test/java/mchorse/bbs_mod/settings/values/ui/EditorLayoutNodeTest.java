package mchorse.bbs_mod.settings.values.ui;

import mchorse.bbs_mod.settings.values.ui.layout.EditorLayoutNode;
import mchorse.bbs_mod.settings.values.ui.layout.PanelNode;
import mchorse.bbs_mod.settings.values.ui.layout.SplitterNode;
import mchorse.bbs_mod.settings.values.ui.layout.StackNode;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class EditorLayoutNodeTest
{
    /* Drop zone resolution */

    @Test
    public void resolveDropZoneCenterAndEdges()
    {
        /* 200x100 cell, band 25: uniform thickness on all four sides */
        assertEquals(EditorLayoutNode.ZONE_CENTER, EditorLayoutNode.resolveDropZone(100, 50, 200, 100, 0, 25));
        assertEquals(EditorLayoutNode.EDGE_LEFT, EditorLayoutNode.resolveDropZone(10, 50, 200, 100, 0, 25));
        assertEquals(EditorLayoutNode.EDGE_RIGHT, EditorLayoutNode.resolveDropZone(190, 50, 200, 100, 0, 25));
        assertEquals(EditorLayoutNode.EDGE_TOP, EditorLayoutNode.resolveDropZone(100, 10, 200, 100, 0, 25));
        assertEquals(EditorLayoutNode.EDGE_BOTTOM, EditorLayoutNode.resolveDropZone(100, 90, 200, 100, 0, 25));
    }

    @Test
    public void resolveDropZoneBandIsUniformOnWideCells()
    {
        /* On a 1000x100 cell the left band is 25 deep, not 20% of the width */
        assertEquals(EditorLayoutNode.ZONE_CENTER, EditorLayoutNode.resolveDropZone(30, 50, 1000, 100, 0, 25));
        assertEquals(EditorLayoutNode.EDGE_LEFT, EditorLayoutNode.resolveDropZone(24, 50, 1000, 100, 0, 25));
    }

    @Test
    public void resolveDropZoneCornersPickNearestEdge()
    {
        assertEquals(EditorLayoutNode.EDGE_LEFT, EditorLayoutNode.resolveDropZone(5, 10, 200, 100, 0, 25));
        assertEquals(EditorLayoutNode.EDGE_TOP, EditorLayoutNode.resolveDropZone(10, 5, 200, 100, 0, 25));
        assertEquals(EditorLayoutNode.EDGE_RIGHT, EditorLayoutNode.resolveDropZone(195, 90, 200, 100, 0, 25));
        assertEquals(EditorLayoutNode.EDGE_BOTTOM, EditorLayoutNode.resolveDropZone(190, 95, 200, 100, 0, 25));
    }

    @Test
    public void resolveDropZoneBandBoundaryIsExclusive()
    {
        /* Exactly on the band boundary counts as center, so the mapping is deterministic */
        assertEquals(EditorLayoutNode.ZONE_CENTER, EditorLayoutNode.resolveDropZone(25, 50, 200, 100, 0, 25));
    }

    @Test
    public void resolveDropZoneTabStripWinsOverEdges()
    {
        /* Points inside the tab strip are the tab zone even in the corner bands */
        assertEquals(EditorLayoutNode.ZONE_CENTER, EditorLayoutNode.resolveDropZone(5, 10, 200, 100, 20, 25));
        assertEquals(EditorLayoutNode.ZONE_CENTER, EditorLayoutNode.resolveDropZone(100, 5, 200, 100, 20, 25));
        /* Just below the strip the top band still works */
        assertEquals(EditorLayoutNode.EDGE_TOP, EditorLayoutNode.resolveDropZone(100, 22, 200, 100, 20, 25));
    }

    @Test
    public void resolveDropZoneOutsideIsNone()
    {
        assertEquals(EditorLayoutNode.ZONE_NONE, EditorLayoutNode.resolveDropZone(-1, 50, 200, 100, 0, 25));
        assertEquals(EditorLayoutNode.ZONE_NONE, EditorLayoutNode.resolveDropZone(200, 50, 200, 100, 0, 25));
        assertEquals(EditorLayoutNode.ZONE_NONE, EditorLayoutNode.resolveDropZone(100, 100, 200, 100, 0, 25));
    }

    @Test
    public void dropPreviewRectMatchesSplitOutcome()
    {
        assertArrayEqualsF(new float[] {0F, 0F, 0.5F, 1F}, EditorLayoutNode.dropPreviewRect(EditorLayoutNode.EDGE_LEFT));
        assertArrayEqualsF(new float[] {0.5F, 0F, 0.5F, 1F}, EditorLayoutNode.dropPreviewRect(EditorLayoutNode.EDGE_RIGHT));
        assertArrayEqualsF(new float[] {0F, 0F, 1F, 0.5F}, EditorLayoutNode.dropPreviewRect(EditorLayoutNode.EDGE_TOP));
        assertArrayEqualsF(new float[] {0F, 0.5F, 1F, 0.5F}, EditorLayoutNode.dropPreviewRect(EditorLayoutNode.EDGE_BOTTOM));
        assertArrayEqualsF(new float[] {0F, 0F, 1F, 1F}, EditorLayoutNode.dropPreviewRect(EditorLayoutNode.ZONE_CENTER));
    }

    /* Splitting out of the panel's own stack (the reproducible bug: dragging the active
     * tab of a two-tab cell to its own edge used to be silently ignored) */

    @Test
    public void selfSplitFromTwoTabStackBottom()
    {
        EditorLayoutNode root = stack("a", "b");
        EditorLayoutNode result = EditorLayoutNode.copyWithInsertSplitAt(root, "a", "a", EditorLayoutNode.EDGE_BOTTOM);

        SplitterNode splitter = asSplitter(result);

        assertTrue(splitter.isHorizontal());
        assertEquals(0.5F, splitter.getRatio());
        assertEquals("b", asPanel(splitter.getFirst()).getPanelId());
        assertEquals("a", asPanel(splitter.getSecond()).getPanelId());
        validate(result, "a", "b");
    }

    @Test
    public void selfSplitFromTwoTabStackAllEdges()
    {
        EditorLayoutNode root = stack("a", "b");

        SplitterNode top = asSplitter(EditorLayoutNode.copyWithInsertSplitAt(root, "a", "a", EditorLayoutNode.EDGE_TOP));
        assertTrue(top.isHorizontal());
        assertEquals("a", asPanel(top.getFirst()).getPanelId());

        SplitterNode left = asSplitter(EditorLayoutNode.copyWithInsertSplitAt(root, "a", "a", EditorLayoutNode.EDGE_LEFT));
        assertFalse(left.isHorizontal());
        assertEquals("a", asPanel(left.getFirst()).getPanelId());

        SplitterNode right = asSplitter(EditorLayoutNode.copyWithInsertSplitAt(root, "a", "a", EditorLayoutNode.EDGE_RIGHT));
        assertFalse(right.isHorizontal());
        assertEquals("a", asPanel(right.getSecond()).getPanelId());

        SplitterNode bottom = asSplitter(EditorLayoutNode.copyWithInsertSplitAt(root, "a", "a", EditorLayoutNode.EDGE_BOTTOM));
        assertTrue(bottom.isHorizontal());
        assertEquals("a", asPanel(bottom.getSecond()).getPanelId());
    }

    @Test
    public void selfSplitFromThreeTabStackKeepsRemainingStack()
    {
        EditorLayoutNode root = stack("a", "b", "c");
        EditorLayoutNode result = EditorLayoutNode.copyWithInsertSplitAt(root, "a", "a", EditorLayoutNode.EDGE_RIGHT);

        SplitterNode splitter = asSplitter(result);
        StackNode remaining = (StackNode) splitter.getFirst();

        assertEquals(Arrays.asList("b", "c"), remaining.getPanelIds());
        assertEquals("b", remaining.getActivePanelId());
        assertEquals("a", asPanel(splitter.getSecond()).getPanelId());
        validate(result, "a", "b", "c");
    }

    @Test
    public void selfSplitOfLonePanelIsNoOp()
    {
        EditorLayoutNode root = new SplitterNode(false, 0.5F, new PanelNode("a"), new PanelNode("b"));

        assertSame(root, EditorLayoutNode.copyWithInsertSplitAt(root, "a", "a", EditorLayoutNode.EDGE_BOTTOM));
    }

    /* Cross-cell splits */

    @Test
    public void crossCellSplitCollapsesSourceSplitter()
    {
        EditorLayoutNode root = new SplitterNode(false, 0.3F, new PanelNode("a"), new PanelNode("b"));
        EditorLayoutNode result = EditorLayoutNode.copyWithInsertSplitAt(root, "b", "a", EditorLayoutNode.EDGE_TOP);

        SplitterNode splitter = asSplitter(result);

        assertTrue(splitter.isHorizontal());
        assertEquals("a", asPanel(splitter.getFirst()).getPanelId());
        assertEquals("b", asPanel(splitter.getSecond()).getPanelId());
        validate(result, "a", "b");
    }

    @Test
    public void crossCellSplitTargetsWholeStackCell()
    {
        EditorLayoutNode root = new SplitterNode(false, 0.5F, new PanelNode("a"), stack("b", "c"));
        EditorLayoutNode result = EditorLayoutNode.copyWithInsertSplitAt(root, "c", "a", EditorLayoutNode.EDGE_BOTTOM);

        /* The whole [b, c] cell is what splits, not just the targeted tab */
        SplitterNode splitter = asSplitter(result);

        assertTrue(splitter.isHorizontal());
        assertEquals(Arrays.asList("b", "c"), ((StackNode) splitter.getFirst()).getPanelIds());
        assertEquals("a", asPanel(splitter.getSecond()).getPanelId());
        validate(result, "a", "b", "c");
    }

    /* Tab joins and reorders */

    @Test
    public void insertTabFromAnotherCell()
    {
        EditorLayoutNode root = new SplitterNode(false, 0.5F, new PanelNode("a"), new PanelNode("b"));
        EditorLayoutNode result = EditorLayoutNode.copyWithInsertTabAt(root, "b", "a", 0);

        StackNode stack = (StackNode) result;

        assertEquals(Arrays.asList("a", "b"), stack.getPanelIds());
        assertEquals("a", stack.getActivePanelId());
        validate(result, "a", "b");

        StackNode after = (StackNode) EditorLayoutNode.copyWithInsertTabAt(root, "b", "a", 1);

        assertEquals(Arrays.asList("b", "a"), after.getPanelIds());
    }

    @Test
    public void insertTabIntoExistingStack()
    {
        EditorLayoutNode root = new SplitterNode(false, 0.5F, new PanelNode("a"), stack("b", "c"));
        EditorLayoutNode result = EditorLayoutNode.copyWithInsertTabAt(root, "b", "a", 1);

        StackNode stack = (StackNode) result;

        assertEquals(Arrays.asList("b", "a", "c"), stack.getPanelIds());
        assertEquals("a", stack.getActivePanelId());
        validate(result, "a", "b", "c");
    }

    @Test
    public void reorderTabWithinStack()
    {
        EditorLayoutNode root = stack("a", "b", "c");
        EditorLayoutNode result = EditorLayoutNode.copyWithInsertTabAt(root, "b", "a", 1);

        StackNode stack = (StackNode) result;

        assertEquals(Arrays.asList("b", "a", "c"), stack.getPanelIds());
        assertEquals("a", stack.getActivePanelId());
        validate(result, "a", "b", "c");
    }

    @Test
    public void reorderTabToSamePlaceIsNoOp()
    {
        EditorLayoutNode root = stack("a", "b", "c");

        assertSame(root, EditorLayoutNode.copyWithInsertTabAt(root, "b", "a", 0));
    }

    @Test
    public void reorderInactiveTabToSamePlaceActivatesIt()
    {
        StackNode root = new StackNode(Arrays.asList("a", "b"), "b");
        EditorLayoutNode result = EditorLayoutNode.copyWithInsertTabAt(root, "b", "a", 0);

        StackNode stack = (StackNode) result;

        assertEquals(Arrays.asList("a", "b"), stack.getPanelIds());
        assertEquals("a", stack.getActivePanelId());
    }

    @Test
    public void insertStackAtAddsMissingPanelAfterTarget()
    {
        /* The ensure path adds panels that aren't in the tree yet */
        EditorLayoutNode root = new SplitterNode(false, 0.5F, new PanelNode("a"), new PanelNode("b"));
        EditorLayoutNode result = EditorLayoutNode.copyWithInsertStackAt(root, "a", "d");

        SplitterNode splitter = asSplitter(result);
        StackNode stack = (StackNode) splitter.getFirst();

        assertEquals(Arrays.asList("a", "d"), stack.getPanelIds());
        assertEquals("d", stack.getActivePanelId());
        validate(result, "a", "b", "d");
    }

    @Test
    public void removePanelCollapsesSplitter()
    {
        EditorLayoutNode root = new SplitterNode(false, 0.5F, new PanelNode("a"), new PanelNode("b"));
        EditorLayoutNode result = EditorLayoutNode.copyWithRemovedPanel(root, "a");

        assertEquals("b", asPanel(result).getPanelId());
    }

    /* Helpers */

    private static StackNode stack(String... ids)
    {
        return new StackNode(Arrays.asList(ids), ids[0]);
    }

    private static SplitterNode asSplitter(EditorLayoutNode node)
    {
        assertNotNull(node);
        assertTrue(node instanceof SplitterNode, "expected a splitter, got " + node.getClass().getSimpleName());

        return (SplitterNode) node;
    }

    private static PanelNode asPanel(EditorLayoutNode node)
    {
        assertNotNull(node);
        assertTrue(node instanceof PanelNode, "expected a panel, got " + node.getClass().getSimpleName());

        return (PanelNode) node;
    }

    private static void assertArrayEqualsF(float[] expected, float[] actual)
    {
        assertEquals(expected.length, actual.length);

        for (int i = 0; i < expected.length; i++)
        {
            assertEquals(expected[i], actual[i], 0.0001F);
        }
    }

    /**
     * Structural invariants every mutation must keep: exactly the expected panels with no
     * duplicates, splitters with both children and sane ratios, stacks non-empty with a valid
     * active tab.
     */
    private static void validate(EditorLayoutNode root, String... expectedIds)
    {
        List<String> ids = new ArrayList<>();

        collectIds(root, ids);
        assertEquals(new HashSet<>(Arrays.asList(expectedIds)), new HashSet<>(ids), "panel set changed");
        assertEquals(ids.size(), new HashSet<>(ids).size(), "duplicate panels: " + ids);
        validateNode(root);
    }

    private static void validateNode(EditorLayoutNode node)
    {
        if (node instanceof SplitterNode)
        {
            SplitterNode splitter = (SplitterNode) node;

            assertNotNull(splitter.getFirst(), "splitter missing first child");
            assertNotNull(splitter.getSecond(), "splitter missing second child");
            assertTrue(splitter.getRatio() >= 0.05F && splitter.getRatio() <= 0.95F, "ratio would produce a zero-size panel");
            validateNode(splitter.getFirst());
            validateNode(splitter.getSecond());
        }
        else if (node instanceof StackNode)
        {
            StackNode stack = (StackNode) node;

            assertFalse(stack.getPanelIds().isEmpty(), "orphaned empty stack");
            assertTrue(stack.getPanelIds().contains(stack.getActivePanelId()), "active tab not in stack");
        }
    }

    private static void collectIds(EditorLayoutNode node, List<String> out)
    {
        if (node instanceof PanelNode)
        {
            out.add(((PanelNode) node).getPanelId());
        }
        else if (node instanceof StackNode)
        {
            out.addAll(((StackNode) node).getPanelIds());
        }
        else if (node instanceof SplitterNode)
        {
            collectIds(((SplitterNode) node).getFirst(), out);
            collectIds(((SplitterNode) node).getSecond(), out);
        }
    }
}
