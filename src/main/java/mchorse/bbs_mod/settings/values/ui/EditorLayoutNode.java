package mchorse.bbs_mod.settings.values.ui;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.utils.MathUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

public abstract class EditorLayoutNode
{
    public static final String TYPE_SPLITTER = "splitter";
    public static final String TYPE_PANEL = "panel";
    public static final String TYPE_STACK = "stack";
    public static final String DIR_V = "v";
    public static final String DIR_H = "h";

    /** Drop zone edges for split (left/right = vertical split, top/bottom = horizontal). */
    public static final int EDGE_LEFT = 0;
    public static final int EDGE_RIGHT = 1;
    public static final int EDGE_TOP = 2;
    public static final int EDGE_BOTTOM = 3;

    /** Drop zone: join the target cell as a tab. */
    public static final int ZONE_CENTER = -1;
    /** Drop zone: no action (outside any cell, or a drop that wouldn't change the layout). */
    public static final int ZONE_NONE = -2;

    /** Ratio a drop-split creates; the preview must show exactly this proportion. */
    public static final float DROP_SPLIT_RATIO = 0.5F;

    public abstract BaseType toData();

    /** Fill panel id -> normalized bounds (x, y, w, h in 0..1) relative to parent. */
    public abstract void computeBounds(float x, float y, float w, float h, Map<String, float[]> out);

    /** Return a new tree with panel ids id1 and id2 swapped. */
    public abstract EditorLayoutNode copyWithSwappedIds(String id1, String id2);

    public static EditorLayoutNode fromData(BaseType data)
    {
        if (data == null || !data.isMap())
        {
            return defaultFilmLayout();
        }

        MapType map = data.asMap();
        String type = map.getString("type", "");

        if (TYPE_SPLITTER.equals(type))
        {
            String dir = map.getString("dir", DIR_V);
            float ratio = MathUtils.clamp(map.getFloat("ratio", 0.5F), 0.05F, 0.95F);
            EditorLayoutNode first = fromData(map.get("first"));
            EditorLayoutNode second = fromData(map.get("second"));

            if (first == null || second == null)
            {
                return defaultFilmLayout();
            }

            return new SplitterNode(DIR_H.equals(dir), ratio, first, second);
        }

        if (TYPE_PANEL.equals(type))
        {
            String id = map.getString("id", "");
            if (id.isEmpty())
            {
                return null;
            }
            return new PanelNode(id);
        }

        if (TYPE_STACK.equals(type))
        {
            List<String> panelIds = new ArrayList<>();

            if (map.has("ids", BaseType.TYPE_LIST))
            {
                for (BaseType typeId : map.getList("ids"))
                {
                    if (typeId == null || !typeId.isString())
                    {
                        continue;
                    }

                    String id = typeId.asString();

                    if (!id.isEmpty())
                    {
                        panelIds.add(id);
                    }
                }
            }
            else if (map.has("id", BaseType.TYPE_STRING))
            {
                String id = map.getString("id", "");

                if (!id.isEmpty())
                {
                    panelIds.add(id);
                }
            }

            panelIds = normalizePanelIds(panelIds);

            if (panelIds.isEmpty())
            {
                return null;
            }

            String active = map.getString("active", panelIds.get(0));

            return new StackNode(panelIds, active);
        }

        return defaultFilmLayout();
    }

    /** Default (shared) film layout: the properties/replays-list stack on the left, the preview over
     * the dopesheet in the middle, and the clip editor on the right. This is the base both editors
     * fall back to; {@link #defaultFilmCameraLayout()} and {@link #defaultFilmReplayLayout()} are the
     * per-editor defaults used when the editors keep separate layouts. */
    public static EditorLayoutNode defaultFilmLayout()
    {
        return new SplitterNode(
            false,
            0.190625F,
            new StackNode(Arrays.asList("properties", "replaysList"), "properties"),
            new SplitterNode(
                true,
                0.6873662F,
                new SplitterNode(
                    false,
                    0.65667915F,
                    new PanelNode("preview"),
                    new PanelNode("dopesheet")
                ),
                new PanelNode("clipEditor")
            )
        );
    }

    /** Default layout for the camera editor when the two editors keep separate layouts. */
    public static EditorLayoutNode defaultFilmCameraLayout()
    {
        return new SplitterNode(
            false,
            0.79583335F,
            new SplitterNode(
                true,
                0.5588865F,
                new SplitterNode(
                    false,
                    0.39659685F,
                    new StackNode(Arrays.asList("replaysList", "dopesheet"), "dopesheet"),
                    new PanelNode("preview")
                ),
                new PanelNode("clipEditor")
            ),
            new PanelNode("properties")
        );
    }

    /** Default layout for the replay editor when the two editors keep separate layouts. */
    public static EditorLayoutNode defaultFilmReplayLayout()
    {
        return new SplitterNode(
            false,
            0.80833334F,
            new SplitterNode(
                true,
                0.6124197F,
                new SplitterNode(
                    false,
                    0.28010824F,
                    new PanelNode("replaysList"),
                    new PanelNode("preview")
                ),
                new StackNode(Arrays.asList("dopesheet", "clipEditor"), "dopesheet")
            ),
            new PanelNode("properties")
        );
    }

    /**
     * Default particle layout: the section-group tabs stacked across the top, with the bottom split
     * between the preview (left) and the MoLang editor (right).
     */
    public static EditorLayoutNode defaultParticleLayout()
    {
        List<String> tabs = new ArrayList<>();
        tabs.add("general");
        tabs.add("emitter");
        tabs.add("particle");
        tabs.add("appearance");

        return new SplitterNode(
            false,
            0.22446808F,
            new StackNode(tabs, "general"),
            new SplitterNode(
                true,
                0.7408994F,
                new PanelNode("preview"),
                new PanelNode("molang")
            )
        );
    }

    /** Returns a new tree with panelId removed; parent splitter is collapsed to its other child. */
    public static EditorLayoutNode copyWithRemovedPanel(EditorLayoutNode root, String panelId)
    {
        if (root == null)
        {
            return null;
        }

        RemoveResult result = removePanel(root, panelId);

        return result.changed ? result.node : root;
    }

    /**
     * Returns a new tree with droppedPanel moved to split at edge of targetPanel's cell. Dropping a
     * panel onto an edge of its own cell is valid when the cell stacks other tabs: the dragged tab
     * leaves the stack and the split anchors to what remains. A cell that holds only the dropped
     * panel can't split with itself, so that stays a no-op.
     */
    public static EditorLayoutNode copyWithInsertSplitAt(EditorLayoutNode root, String targetPanelId, String droppedPanelId, int edge)
    {
        if (targetPanelId != null && targetPanelId.equals(droppedPanelId))
        {
            targetPanelId = findStackmateId(root, droppedPanelId);

            if (targetPanelId == null)
            {
                return root;
            }
        }

        EditorLayoutNode root2 = copyWithRemovedPanel(root, droppedPanelId);

        if (root2 == null)
        {
            return root;
        }

        boolean horizontal = (edge == EDGE_TOP || edge == EDGE_BOTTOM);
        boolean droppedFirst = (edge == EDGE_LEFT || edge == EDGE_TOP);

        return copyWithInsertedSplitAroundTarget(root2, targetPanelId, droppedPanelId, horizontal, droppedFirst);
    }

    /** Returns a new tree with droppedPanel added into target panel's stack, right after the target tab. */
    public static EditorLayoutNode copyWithInsertStackAt(EditorLayoutNode root, String targetPanelId, String droppedPanelId)
    {
        List<String> rest = collectLeafIdsWithout(root, targetPanelId, droppedPanelId);

        if (rest == null)
        {
            return root;
        }

        return copyWithInsertTabAt(root, targetPanelId, droppedPanelId, rest.indexOf(targetPanelId) + 1);
    }

    /**
     * Returns a new tree with droppedPanel becoming a tab of targetPanel's cell at the given
     * position and active. {@code index} counts positions among the cell's tabs with the dropped
     * panel excluded (so the same index works for joining from another cell and for reordering
     * within the cell). A reorder that lands the tab where it already is returns the root
     * unchanged, keeping such drops no-ops.
     */
    public static EditorLayoutNode copyWithInsertTabAt(EditorLayoutNode root, String targetPanelId, String droppedPanelId, int index)
    {
        if (targetPanelId != null && targetPanelId.equals(droppedPanelId))
        {
            targetPanelId = findStackmateId(root, droppedPanelId);

            if (targetPanelId == null)
            {
                return root;
            }
        }

        List<String> rest = collectLeafIdsWithout(root, targetPanelId, droppedPanelId);

        if (rest == null)
        {
            return root;
        }

        List<String> ids = new ArrayList<>(rest);

        ids.add(MathUtils.clamp(index, 0, ids.size()), droppedPanelId);

        /* No-op detection for same-cell reorders that don't move the tab */
        StackNode targetStack = findStackContaining(root, targetPanelId);

        if (targetStack != null && targetStack.containsPanel(droppedPanelId)
            && targetStack.getPanelIds().equals(ids)
            && targetStack.getActivePanelId().equals(droppedPanelId))
        {
            return root;
        }

        EditorLayoutNode root2 = copyWithRemovedPanel(root, droppedPanelId);

        if (root2 == null)
        {
            return root;
        }

        return copyWithReplacedLeafNode(root2, targetPanelId, new StackNode(ids, droppedPanelId));
    }

    /** The leaf cell's panel ids with droppedPanelId filtered out, or null when no leaf holds targetPanelId. */
    private static List<String> collectLeafIdsWithout(EditorLayoutNode root, String targetPanelId, String droppedPanelId)
    {
        EditorLayoutNode leaf = findLeafContaining(root, targetPanelId);

        if (leaf == null)
        {
            return null;
        }

        List<String> rest = new ArrayList<>();

        if (leaf instanceof PanelNode)
        {
            rest.add(((PanelNode) leaf).getPanelId());
        }
        else if (leaf instanceof StackNode)
        {
            rest.addAll(((StackNode) leaf).getPanelIds());
        }

        rest.remove(droppedPanelId);

        return rest;
    }

    /** Another panel sharing panelId's stack (to re-anchor self-targeted drops), or null when alone. */
    private static String findStackmateId(EditorLayoutNode root, String panelId)
    {
        StackNode stack = findStackContaining(root, panelId);

        if (stack == null)
        {
            return null;
        }

        for (String id : stack.getPanelIds())
        {
            if (!id.equals(panelId))
            {
                return id;
            }
        }

        return null;
    }

    private static StackNode findStackContaining(EditorLayoutNode node, String panelId)
    {
        EditorLayoutNode leaf = findLeafContaining(node, panelId);

        return leaf instanceof StackNode ? (StackNode) leaf : null;
    }

    /** The PanelNode or StackNode cell that holds panelId, or null. */
    public static EditorLayoutNode findLeafContaining(EditorLayoutNode node, String panelId)
    {
        if (node == null)
        {
            return null;
        }

        if (node instanceof SplitterNode)
        {
            SplitterNode splitter = (SplitterNode) node;
            EditorLayoutNode first = findLeafContaining(splitter.first, panelId);

            return first != null ? first : findLeafContaining(splitter.second, panelId);
        }

        return containsPanel(node, panelId) ? node : null;
    }

    /** Returns a new tree with the leaf cell holding leafPanelId replaced by newNode. */
    private static EditorLayoutNode copyWithReplacedLeafNode(EditorLayoutNode node, String leafPanelId, EditorLayoutNode newNode)
    {
        if (node == null)
        {
            return null;
        }

        if (node instanceof SplitterNode)
        {
            SplitterNode splitter = (SplitterNode) node;

            if (containsPanel(splitter.first, leafPanelId))
            {
                return new SplitterNode(splitter.horizontal, splitter.ratio, copyWithReplacedLeafNode(splitter.first, leafPanelId, newNode), splitter.second);
            }

            if (containsPanel(splitter.second, leafPanelId))
            {
                return new SplitterNode(splitter.horizontal, splitter.ratio, splitter.first, copyWithReplacedLeafNode(splitter.second, leafPanelId, newNode));
            }

            return node;
        }

        return containsPanel(node, leafPanelId) ? newNode : node;
    }

    /**
     * Returns a new tree with every occurrence of oldId renamed to newId — used to migrate
     * saved layouts across panel renames. When the tree already holds newId, the legacy
     * leaf is dropped instead (two legacy panels merging into one new panel collapse into
     * the surviving cell rather than duplicating it).
     */
    public static EditorLayoutNode copyWithRenamedPanel(EditorLayoutNode root, String oldId, String newId)
    {
        if (root == null || !containsPanel(root, oldId))
        {
            return root;
        }

        if (containsPanel(root, newId))
        {
            EditorLayoutNode removed = copyWithRemovedPanel(root, oldId);

            return removed == null ? root : removed;
        }

        /* A swap with an id absent from the tree is a plain rename */
        return root.copyWithSwappedIds(oldId, newId);
    }

    /** Returns a new tree with active tab changed in stack that contains panelId. */
    public static EditorLayoutNode copyWithStackActivePanel(EditorLayoutNode root, String panelId, String activePanelId)
    {
        if (root == null || panelId == null || activePanelId == null)
        {
            return root;
        }

        if (root instanceof StackNode)
        {
            StackNode stack = (StackNode) root;

            if (!stack.containsPanel(panelId))
            {
                return root;
            }

            if (!stack.containsPanel(activePanelId))
            {
                return root;
            }

            if (activePanelId.equals(stack.getActivePanelId()))
            {
                return root;
            }

            return stack.copyWithActivePanel(activePanelId);
        }

        if (root instanceof SplitterNode)
        {
            SplitterNode splitter = (SplitterNode) root;

            if (containsPanel(splitter.first, panelId))
            {
                EditorLayoutNode first = copyWithStackActivePanel(splitter.first, panelId, activePanelId);

                if (first != splitter.first)
                {
                    return new SplitterNode(splitter.horizontal, splitter.ratio, first, splitter.second);
                }
            }

            if (containsPanel(splitter.second, panelId))
            {
                EditorLayoutNode second = copyWithStackActivePanel(splitter.second, panelId, activePanelId);

                if (second != splitter.second)
                {
                    return new SplitterNode(splitter.horizontal, splitter.ratio, splitter.first, second);
                }
            }
        }

        return root;
    }

    /** Collect all SplitterNodes in pre-order. */
    public static void collectSplitters(EditorLayoutNode node, List<SplitterNode> out)
    {
        if (node instanceof SplitterNode)
        {
            SplitterNode s = (SplitterNode) node;
            out.add(s);
            collectSplitters(s.first, out);
            collectSplitters(s.second, out);
        }
    }

    private static RemoveResult removePanel(EditorLayoutNode node, String panelId)
    {
        if (node == null)
        {
            return new RemoveResult(null, false);
        }

        if (node instanceof PanelNode)
        {
            PanelNode panel = (PanelNode) node;

            if (panel.getPanelId().equals(panelId))
            {
                return new RemoveResult(null, true);
            }

            return new RemoveResult(node, false);
        }

        if (node instanceof StackNode)
        {
            StackNode stack = (StackNode) node;

            if (!stack.containsPanel(panelId))
            {
                return new RemoveResult(node, false);
            }

            List<String> ids = new ArrayList<>(stack.getPanelIds());
            ids.remove(panelId);

            if (ids.isEmpty())
            {
                return new RemoveResult(null, true);
            }

            if (ids.size() == 1)
            {
                return new RemoveResult(new PanelNode(ids.get(0)), true);
            }

            String active = stack.getActivePanelId();

            if (active.equals(panelId) || !ids.contains(active))
            {
                active = ids.get(0);
            }

            return new RemoveResult(new StackNode(ids, active), true);
        }

        SplitterNode splitter = (SplitterNode) node;
        RemoveResult first = removePanel(splitter.first, panelId);

        if (first.changed)
        {
            if (first.node == null)
            {
                return new RemoveResult(splitter.second, true);
            }

            return new RemoveResult(new SplitterNode(splitter.horizontal, splitter.ratio, first.node, splitter.second), true);
        }

        RemoveResult second = removePanel(splitter.second, panelId);

        if (second.changed)
        {
            if (second.node == null)
            {
                return new RemoveResult(splitter.first, true);
            }

            return new RemoveResult(new SplitterNode(splitter.horizontal, splitter.ratio, splitter.first, second.node), true);
        }

        return new RemoveResult(node, false);
    }

    private static EditorLayoutNode copyWithInsertedSplitAroundTarget(EditorLayoutNode node, String targetPanelId, String droppedPanelId, boolean horizontal, boolean droppedFirst)
    {
        if (node == null)
        {
            return null;
        }

        if (node instanceof SplitterNode)
        {
            SplitterNode splitter = (SplitterNode) node;

            if (containsPanel(splitter.first, targetPanelId))
            {
                EditorLayoutNode first = copyWithInsertedSplitAroundTarget(splitter.first, targetPanelId, droppedPanelId, horizontal, droppedFirst);

                if (first != splitter.first)
                {
                    return new SplitterNode(splitter.horizontal, splitter.ratio, first, splitter.second);
                }
            }

            if (containsPanel(splitter.second, targetPanelId))
            {
                EditorLayoutNode second = copyWithInsertedSplitAroundTarget(splitter.second, targetPanelId, droppedPanelId, horizontal, droppedFirst);

                if (second != splitter.second)
                {
                    return new SplitterNode(splitter.horizontal, splitter.ratio, splitter.first, second);
                }
            }

            return node;
        }

        if (!containsPanel(node, targetPanelId))
        {
            return node;
        }

        EditorLayoutNode dropped = new PanelNode(droppedPanelId);

        return droppedFirst
            ? new SplitterNode(horizontal, 0.5F, dropped, node)
            : new SplitterNode(horizontal, 0.5F, node, dropped);
    }

    private static boolean containsPanel(EditorLayoutNode node, String panelId)
    {
        if (node == null)
        {
            return false;
        }

        if (node instanceof PanelNode)
        {
            return ((PanelNode) node).getPanelId().equals(panelId);
        }

        if (node instanceof StackNode)
        {
            return ((StackNode) node).containsPanel(panelId);
        }

        SplitterNode splitter = (SplitterNode) node;

        return containsPanel(splitter.first, panelId) || containsPanel(splitter.second, panelId);
    }

    private static List<String> normalizePanelIds(List<String> panelIds)
    {
        List<String> ids = new ArrayList<>();
        HashSet<String> seen = new HashSet<>();

        for (String id : panelIds)
        {
            if (id == null || id.isEmpty() || seen.contains(id))
            {
                continue;
            }

            seen.add(id);
            ids.add(id);
        }

        return ids;
    }

    private static class RemoveResult
    {
        public final EditorLayoutNode node;
        public final boolean changed;

        public RemoveResult(EditorLayoutNode node, boolean changed)
        {
            this.node = node;
            this.changed = changed;
        }
    }

    /** Info for one splitter handle: normalized handle rect (hx,hy,hw,hh), parent rect (px,py,pw,ph), and direction. */
    public static class SplitterHandleInfo
    {
        public final float hx, hy, hw, hh;
        public final float px, py, pw, ph;
        public final boolean horizontal;

        public SplitterHandleInfo(float hx, float hy, float hw, float hh, float px, float py, float pw, float ph, boolean horizontal)
        {
            this.hx = hx;
            this.hy = hy;
            this.hw = hw;
            this.hh = hh;
            this.px = px;
            this.py = py;
            this.pw = pw;
            this.ph = ph;
            this.horizontal = horizontal;
        }
    }

    /**
     * Resolve which drop zone a point inside a cell falls into. All four edge bands share one
     * thickness ({@code band}, in the same units as the coordinates), so wide cells don't get
     * disproportionately deep left/right bands; where two bands overlap in a corner the nearest
     * edge wins, which partitions the corner along its diagonal (Blender-style). The top strip of
     * {@code tabStripH} always reads as the tab zone, so dropping on a tab bar joins the stack.
     *
     * @param relX point x relative to the cell's left edge
     * @param relY point y relative to the cell's top edge
     * @param w cell width
     * @param h cell height
     * @param tabStripH height of the tab bar strip at the top of the cell (0 when not stacked)
     * @param band edge band thickness
     * @return one of {@link #EDGE_LEFT}/{@link #EDGE_RIGHT}/{@link #EDGE_TOP}/{@link #EDGE_BOTTOM},
     *         {@link #ZONE_CENTER}, or {@link #ZONE_NONE} when the point is outside the cell
     */
    public static int resolveDropZone(float relX, float relY, float w, float h, float tabStripH, float band)
    {
        if (relX < 0F || relY < 0F || relX >= w || relY >= h)
        {
            return ZONE_NONE;
        }

        if (relY < tabStripH)
        {
            return ZONE_CENTER;
        }

        float distLeft = relX;
        float distRight = w - relX;
        float distTop = relY;
        float distBottom = h - relY;

        int zone = ZONE_CENTER;
        float best = band;

        if (distLeft < best)
        {
            zone = EDGE_LEFT;
            best = distLeft;
        }

        if (distRight < best)
        {
            zone = EDGE_RIGHT;
            best = distRight;
        }

        if (distTop < best)
        {
            zone = EDGE_TOP;
            best = distTop;
        }

        if (distBottom < best)
        {
            zone = EDGE_BOTTOM;
        }

        return zone;
    }

    /**
     * The normalized rect (x, y, w, h in 0..1 of the target cell) the dropped panel will occupy
     * after the drop — the exact outcome of {@link #copyWithInsertSplitAt} with
     * {@link #DROP_SPLIT_RATIO}, or the whole cell for a tab join. Drop previews must render this
     * rect so what's shown is what happens.
     */
    public static float[] dropPreviewRect(int zone)
    {
        switch (zone)
        {
            case EDGE_LEFT: return new float[] {0F, 0F, DROP_SPLIT_RATIO, 1F};
            case EDGE_RIGHT: return new float[] {1F - DROP_SPLIT_RATIO, 0F, DROP_SPLIT_RATIO, 1F};
            case EDGE_TOP: return new float[] {0F, 0F, 1F, DROP_SPLIT_RATIO};
            case EDGE_BOTTOM: return new float[] {0F, 1F - DROP_SPLIT_RATIO, 1F, DROP_SPLIT_RATIO};
            default: return new float[] {0F, 0F, 1F, 1F};
        }
    }

    private static final float SPLITTER_HANDLE_MARGIN = 0.003F;
    /** Minimum thickness (normalized) so horizontal and vertical handles have comparable grab size. */
    private static final float SPLITTER_HANDLE_MIN_THICKNESS = 0.02F;

    /** Fill list with handle bounds and parent rect for each splitter (normalized 0..1). */
    public static void computeSplitterHandles(EditorLayoutNode root, float x, float y, float w, float h, List<SplitterHandleInfo> out)
    {
        if (!(root instanceof SplitterNode))
        {
            return;
        }
        SplitterNode s = (SplitterNode) root;
        float thickness = Math.max(2F * SPLITTER_HANDLE_MARGIN, SPLITTER_HANDLE_MIN_THICKNESS);
        if (s.horizontal)
        {
            float h1 = h * s.ratio;
            float hy = y + h1 - thickness * 0.5F;
            float hh = thickness;
            out.add(new SplitterHandleInfo(x, hy, w, hh, x, y, w, h, true));
            computeSplitterHandles(s.first, x, y, w, h1, out);
            computeSplitterHandles(s.second, x, y + h1, w, h - h1, out);
        }
        else
        {
            float w1 = w * s.ratio;
            float hw = thickness;
            float hx = x + w1 - thickness * 0.5F;
            out.add(new SplitterHandleInfo(hx, y, hw, h, x, y, w, h, false));
            computeSplitterHandles(s.first, x, y, w1, h, out);
            computeSplitterHandles(s.second, x + w1, y, w - w1, h, out);
        }
    }

    public static class SplitterNode extends EditorLayoutNode
    {
        /** true = horizontal (split by height), false = vertical (split by width). */
        private final boolean horizontal;
        private float ratio;
        private final EditorLayoutNode first;
        private final EditorLayoutNode second;

        public SplitterNode(boolean horizontal, float ratio, EditorLayoutNode first, EditorLayoutNode second)
        {
            this.horizontal = horizontal;
            this.ratio = MathUtils.clamp(ratio, 0.05F, 0.95F);
            this.first = first;
            this.second = second;
        }

        public boolean isHorizontal()
        {
            return this.horizontal;
        }

        public float getRatio()
        {
            return this.ratio;
        }

        public void setRatio(float ratio)
        {
            this.ratio = MathUtils.clamp(ratio, 0.05F, 0.95F);
        }

        public EditorLayoutNode getFirst()
        {
            return this.first;
        }

        public EditorLayoutNode getSecond()
        {
            return this.second;
        }

        @Override
        public BaseType toData()
        {
            MapType map = new MapType();
            map.putString("type", TYPE_SPLITTER);
            map.putString("dir", this.horizontal ? DIR_H : DIR_V);
            map.putFloat("ratio", this.ratio);
            map.put("first", this.first.toData());
            map.put("second", this.second.toData());
            return map;
        }

        @Override
        public void computeBounds(float x, float y, float w, float h, Map<String, float[]> out)
        {
            if (this.horizontal)
            {
                float h1 = h * this.ratio;
                float h2 = h * (1F - this.ratio);
                this.first.computeBounds(x, y, w, h1, out);
                this.second.computeBounds(x, y + h1, w, h2, out);
            }
            else
            {
                float w1 = w * this.ratio;
                float w2 = w * (1F - this.ratio);
                this.first.computeBounds(x, y, w1, h, out);
                this.second.computeBounds(x + w1, y, w2, h, out);
            }
        }

        @Override
        public EditorLayoutNode copyWithSwappedIds(String id1, String id2)
        {
            return new SplitterNode(
                this.horizontal,
                this.ratio,
                this.first.copyWithSwappedIds(id1, id2),
                this.second.copyWithSwappedIds(id1, id2)
            );
        }
    }

    public static class PanelNode extends EditorLayoutNode
    {
        private final String panelId;

        public PanelNode(String panelId)
        {
            this.panelId = panelId;
        }

        public String getPanelId()
        {
            return this.panelId;
        }

        @Override
        public BaseType toData()
        {
            MapType map = new MapType();
            map.putString("type", TYPE_PANEL);
            map.putString("id", this.panelId);
            return map;
        }

        @Override
        public void computeBounds(float x, float y, float w, float h, Map<String, float[]> out)
        {
            out.put(this.panelId, new float[] {x, y, w, h});
        }

        @Override
        public EditorLayoutNode copyWithSwappedIds(String id1, String id2)
        {
            String id = this.panelId.equals(id1) ? id2 : this.panelId.equals(id2) ? id1 : this.panelId;
            return new PanelNode(id);
        }
    }

    public static class StackNode extends EditorLayoutNode
    {
        private final List<String> panelIds;
        private final String activePanelId;

        public StackNode(List<String> panelIds, String activePanelId)
        {
            this.panelIds = normalizePanelIds(panelIds);

            String active = activePanelId;

            if (active == null || active.isEmpty() || !this.panelIds.contains(active))
            {
                active = this.panelIds.isEmpty() ? "" : this.panelIds.get(0);
            }

            this.activePanelId = active;
        }

        public List<String> getPanelIds()
        {
            return this.panelIds;
        }

        public String getActivePanelId()
        {
            return this.activePanelId;
        }

        public boolean containsPanel(String panelId)
        {
            return this.panelIds.contains(panelId);
        }

        public StackNode copyWithActivePanel(String panelId)
        {
            return new StackNode(this.panelIds, panelId);
        }

        @Override
        public BaseType toData()
        {
            MapType map = new MapType();
            ListType ids = new ListType();

            for (String id : this.panelIds)
            {
                ids.addString(id);
            }

            map.putString("type", TYPE_STACK);
            map.put("ids", ids);
            map.putString("active", this.activePanelId);

            return map;
        }

        @Override
        public void computeBounds(float x, float y, float w, float h, Map<String, float[]> out)
        {
            for (String id : this.panelIds)
            {
                out.put(id, new float[] {x, y, w, h});
            }
        }

        @Override
        public EditorLayoutNode copyWithSwappedIds(String id1, String id2)
        {
            List<String> ids = new ArrayList<>(this.panelIds.size());

            for (String id : this.panelIds)
            {
                ids.add(id.equals(id1) ? id2 : id.equals(id2) ? id1 : id);
            }

            String active = this.activePanelId.equals(id1)
                ? id2
                : this.activePanelId.equals(id2)
                    ? id1
                    : this.activePanelId;

            return new StackNode(ids, active);
        }
    }
}
