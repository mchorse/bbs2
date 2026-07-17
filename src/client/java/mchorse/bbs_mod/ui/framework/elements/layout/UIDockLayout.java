package mchorse.bbs_mod.ui.framework.elements.layout;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.ui.EditorLayoutNode;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.IUIElement;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.utils.UIDraggable;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.framework.tooltips.LabelTooltip;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;

import org.joml.Vector2i;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/**
 * Reusable dockable-panel layout. Owns a set of registered panels and arranges them per an
 * {@link EditorLayoutNode} tree provided by an {@link ILayoutSource}: resizable splitters,
 * drag-to-dock with edge/center drop zones, tab/stack grouping, lock toggle and reset.
 *
 * <p>Panels are registered with {@link #addPanel} and become direct children of this element.
 * Film- or particle-specific behavior (which panels exist, default tree,
 * data gating, follow-up visibility) is supplied as configuration so a single implementation
 * serves both editors.
 */
public class UIDockLayout extends UIElement
{
    private static final int SPLITTER_HANDLE_PX = 4;
    private static final int SPLITTER_HANDLE_LINE_PX = 1;
    private static final long SPLITTER_GRAB_DELAY_MS = 300L;
    private static final int SPLITTER_LINK_HITBOX_PADDING_PX = 8;
    /** Edge drop bands have this fraction of the cell's smaller dimension as their uniform thickness. */
    private static final float DROP_EDGE_BAND = 0.25F;
    /** Dragging a tab this far (px) turns the press into a panel drag instead of a tab click. */
    private static final int TAB_DRAG_THRESHOLD_PX = 4;
    private static final int EDITOR_MIN_SIZE_FOR_PX_HANDLES = 10;
    private static final int DOCK_STACK_TABS_HEIGHT_PX = 20;
    private static final int PANEL_PADDING_PX = 2;
    /** Floating drag card: a shrunken stand-in of the dragged panel following the cursor. */
    private static final float DRAG_CARD_SCALE = 0.3F;
    private static final int DRAG_CARD_MIN_W = 40;
    private static final int DRAG_CARD_MAX_W = 180;
    private static final int DRAG_CARD_MIN_H = 30;
    private static final int DRAG_CARD_MAX_H = 120;
    /** How long the released card takes to settle into the panel's final cell. */
    private static final long DROP_ANIMATION_MS = 200L;

    private final Map<String, UIElement> panelById = new LinkedHashMap<>();
    private final Map<String, Icon> iconById = new HashMap<>();
    private final Map<String, IKey> labelById = new HashMap<>();
    private final Map<String, UIDraggable> dragHandlesById = new LinkedHashMap<>();
    private final List<UIDraggable> splitterHandles = new ArrayList<>();
    private final List<EditorLayoutNode.SplitterHandleInfo> splitterHandleInfos = new ArrayList<>();
    private final List<UIDockStackTabs> dockStackTabs = new ArrayList<>();
    private final Map<String, DockStackInfo> dockStackByPanelId = new HashMap<>();
    private final List<DockStackInfo> currentStacks = new ArrayList<>();
    private final List<Integer> draggedSplitterIndices = new ArrayList<>();

    private final UIRenderable surfaces = new UIRenderable(this::renderPanelSurfaces);
    private final UIRenderable borders = new UIRenderable(this::renderPanelBorders);
    private final UIRenderable dropHighlight = new UIRenderable(this::renderDropZoneOverlay);

    private boolean layoutLocked = true;
    private long splitterGrabTime;
    private String draggingPanelId;
    private DockStackInfo dropCell;
    private int dropZone = EditorLayoutNode.ZONE_NONE;
    /** Insertion slot among the target cell's visible tabs (0..count), only meaningful for the tab zone. */
    private int dropTabSlot = -1;
    private boolean dropOverTabStrip;
    /** Pressed-but-not-yet-dragging state, so a plain click on a drag surface never rearranges anything. */
    private String armedPanelId;
    private int armedMouseX;
    private int armedMouseY;

    /* Floating drag card: grab point (normalized within the source cell) and the current card rect */
    private float dragGrabU;
    private float dragGrabV;
    private int cardX;
    private int cardY;
    private int cardW;
    private int cardH;

    /* Landing animation: after release the card glides into the panel's final cell (0 = inactive) */
    private long dropAnimStart;
    private String animPanelId;
    private int animFromX, animFromY, animFromW, animFromH;
    private int animToX, animToY, animToW, animToH;

    /* Configuration */
    private ILayoutSource source;
    private Supplier<Boolean> gate = () -> true;
    private Runnable onChanged = () -> {};
    private Runnable onSplitterDragEnd = () -> {};
    private UnaryOperator<EditorLayoutNode> ensureFn = UnaryOperator.identity();
    private Function<String, Icon> iconFn;

    public UIDockLayout()
    {
        this.ensureFn = this::ensureRegisteredPanels;
    }

    /* Configuration setters */

    public UIDockLayout source(ILayoutSource source)
    {
        this.source = source;

        return this;
    }

    public UIDockLayout gate(Supplier<Boolean> gate)
    {
        this.gate = gate;

        return this;
    }

    /** Run after every layout rebuild so the host can re-sync its own visibility. */
    public UIDockLayout onChanged(Runnable onChanged)
    {
        this.onChanged = onChanged;

        return this;
    }

    public UIDockLayout onSplitterDragEnd(Runnable onSplitterDragEnd)
    {
        this.onSplitterDragEnd = onSplitterDragEnd;

        return this;
    }

    /** Override how missing required panels are inserted into a loaded tree (default: append-split). */
    public UIDockLayout ensure(UnaryOperator<EditorLayoutNode> ensureFn)
    {
        this.ensureFn = ensureFn;

        return this;
    }

    public UIDockLayout icons(Function<String, Icon> iconFn)
    {
        this.iconFn = iconFn;

        return this;
    }

    /**
     * Register a panel. The panel becomes a direct child of this element and is arranged by the
     * layout. The label names the panel in the tooltip shown when hovering its tab while it is
     * stacked with others. Call {@link #mount()} once after registering all panels.
     */
    public UIDockLayout addPanel(String id, UIElement panel, Icon icon, IKey label)
    {
        this.panelById.put(id, panel);
        this.iconById.put(id, icon == null ? Icons.FILE : icon);
        this.labelById.put(id, label == null ? IKey.raw(id) : label);
        this.dragHandlesById.put(id, this.createPanelDragHandle(id));

        return this;
    }

    /** Add all children in z-order and run the first layout pass. Call after {@link #addPanel}s. */
    public void mount()
    {
        this.add(this.surfaces);

        for (UIElement panel : this.panelById.values())
        {
            this.add(panel);
        }

        /* Drag surfaces cover the whole panel while unlocked, so they sit right above the panels
         * but BELOW the splitter handles (inserted before `borders`) and the tab bars — resizing
         * and tab interaction must stay reachable in rearrange mode */
        for (UIDraggable handle : this.dragHandlesById.values())
        {
            this.add(handle);
        }

        this.add(this.borders, this.dropHighlight);

        this.setupFlex(false);
    }

    public UIElement getPanel(String id)
    {
        return this.panelById.get(id);
    }

    public boolean isLocked()
    {
        return this.layoutLocked;
    }

    public boolean isPanelActive(String panelId)
    {
        DockStackInfo stack = this.dockStackByPanelId.get(panelId);

        return stack != null && panelId.equals(stack.activePanelId);
    }

    private Icon getDockPanelIcon(String panelId)
    {
        if (this.iconFn != null)
        {
            return this.iconFn.apply(panelId);
        }

        return this.iconById.getOrDefault(panelId, Icons.FILE);
    }

    private IKey getDockPanelLabel(String panelId)
    {
        return this.labelById.getOrDefault(panelId, IKey.raw(panelId));
    }

    /* Layout settings access */

    private EditorLayoutNode layoutRoot()
    {
        return this.source.getRoot();
    }

    private void setLayoutRoot(EditorLayoutNode root)
    {
        this.source.setRoot(root);
    }

    private List<EditorLayoutNode.SplitterNode> layoutSplitters()
    {
        return this.source.getSplitters();
    }

    private List<EditorLayoutNode.SplitterNode> layoutSplittersForWrite()
    {
        return this.source.getSplittersForWrite();
    }

    /* Public actions */

    public void refresh()
    {
        this.clearPanelDragState();
        this.clearSplitterDragState();
        this.setupFlex(true);
    }

    public void toggleLock()
    {
        this.layoutLocked = !this.layoutLocked;
        this.clearPanelDragState();
        this.clearSplitterDragState();
        this.setupFlex(true);
    }

    public void resetLayout()
    {
        this.setLayoutRoot(this.source.getDefault());
        this.refresh();
    }

    /** Current layout tree (with all required panels ensured), e.g. for serializing into a preset. */
    public EditorLayoutNode getLayoutRoot()
    {
        return this.ensureFn.apply(this.layoutRoot());
    }

    public void applyLayoutRoot(EditorLayoutNode root)
    {
        if (root != null)
        {
            this.setLayoutRoot(root);
            this.setupFlex(true);
        }
    }

    /** Make the panel the active tab of its dock stack (no-op when it isn't stacked or already active). */
    public void activatePanel(String panelId)
    {
        this.activateDockStackTab(panelId, panelId);
    }

    public boolean cycleDockStackTab(int offset)
    {
        if (offset == 0)
        {
            return false;
        }

        DockStackInfo stack = this.resolveDockStackForKeyboardCycle();

        if (stack == null || !stack.isStacked() || stack.panelIds.isEmpty())
        {
            return false;
        }

        int currentIndex = stack.panelIds.indexOf(stack.activePanelId);

        if (currentIndex < 0)
        {
            currentIndex = 0;
        }

        int size = stack.panelIds.size();
        int nextIndex = (currentIndex + offset) % size;

        if (nextIndex < 0)
        {
            nextIndex += size;
        }

        this.activateDockStackTab(stack.getAnchorPanelId(), stack.panelIds.get(nextIndex));

        return true;
    }

    private DockStackInfo resolveDockStackForKeyboardCycle()
    {
        UIContext context = this.getContext();

        if (context == null)
        {
            return null;
        }

        for (UIDockStackTabs tabs : this.dockStackTabs)
        {
            if (!tabs.isVisible() || !tabs.area.isInside(context.mouseX, context.mouseY))
            {
                continue;
            }

            DockStackInfo hoveredStack = this.dockStackByPanelId.get(tabs.anchorPanelId);

            if (hoveredStack != null && hoveredStack.isStacked())
            {
                return hoveredStack;
            }
        }

        for (Map.Entry<String, UIElement> entry : this.panelById.entrySet())
        {
            UIElement panel = entry.getValue();

            if (!panel.isVisible() || !panel.area.isInside(context.mouseX, context.mouseY))
            {
                continue;
            }

            DockStackInfo stack = this.dockStackByPanelId.get(entry.getKey());

            if (stack != null && stack.isStacked())
            {
                return stack;
            }
        }

        return null;
    }

    private void activateDockStackTab(String stackPanelId, String panelId)
    {
        if (stackPanelId == null || panelId == null)
        {
            return;
        }

        EditorLayoutNode root = this.layoutRoot();
        EditorLayoutNode next = EditorLayoutNode.copyWithStackActivePanel(root, stackPanelId, panelId);

        if (next != root)
        {
            this.setLayoutRoot(next);
            this.setupFlex(true);
        }
    }

    /* Layout build */

    private EditorLayoutNode ensureRegisteredPanels(EditorLayoutNode root)
    {
        HashSet<String> ids = new HashSet<>();
        this.collectPanelIds(root, ids);

        EditorLayoutNode out = root;
        String anchor = null;

        for (String id : ids)
        {
            anchor = id;
            break;
        }

        for (String id : this.panelById.keySet())
        {
            if (!ids.contains(id))
            {
                if (anchor == null)
                {
                    out = new EditorLayoutNode.PanelNode(id);
                    anchor = id;
                }
                else
                {
                    out = EditorLayoutNode.copyWithInsertSplitAt(out, anchor, id, EditorLayoutNode.EDGE_RIGHT);
                }
            }
        }

        return out;
    }

    private void collectPanelIds(EditorLayoutNode node, HashSet<String> out)
    {
        if (node instanceof EditorLayoutNode.PanelNode)
        {
            out.add(((EditorLayoutNode.PanelNode) node).getPanelId());
        }
        else if (node instanceof EditorLayoutNode.StackNode)
        {
            out.addAll(((EditorLayoutNode.StackNode) node).getPanelIds());
        }
        else if (node instanceof EditorLayoutNode.SplitterNode)
        {
            EditorLayoutNode.SplitterNode s = (EditorLayoutNode.SplitterNode) node;
            this.collectPanelIds(s.getFirst(), out);
            this.collectPanelIds(s.getSecond(), out);
        }
    }

    public void setupFlex(boolean resize)
    {
        EditorLayoutNode originalRoot = this.layoutRoot();
        EditorLayoutNode root = this.ensureFn.apply(originalRoot);

        if (root != originalRoot)
        {
            this.setLayoutRoot(root);
        }

        List<EditorLayoutNode.SplitterNode> splitters = this.layoutSplitters();

        if (resize && splitters.size() == this.splitterHandles.size())
        {
            this.updateFlexBoundsOnly(root);
            this.resize();
            this.resize();
            return;
        }

        this.clearSplitterDragState();

        /* A full rebuild swaps the tab bars out from under any running drag, so end it cleanly */
        this.clearPanelDragState();

        List<DockStackInfo> stackInfos = new ArrayList<>();
        this.collectDockStacks(root, 0F, 0F, 1F, 1F, stackInfos);

        for (UIElement el : this.panelById.values())
        {
            el.resetFlex();
        }

        for (UIDraggable h : this.splitterHandles)
        {
            h.removeFromParent();
        }

        this.splitterHandles.clear();

        for (UIDockStackTabs tabs : this.dockStackTabs)
        {
            tabs.removeFromParent();
        }

        this.dockStackTabs.clear();
        this.dockStackByPanelId.clear();

        for (UIDraggable h : this.dragHandlesById.values())
        {
            h.resetFlex();
        }

        this.applyPanelBoundsFromStacks(stackInfos);
        this.rebuildDockStackTabs(stackInfos);

        this.splitterHandleInfos.clear();
        EditorLayoutNode.computeSplitterHandles(root, 0F, 0F, 1F, 1F, this.splitterHandleInfos);

        for (int i = 0; i < splitters.size(); i++)
        {
            UIDraggable handle = this.createSplitterHandle(i);
            this.splitterHandles.add(handle);
            this.addBefore(this.borders, handle);
        }

        if (this.layoutLocked)
        {
            for (UIDraggable h : this.dragHandlesById.values())
            {
                h.setVisible(false);
            }
        }
        else
        {
            this.applyDragHandleBoundsFromStacks(stackInfos);
        }

        this.updateTabVisibility();

        if (resize)
        {
            this.resize();
            this.resize();
        }
    }

    private void updateFlexBoundsOnly(EditorLayoutNode root)
    {
        List<DockStackInfo> stackInfos = new ArrayList<>();

        this.collectDockStacks(root, 0F, 0F, 1F, 1F, stackInfos);
        this.applyPanelBoundsFromStacks(stackInfos);

        if (!this.updateDockStackTabsBoundsOnly(stackInfos))
        {
            this.rebuildDockStackTabs(stackInfos);
        }

        this.splitterHandleInfos.clear();
        EditorLayoutNode.computeSplitterHandles(root, 0F, 0F, 1F, 1F, this.splitterHandleInfos);
        this.syncSplitterHandleBounds();
        this.applyDragHandleBoundsFromStacks(stackInfos);
        this.updateTabVisibility();
    }

    private void updateTabVisibility()
    {
        boolean show = this.gate.get();

        if (!show)
        {
            for (UIElement panel : this.panelById.values())
            {
                panel.setVisible(false);
            }
        }
        else
        {
            for (Map.Entry<String, UIElement> entry : this.panelById.entrySet())
            {
                entry.getValue().setVisible(this.isPanelActive(entry.getKey()));
            }
        }

        for (Map.Entry<String, UIDraggable> entry : this.dragHandlesById.entrySet())
        {
            DockStackInfo stack = this.dockStackByPanelId.get(entry.getKey());
            boolean active = stack != null && entry.getKey().equals(stack.activePanelId);

            entry.getValue().setVisible(show && !this.layoutLocked && active);
        }

        for (UIDockStackTabs tabs : this.dockStackTabs)
        {
            tabs.setVisible(show);
        }

        this.onChanged.run();
    }

    /* Splitter handles */

    private void applySplitterHandleBounds(UIDraggable handle, EditorLayoutNode.SplitterHandleInfo info)
    {
        int ew = this.area.w;
        int eh = this.area.h;

        if (ew < EDITOR_MIN_SIZE_FOR_PX_HANDLES || eh < EDITOR_MIN_SIZE_FOR_PX_HANDLES)
        {
            handle.relative(this).x(info.hx).y(info.hy).w(info.hw).h(info.hh);
            return;
        }

        if (info.horizontal)
        {
            float centerY = info.hy + info.hh * 0.5F;
            float hyNew = centerY - (SPLITTER_HANDLE_PX / (2F * eh));
            handle.relative(this).x(info.hx).y(hyNew).w(info.hw).h(SPLITTER_HANDLE_PX);
        }
        else
        {
            float centerX = info.hx + info.hw * 0.5F;
            float hxNew = centerX - (SPLITTER_HANDLE_PX / (2F * ew));
            handle.relative(this).x(hxNew).y(info.hy).w(SPLITTER_HANDLE_PX).h(info.hh);
        }
    }

    private void syncSplitterHandleBounds()
    {
        for (int i = 0; i < this.splitterHandles.size() && i < this.splitterHandleInfos.size(); i++)
        {
            this.applySplitterHandleBounds(this.splitterHandles.get(i), this.splitterHandleInfos.get(i));
        }
    }

    private UIDraggable createSplitterHandle(int index)
    {
        UIDraggable handle = new UIDraggable((context) -> this.applySplitterDrag(context.mouseX, context.mouseY))
        {
            @Override
            protected boolean subMouseClicked(UIContext context)
            {
                UIDockLayout.this.beginSplitterDrag(index, context.mouseX, context.mouseY);
                boolean handled = super.subMouseClicked(context);

                if (!handled)
                {
                    UIDockLayout.this.clearSplitterDragState();
                }

                return handled;
            }
        };

        handle.dragEnd(() ->
        {
            this.clearSplitterDragState();
            this.onSplitterDragEnd.run();
        });
        handle.reference(() -> this.getSplitterHandleReferencePosition(index))
            .referenceAxis(!this.splitterHandleInfos.get(index).horizontal, this.splitterHandleInfos.get(index).horizontal);
        handle.rendering((context) -> this.renderSplitter(context, index));
        this.applySplitterHandleBounds(handle, this.splitterHandleInfos.get(index));

        return handle;
    }

    private void beginSplitterDrag(int index, int mouseX, int mouseY)
    {
        if (index < 0 || index >= this.splitterHandleInfos.size())
        {
            this.clearSplitterDragState();
            return;
        }

        this.draggedSplitterIndices.clear();
        this.draggedSplitterIndices.add(index);
        this.splitterGrabTime = System.currentTimeMillis();
        boolean horizontal = this.splitterHandleInfos.get(index).horizontal;

        for (int i = 0; i < this.splitterHandles.size() && i < this.splitterHandleInfos.size(); i++)
        {
            if (i == index || this.splitterHandleInfos.get(i).horizontal == horizontal)
            {
                continue;
            }

            UIDraggable handle = this.splitterHandles.get(i);

            if (this.isInsideSplitterIntersectionHitbox(handle, mouseX, mouseY))
            {
                this.draggedSplitterIndices.add(i);
            }
        }
    }

    private boolean isInsideSplitterIntersectionHitbox(UIDraggable handle, int mouseX, int mouseY)
    {
        int padding = SPLITTER_LINK_HITBOX_PADDING_PX;

        return mouseX >= handle.area.x - padding
            && mouseX < handle.area.ex() + padding
            && mouseY >= handle.area.y - padding
            && mouseY < handle.area.ey() + padding;
    }

    private void clearSplitterDragState()
    {
        this.draggedSplitterIndices.clear();
    }

    /* The grab arms only after a short hold, so a quick click meant for something near the splitter
     * doesn't accidentally resize the panels. */
    private boolean isSplitterGrabArmed()
    {
        return System.currentTimeMillis() - this.splitterGrabTime >= SPLITTER_GRAB_DELAY_MS;
    }

    private void applySplitterDrag(int mouseX, int mouseY)
    {
        if (this.draggedSplitterIndices.isEmpty() || !this.isSplitterGrabArmed())
        {
            return;
        }

        BaseValue.edit(this.source.value(), (__) ->
        {
            List<EditorLayoutNode.SplitterNode> splitters = this.layoutSplittersForWrite();

            for (int draggedIndex : this.draggedSplitterIndices)
            {
                this.applySplitterRatioFromMouse(splitters, draggedIndex, mouseX, mouseY);
            }
        });

        this.setupFlex(true);
    }

    private void applySplitterRatioFromMouse(List<EditorLayoutNode.SplitterNode> splitters, int index, int mouseX, int mouseY)
    {
        if (index < 0 || index >= splitters.size())
        {
            return;
        }

        float ratio = this.getSplitterRatioFromMouse(index, mouseX, mouseY);

        if (ratio >= 0F)
        {
            splitters.get(index).setRatio(ratio);
        }
    }

    private float getSplitterRatioFromMouse(int index, int mouseX, int mouseY)
    {
        if (index < 0 || index >= this.splitterHandleInfos.size())
        {
            return -1F;
        }

        EditorLayoutNode.SplitterHandleInfo info = this.splitterHandleInfos.get(index);
        int ex = this.area.x;
        int ey = this.area.y;
        int ew = Math.max(1, this.area.w);
        int eh = Math.max(1, this.area.h);
        float ratio = info.horizontal
            ? (mouseY - (ey + info.py * eh)) / (info.ph * eh)
            : (mouseX - (ex + info.px * ew)) / (info.pw * ew);

        return MathUtils.clamp(ratio, 0.05F, 0.95F);
    }

    private Vector2i getSplitterHandleReferencePosition(int index)
    {
        List<EditorLayoutNode.SplitterNode> splitters = this.layoutSplitters();

        if (index < 0 || index >= this.splitterHandleInfos.size() || index >= splitters.size())
        {
            return new Vector2i(this.area.x, this.area.y);
        }

        EditorLayoutNode.SplitterHandleInfo info = this.splitterHandleInfos.get(index);
        float r = splitters.get(index).getRatio();
        int ex = this.area.x;
        int ey = this.area.y;
        int ew = Math.max(1, this.area.w);
        int eh = Math.max(1, this.area.h);
        int hx = ex + (int) ((info.px + (info.horizontal ? info.pw * 0.5F : r * info.pw)) * ew);
        int hy = ey + (int) ((info.py + (info.horizontal ? r * info.ph : info.ph * 0.5F)) * eh);

        return new Vector2i(hx, hy);
    }

    private void renderSplitter(UIContext context, int index)
    {
        if (index < 0 || index >= this.splitterHandles.size() || index >= this.splitterHandleInfos.size())
        {
            return;
        }

        UIDraggable splitter = this.splitterHandles.get(index);
        EditorLayoutNode.SplitterHandleInfo info = this.splitterHandleInfos.get(index);
        int lineColor = BBSColors.primaryColor(Colors.A100);

        if (splitter.isDragging() || splitter.area.isInside(context))
        {
            context.requestCursor(this.getSplitterCursor(index, context.mouseX, context.mouseY));
        }

        if ((!splitter.isDragging() && !this.draggedSplitterIndices.contains(index)) || !this.isSplitterGrabArmed())
        {
            return;
        }

        if (info.horizontal)
        {
            int cy = splitter.area.y + splitter.area.h / 2;
            int half = SPLITTER_HANDLE_LINE_PX / 2;
            context.batcher.box(splitter.area.x, cy - half, splitter.area.ex(), cy - half + SPLITTER_HANDLE_LINE_PX, lineColor);
        }
        else
        {
            int cx = splitter.area.x + splitter.area.w / 2;
            int half = SPLITTER_HANDLE_LINE_PX / 2;
            context.batcher.box(cx - half, splitter.area.y, cx - half + SPLITTER_HANDLE_LINE_PX, splitter.area.ey(), lineColor);
        }
    }

    private int getSplitterCursor(int index, int mouseX, int mouseY)
    {
        if (index < 0 || index >= this.splitterHandleInfos.size())
        {
            return GLFW.GLFW_ARROW_CURSOR;
        }

        EditorLayoutNode.SplitterHandleInfo info = this.splitterHandleInfos.get(index);

        return this.isInsideSplitterIntersection(index, mouseX, mouseY)
            ? GLFW.GLFW_CROSSHAIR_CURSOR
            : info.horizontal
            ? GLFW.GLFW_VRESIZE_CURSOR
            : GLFW.GLFW_HRESIZE_CURSOR;
    }

    private boolean isInsideSplitterIntersection(int index, int mouseX, int mouseY)
    {
        if (index < 0 || index >= this.splitterHandleInfos.size())
        {
            return false;
        }

        boolean horizontal = this.splitterHandleInfos.get(index).horizontal;

        for (int i = 0; i < this.splitterHandles.size() && i < this.splitterHandleInfos.size(); i++)
        {
            if (i == index || this.splitterHandleInfos.get(i).horizontal == horizontal)
            {
                continue;
            }

            if (this.isInsideSplitterIntersectionHitbox(this.splitterHandles.get(i), mouseX, mouseY))
            {
                return true;
            }
        }

        return false;
    }

    /* Dock stacks */

    private void collectDockStacks(EditorLayoutNode node, float x, float y, float w, float h, List<DockStackInfo> out)
    {
        if (node instanceof EditorLayoutNode.PanelNode)
        {
            String panelId = ((EditorLayoutNode.PanelNode) node).getPanelId();
            List<String> ids = new ArrayList<>();
            ids.add(panelId);
            out.add(new DockStackInfo(ids, panelId, x, y, w, h));

            return;
        }

        if (node instanceof EditorLayoutNode.StackNode)
        {
            EditorLayoutNode.StackNode stack = (EditorLayoutNode.StackNode) node;
            out.add(new DockStackInfo(new ArrayList<>(stack.getPanelIds()), stack.getActivePanelId(), x, y, w, h));

            return;
        }

        if (!(node instanceof EditorLayoutNode.SplitterNode))
        {
            return;
        }

        EditorLayoutNode.SplitterNode splitter = (EditorLayoutNode.SplitterNode) node;

        if (splitter.isHorizontal())
        {
            float h1 = h * splitter.getRatio();

            this.collectDockStacks(splitter.getFirst(), x, y, w, h1, out);
            this.collectDockStacks(splitter.getSecond(), x, y + h1, w, h - h1, out);
        }
        else
        {
            float w1 = w * splitter.getRatio();

            this.collectDockStacks(splitter.getFirst(), x, y, w1, h, out);
            this.collectDockStacks(splitter.getSecond(), x + w1, y, w - w1, h, out);
        }
    }

    private void applyPanelBoundsFromStacks(List<DockStackInfo> stackInfos)
    {
        this.dockStackByPanelId.clear();
        this.currentStacks.clear();
        this.currentStacks.addAll(stackInfos);

        for (DockStackInfo info : stackInfos)
        {
            int topOffset = info.isStacked() ? DOCK_STACK_TABS_HEIGHT_PX : 0;

            for (String panelId : info.panelIds)
            {
                UIElement panel = this.panelById.get(panelId);

                if (panel == null)
                {
                    continue;
                }

                /* Inset panels so their content keeps a small gutter to the cell edges (the dock surface shows through). */
                int pad = PANEL_PADDING_PX;

                panel.relative(this)
                    .x(info.x, pad)
                    .y(info.y, topOffset + pad)
                    .w(info.w, -pad * 2)
                    .h(info.h, -topOffset - pad * 2);
                this.dockStackByPanelId.put(panelId, info);
            }
        }
    }

    private void rebuildDockStackTabs(List<DockStackInfo> stackInfos)
    {
        for (UIDockStackTabs tabs : this.dockStackTabs)
        {
            tabs.removeFromParent();
        }

        this.dockStackTabs.clear();

        for (DockStackInfo info : stackInfos)
        {
            if (!info.isStacked())
            {
                continue;
            }

            UIDockStackTabs tabs = new UIDockStackTabs(this);
            tabs.configure(info);

            /* Inset the tab bar by the same gutter as the panels so tabs + content line up as one padded panel. */
            tabs.relative(this).x(info.x, PANEL_PADDING_PX).y(info.y, PANEL_PADDING_PX).w(info.w, -PANEL_PADDING_PX * 2).h(DOCK_STACK_TABS_HEIGHT_PX);
            this.dockStackTabs.add(tabs);
            this.add(tabs);
        }

        /* The drop overlay draws insertion carets over the tab bars, so it must stay above them */
        this.remove((IUIElement) this.dropHighlight);
        this.add(this.dropHighlight);
    }

    private boolean updateDockStackTabsBoundsOnly(List<DockStackInfo> stackInfos)
    {
        List<DockStackInfo> stackedInfos = new ArrayList<>();

        for (DockStackInfo info : stackInfos)
        {
            if (info.isStacked())
            {
                stackedInfos.add(info);
            }
        }

        if (stackedInfos.size() != this.dockStackTabs.size())
        {
            return false;
        }

        for (int i = 0; i < stackedInfos.size(); i++)
        {
            if (!this.dockStackTabs.get(i).matches(stackedInfos.get(i)))
            {
                return false;
            }
        }

        for (int i = 0; i < stackedInfos.size(); i++)
        {
            UIDockStackTabs tabs = this.dockStackTabs.get(i);
            DockStackInfo info = stackedInfos.get(i);

            tabs.configure(info);

            /* Inset the tab bar by the same gutter as the panels so tabs + content line up as one padded panel. */
            tabs.relative(this).x(info.x, PANEL_PADDING_PX).y(info.y, PANEL_PADDING_PX).w(info.w, -PANEL_PADDING_PX * 2).h(DOCK_STACK_TABS_HEIGHT_PX);
        }

        return true;
    }

    private void applyDragHandleBoundsFromStacks(List<DockStackInfo> stackInfos)
    {
        for (UIDraggable handle : this.dragHandlesById.values())
        {
            handle.setVisible(false);
        }

        int editorHeight = Math.max(1, this.area.h);

        for (DockStackInfo info : stackInfos)
        {
            UIDraggable handle = this.dragHandlesById.get(info.activePanelId);

            if (handle == null)
            {
                continue;
            }

            float tabsOffset = info.isStacked() ? (float) DOCK_STACK_TABS_HEIGHT_PX / editorHeight : 0F;

            /* The whole panel below the tab bar is the drag surface while unlocked */
            handle.relative(this)
                .x(info.x)
                .y(info.y + tabsOffset)
                .w(info.w)
                .h(info.h - tabsOffset);
            handle.setVisible(!this.layoutLocked);
        }
    }

    /* Panel drag-to-dock */

    private void clearPanelDragState()
    {
        this.draggingPanelId = null;
        this.armedPanelId = null;
        this.dropCell = null;
        this.dropZone = EditorLayoutNode.ZONE_NONE;
        this.dropTabSlot = -1;
        this.dropOverTabStrip = false;
    }

    /**
     * Start dragging a panel (from its body or its tab); no-op when a drag is already running.
     * The grab position seeds the floating drag card: the card keeps the grabbed spot under the
     * cursor, so it feels like the panel's rectangle was picked up where it was grabbed.
     */
    private void beginPanelDrag(String panelId, int grabX, int grabY)
    {
        if (this.draggingPanelId != null)
        {
            return;
        }

        this.draggingPanelId = panelId;
        this.dropCell = null;
        this.dropZone = EditorLayoutNode.ZONE_NONE;
        this.dropTabSlot = -1;
        this.dropOverTabStrip = false;
        this.dropAnimStart = 0;

        DockStackInfo source = this.dockStackByPanelId.get(panelId);
        int cellW = source != null ? this.cellX2(source) - this.cellX1(source) : 0;
        int cellH = source != null ? this.cellY2(source) - this.cellY1(source) : 0;

        this.cardW = MathUtils.clamp(Math.round(cellW * DRAG_CARD_SCALE), DRAG_CARD_MIN_W, DRAG_CARD_MAX_W);
        this.cardH = MathUtils.clamp(Math.round(cellH * DRAG_CARD_SCALE), DRAG_CARD_MIN_H, DRAG_CARD_MAX_H);
        this.dragGrabU = cellW > 0 ? MathUtils.clamp((grabX - this.cellX1(source)) / (float) cellW, 0F, 1F) : 0.5F;
        this.dragGrabV = cellH > 0 ? MathUtils.clamp((grabY - this.cellY1(source)) / (float) cellH, 0F, 1F) : 0.5F;
        this.updateDragCard(grabX, grabY);
    }

    private void updateDragCard(int mouseX, int mouseY)
    {
        this.cardX = mouseX - Math.round(this.dragGrabU * this.cardW);
        this.cardY = mouseY - Math.round(this.dragGrabV * this.cardH);
    }

    /**
     * Per-frame tick while a panel's drag surface is held: the hold arms the drag, and only
     * crossing {@link #TAB_DRAG_THRESHOLD_PX} starts it.
     */
    private void handlePanelDragTick(String panelId, UIContext context)
    {
        if (this.draggingPanelId != null)
        {
            return;
        }

        if (!panelId.equals(this.armedPanelId))
        {
            this.armedPanelId = panelId;
            this.armedMouseX = context.mouseX;
            this.armedMouseY = context.mouseY;

            return;
        }

        if (Math.abs(context.mouseX - this.armedMouseX) + Math.abs(context.mouseY - this.armedMouseY) >= TAB_DRAG_THRESHOLD_PX)
        {
            this.beginPanelDrag(panelId, this.armedMouseX, this.armedMouseY);
        }
    }

    /**
     * Re-resolve the drop target from the mouse position. Cells (layout-tree rectangles) tile the
     * dock without gaps, so unlike hit-testing the inset panel areas there are no dead spots between
     * panels, over tab bars or on splitters — every position maps to exactly one (cell, zone), which
     * keeps the preview stable and drops reliable.
     */
    private void updatePanelDrag(int mouseX, int mouseY)
    {
        this.dropCell = null;
        this.dropZone = EditorLayoutNode.ZONE_NONE;
        this.dropTabSlot = -1;
        this.dropOverTabStrip = false;

        if (this.draggingPanelId == null)
        {
            return;
        }

        for (DockStackInfo info : this.currentStacks)
        {
            int x = this.cellX1(info);
            int y = this.cellY1(info);
            int ex = this.cellX2(info);
            int ey = this.cellY2(info);

            if (mouseX < x || mouseX >= ex || mouseY < y || mouseY >= ey)
            {
                continue;
            }

            int w = ex - x;
            int h = ey - y;
            int strip = info.isStacked() ? DOCK_STACK_TABS_HEIGHT_PX : 0;
            float band = DROP_EDGE_BAND * Math.min(w, h);

            this.dropCell = info;
            this.dropZone = EditorLayoutNode.resolveDropZone(mouseX - x, mouseY - y, w, h, strip, band);

            if (this.dropZone == EditorLayoutNode.ZONE_CENTER)
            {
                this.dropOverTabStrip = mouseY - y < strip;
                this.dropTabSlot = this.computeDropTabSlot(info, x, mouseX, this.dropOverTabStrip);
            }

            break;
        }

        this.applySelfDropRules();
    }

    /**
     * The insertion slot among the cell's current tabs: over the tab bar the nearest tab boundary
     * (so the left half of a tab inserts before it, the right half after), over the body the end of
     * the bar.
     */
    private int computeDropTabSlot(DockStackInfo info, int cellX, int mouseX, boolean overTabStrip)
    {
        int count = info.panelIds.size();

        if (!overTabStrip)
        {
            return count;
        }

        int barX = cellX + PANEL_PADDING_PX;
        int slot = Math.round((mouseX - barX) / (float) DOCK_STACK_TABS_HEIGHT_PX);

        return MathUtils.clamp(slot, 0, count);
    }

    /**
     * Cancel drops that couldn't change anything, so the overlay never promises an action the drop
     * won't perform: any drop into a cell that holds only the dragged panel, and tab drops that
     * would land the tab exactly where it already is.
     */
    private void applySelfDropRules()
    {
        if (this.dropCell == null || this.draggingPanelId == null || !this.dropCell.panelIds.contains(this.draggingPanelId))
        {
            return;
        }

        boolean noop = this.dropCell.panelIds.size() == 1;

        if (!noop && this.dropZone == EditorLayoutNode.ZONE_CENTER)
        {
            if (!this.dropOverTabStrip)
            {
                /* Dropping a panel back onto its own body is a cancel; reordering its tab requires
                 * aiming at the tab bar itself */
                noop = true;
            }
            else
            {
                int dragIndex = this.dropCell.panelIds.indexOf(this.draggingPanelId);

                noop = (this.dropTabSlot == dragIndex || this.dropTabSlot == dragIndex + 1)
                    && this.draggingPanelId.equals(this.dropCell.activePanelId);
            }
        }

        if (noop)
        {
            this.dropCell = null;
            this.dropZone = EditorLayoutNode.ZONE_NONE;
            this.dropTabSlot = -1;
        }
    }

    /** Apply the pending drop (if any) and clear the drag. Shared by surface drags and tab drags. */
    private void finishPanelDrag()
    {
        String dragId = this.draggingPanelId;
        DockStackInfo cell = this.dropCell;
        int zone = this.dropZone;
        int slot = this.dropTabSlot;
        int fromX = this.cardX;
        int fromY = this.cardY;
        int fromW = this.cardW;
        int fromH = this.cardH;

        this.clearPanelDragState();

        if (dragId == null)
        {
            return;
        }

        if (cell != null && zone != EditorLayoutNode.ZONE_NONE)
        {
            /* Any member id identifies the cell; the mutations re-anchor self-targeted drops themselves */
            String targetId = cell.getAnchorPanelId();
            EditorLayoutNode root = this.layoutRoot();
            EditorLayoutNode newRoot;

            if (zone == EditorLayoutNode.ZONE_CENTER)
            {
                /* Visible tab slots count the dragged tab too when it lives in this cell; the mutation
                 * indexes tabs with the dragged panel excluded */
                int dragIndex = cell.panelIds.indexOf(dragId);
                int index = dragIndex >= 0 && slot > dragIndex ? slot - 1 : slot;

                newRoot = EditorLayoutNode.copyWithInsertTabAt(root, targetId, dragId, index);
            }
            else
            {
                newRoot = EditorLayoutNode.copyWithInsertSplitAt(root, targetId, dragId, zone);
            }

            if (newRoot != null && newRoot != root)
            {
                this.setLayoutRoot(newRoot);
                this.setupFlex(true);
            }
        }

        this.startDropAnimation(dragId, fromX, fromY, fromW, fromH);
    }

    /**
     * Glide the released card into the panel's cell — its new home after a successful drop (the
     * layout has already been rebuilt at this point), or its original cell when the drop changed
     * nothing, which reads as the panel snapping back.
     */
    private void startDropAnimation(String panelId, int fromX, int fromY, int fromW, int fromH)
    {
        DockStackInfo target = this.dockStackByPanelId.get(panelId);

        if (target == null)
        {
            return;
        }

        this.animPanelId = panelId;
        this.animFromX = fromX;
        this.animFromY = fromY;
        this.animFromW = fromW;
        this.animFromH = fromH;
        this.animToX = this.cellX1(target);
        this.animToY = this.cellY1(target);
        this.animToW = this.cellX2(target) - this.animToX;
        this.animToH = this.cellY2(target) - this.animToY;
        this.dropAnimStart = System.currentTimeMillis();
    }

    private UIDraggable createPanelDragHandle(String panelId)
    {
        UIDraggable handle = new UIDraggable((context) -> this.handlePanelDragTick(panelId, context));

        handle.dragEnd(this::finishPanelDrag);
        /* No visual of its own — the hand cursor and the drag card are the affordance */
        handle.hoverOnly().cursors(GLFW.GLFW_HAND_CURSOR, GLFW.GLFW_HAND_CURSOR).rendering((context) -> {});

        return handle;
    }

    /* Cell rectangles in pixels. Both corners round the accumulated normalized coordinate, so
     * adjacent cells always share the exact boundary pixel and hit-testing has no seams. */

    private int cellX1(DockStackInfo info)
    {
        return this.area.x + Math.round(info.x * this.area.w);
    }

    private int cellY1(DockStackInfo info)
    {
        return this.area.y + Math.round(info.y * this.area.h);
    }

    private int cellX2(DockStackInfo info)
    {
        return this.area.x + Math.round((info.x + info.w) * this.area.w);
    }

    private int cellY2(DockStackInfo info)
    {
        return this.area.y + Math.round((info.y + info.h) * this.area.h);
    }

    /* Rendering */

    private void renderPanelSurfaces(UIContext context)
    {
        this.area.render(context.batcher, BBSColors.a50());

        for (UIElement panel : this.panelById.values())
        {
            if (panel.isVisible())
            {
                panel.area.render(context.batcher, BBSColors.a25());
            }
        }
    }

    /* Interface shadows were removed, so panel borders draw nothing. The renderable is kept as the
     * z-order anchor that splitter handles are inserted before (see addBefore(this.borders, ...)). */
    private void renderPanelBorders(UIContext context)
    {}

    /**
     * Drop feedback while a panel drag is running, and the landing animation after it. The target
     * is re-resolved here every frame (one shared code path for surface and tab drags), and the
     * cursor, the highlight and the eventual drop all derive from the same (cell, zone, slot) so
     * they can't disagree: edge zones highlight exactly the half of the cell the panel will occupy,
     * the tab zone outlines the cell and marks the insertion slot in the tab bar. The dragged
     * panel's cell dims and a floating card follows the cursor; on release the card glides into the
     * panel's final cell.
     */
    private void renderDropZoneOverlay(UIContext context)
    {
        if (this.layoutLocked)
        {
            this.dropAnimStart = 0;

            return;
        }

        if (this.draggingPanelId == null)
        {
            this.renderDropAnimation(context);

            return;
        }

        this.updatePanelDrag(context.mouseX, context.mouseY);
        this.updateDragCard(context.mouseX, context.mouseY);
        context.requestCursor(this.getDropZoneCursor());

        /* Dim the cell the panel is being lifted out of */
        DockStackInfo source = this.dockStackByPanelId.get(this.draggingPanelId);

        if (source != null)
        {
            context.batcher.box(this.cellX1(source), this.cellY1(source), this.cellX2(source), this.cellY2(source), Colors.setA(Colors.A100, 0.25F));
        }

        if (this.dropCell != null && this.dropZone != EditorLayoutNode.ZONE_NONE)
        {
            int x = this.cellX1(this.dropCell);
            int y = this.cellY1(this.dropCell);
            int ex = this.cellX2(this.dropCell);
            int ey = this.cellY2(this.dropCell);

            if (this.dropZone == EditorLayoutNode.ZONE_CENTER)
            {
                this.renderTabDropPreview(context, x, y, ex, ey);
            }
            else
            {
                float[] rect = EditorLayoutNode.dropPreviewRect(this.dropZone);
                int w = ex - x;
                int h = ey - y;
                int px = x + Math.round(rect[0] * w);
                int py = y + Math.round(rect[1] * h);
                int pex = x + Math.round((rect[0] + rect[2]) * w);
                int pey = y + Math.round((rect[1] + rect[3]) * h);

                context.batcher.box(px, py, pex, pey, BBSColors.primaryColor(Colors.A25));
                this.renderDropZoneOutline(context, px, py, pex, pey, BBSColors.primaryColor(Colors.A100));
            }
        }

        this.renderDragCard(context, this.draggingPanelId, this.cardX, this.cardY, this.cardW, this.cardH, 1F);
    }

    /** Tab join: outline the whole cell and highlight the (future) tab bar with an insertion caret. */
    private void renderTabDropPreview(UIContext context, int x, int y, int ex, int ey)
    {
        int border = BBSColors.primaryColor(Colors.A100);
        int fill = BBSColors.primaryColor(Colors.A25);
        int barX = x + PANEL_PADDING_PX;
        int barY = y + PANEL_PADDING_PX;
        int barEx = ex - PANEL_PADDING_PX;
        int barEy = barY + DOCK_STACK_TABS_HEIGHT_PX;

        this.renderDropZoneOutline(context, x, y, ex, ey, border);
        context.batcher.box(barX, barY, barEx, barEy, fill);

        int slot = Math.max(0, this.dropTabSlot);
        int caretX = MathUtils.clamp(barX + slot * DOCK_STACK_TABS_HEIGHT_PX, barX, barEx - 2);

        context.batcher.box(caretX, barY, caretX + 2, barEy, border);
    }

    private void renderDropZoneOutline(UIContext context, int x, int y, int ex, int ey, int color)
    {
        int t = 2;

        context.batcher.box(x, y, ex, y + t, color);
        context.batcher.box(x, ey - t, ex, ey, color);
        context.batcher.box(x, y + t, x + t, ey - t, color);
        context.batcher.box(ex - t, y + t, ex, ey - t, color);
    }

    /** A shrunken panel rectangle standing in for the dragged panel (also the landing animation's sprite). */
    private void renderDragCard(UIContext context, String panelId, int x, int y, int w, int h, float alpha)
    {
        int border = Colors.setA(Colors.WHITE, 0.4F * alpha);

        context.batcher.box(x, y, x + w, y + h, Colors.setA(BBSColors.a75(), 0.85F * alpha));
        context.batcher.box(x, y, x + w, y + 1, border);
        context.batcher.box(x, y + h - 1, x + w, y + h, border);
        context.batcher.box(x, y + 1, x + 1, y + h - 1, border);
        context.batcher.box(x + w - 1, y + 1, x + w, y + h - 1, border);
        context.batcher.icon(this.getDockPanelIcon(panelId), Colors.setA(Colors.WHITE, alpha), x + w / 2, y + h / 2, 0.5F, 0.5F);
    }

    /** After release the card eases into the panel's final cell, fading as it lands. */
    private void renderDropAnimation(UIContext context)
    {
        if (this.dropAnimStart <= 0)
        {
            return;
        }

        float t = (System.currentTimeMillis() - this.dropAnimStart) / (float) DROP_ANIMATION_MS;

        if (t >= 1F)
        {
            this.dropAnimStart = 0;

            return;
        }

        float eased = 1F - (1F - t) * (1F - t) * (1F - t);
        int x = Math.round(this.animFromX + (this.animToX - this.animFromX) * eased);
        int y = Math.round(this.animFromY + (this.animToY - this.animFromY) * eased);
        int w = Math.round(this.animFromW + (this.animToW - this.animFromW) * eased);
        int h = Math.round(this.animFromH + (this.animToH - this.animFromH) * eased);

        this.renderDragCard(context, this.animPanelId, x, y, w, h, 1F - eased * eased);
    }

    private int getDropZoneCursor()
    {
        switch (this.dropZone)
        {
            case EditorLayoutNode.EDGE_LEFT:
            case EditorLayoutNode.EDGE_RIGHT:
                return GLFW.GLFW_HRESIZE_CURSOR;
            case EditorLayoutNode.EDGE_TOP:
            case EditorLayoutNode.EDGE_BOTTOM:
                return GLFW.GLFW_VRESIZE_CURSOR;
            case EditorLayoutNode.ZONE_CENTER:
                return GLFW.GLFW_HAND_CURSOR;
            default:
                return GLFW.GLFW_ARROW_CURSOR;
        }
    }

    /* Helper types */

    private static class DockStackInfo
    {
        public final List<String> panelIds;
        public final String activePanelId;
        public final float x;
        public final float y;
        public final float w;
        public final float h;

        public DockStackInfo(List<String> panelIds, String activePanelId, float x, float y, float w, float h)
        {
            this.panelIds = panelIds;
            this.activePanelId = activePanelId;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }

        public boolean isStacked()
        {
            return this.panelIds.size() > 1;
        }

        public String getAnchorPanelId()
        {
            return this.panelIds.isEmpty() ? "" : this.panelIds.get(0);
        }
    }

    private static class UIDockStackTabs extends UIElement
    {
        private final UIDockLayout layout;
        private String anchorPanelId = "";
        private final List<String> panelIds = new ArrayList<>();
        private String activePanelId;

        /* Tab press state: a press arms, crossing the drag threshold turns it into a panel drag,
         * releasing without dragging is the activate click. */
        private int pressedTabIndex = -1;
        private int pressedMouseX;
        private int pressedMouseY;
        private boolean draggingTab;

        /* Reused across frames; its label is repointed to whichever tab the cursor is over. */
        private final LabelTooltip tabTooltip = new LabelTooltip(IKey.raw(""), Direction.BOTTOM);

        public UIDockStackTabs(UIDockLayout layout)
        {
            this.layout = layout;
        }

        public void configure(DockStackInfo info)
        {
            this.anchorPanelId = info.getAnchorPanelId();
            this.panelIds.clear();
            this.panelIds.addAll(info.panelIds);
            this.activePanelId = info.activePanelId;
            this.setVisible(info.isStacked());
        }

        public boolean matches(DockStackInfo info)
        {
            return this.anchorPanelId.equals(info.getAnchorPanelId()) && this.panelIds.equals(info.panelIds);
        }

        @Override
        public boolean subMouseClicked(UIContext context)
        {
            if (!this.isVisible() || context.mouseButton != 0 || !this.area.isInside(context) || this.panelIds.isEmpty())
            {
                return super.subMouseClicked(context);
            }

            int index = this.getTabIndex(context.mouseX);

            if (index >= 0 && index < this.panelIds.size())
            {
                if (this.layout.isLocked())
                {
                    /* Tab switching isn't docking, so it stays a plain click while locked */
                    this.activateTab(index);
                }
                else
                {
                    this.pressedTabIndex = index;
                    this.pressedMouseX = context.mouseX;
                    this.pressedMouseY = context.mouseY;
                    this.draggingTab = false;
                }

                return true;
            }

            return super.subMouseClicked(context);
        }

        @Override
        protected boolean subMouseReleased(UIContext context)
        {
            if (this.pressedTabIndex >= 0)
            {
                int index = this.pressedTabIndex;
                boolean dragged = this.draggingTab;

                this.pressedTabIndex = -1;
                this.draggingTab = false;

                if (dragged)
                {
                    this.layout.finishPanelDrag();
                }
                else if (this.area.isInside(context) && this.getTabIndex(context.mouseX) == index)
                {
                    this.activateTab(index);
                }
            }

            return super.subMouseReleased(context);
        }

        private void activateTab(int index)
        {
            UIUtils.playClick();
            this.layout.activateDockStackTab(this.anchorPanelId, this.panelIds.get(index));
        }

        @Override
        public void render(UIContext context)
        {
            if (!this.isVisible() || this.panelIds.isEmpty())
            {
                return;
            }

            /* An armed press turns into a panel drag once the cursor travels far enough */
            if (this.pressedTabIndex >= 0 && !this.draggingTab
                && Math.abs(context.mouseX - this.pressedMouseX) + Math.abs(context.mouseY - this.pressedMouseY) >= TAB_DRAG_THRESHOLD_PX)
            {
                this.draggingTab = true;
                this.layout.beginPanelDrag(this.panelIds.get(this.pressedTabIndex), this.pressedMouseX, this.pressedMouseY);
            }

            boolean inside = this.area.isInside(context);
            int hoveredIndex = inside ? this.getTabIndex(context.mouseX) : -1;

            if (inside)
            {
                context.requestCursor(GLFW.GLFW_HAND_CURSOR);
            }

            /* Point the tooltip at the hovered tab's panel name (or clear it between tabs). */
            if (hoveredIndex >= 0)
            {
                this.tabTooltip.label = this.layout.getDockPanelLabel(this.panelIds.get(hoveredIndex));
                this.tooltip = this.tabTooltip;
            }
            else
            {
                this.tooltip = null;
            }

            int tabSize = this.getTabSize();
            int y = this.area.y;
            int ey = this.area.ey();

            context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), BBSColors.a25());

            for (int i = 0; i < this.panelIds.size(); i++)
            {
                int x = this.area.x + i * tabSize;

                if (x >= this.area.ex())
                {
                    break;
                }

                int ex = Math.min(this.area.ex(), x + tabSize);
                String panelId = this.panelIds.get(i);
                boolean active = panelId.equals(this.activePanelId);
                boolean lifted = panelId.equals(this.layout.draggingPanelId);
                Icon icon = this.layout.getDockPanelIcon(panelId);

                if (active)
                {
                    Area.SHARED.set(x, y, ex - x, ey - y);
                    UIIcon.renderHighlight(context.batcher, Area.SHARED, Direction.BOTTOM);
                }

                /* The tab being dragged fades out; the ghost at the cursor carries its icon */
                context.batcher.icon(icon, lifted ? Colors.setA(Colors.WHITE, 0.3F) : Colors.WHITE, (x + ex) / 2, (y + ey) / 2, 0.5F, 0.5F);
            }

            super.render(context);

            /* super.render anchored the tooltip to the whole bar; slide it under the hovered tab so
             * the name pops up beneath the exact icon the cursor is on (globalX is a translation, so
             * adding the local tab offset stays correct). */
            if (hoveredIndex >= 0 && context.tooltip.element == this)
            {
                int tabX = hoveredIndex * tabSize;

                context.tooltip.area.x += tabX;
                context.tooltip.area.w = Math.min(this.area.w, tabX + tabSize) - tabX;
            }
        }

        private int getTabSize()
        {
            return Math.max(1, this.area.h);
        }

        private int getTabIndex(int mouseX)
        {
            int index = (mouseX - this.area.x) / this.getTabSize();

            if (index < 0 || index >= this.panelIds.size())
            {
                return -1;
            }

            return index;
        }
    }
}
