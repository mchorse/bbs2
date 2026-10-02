package mchorse.bbs_mod.ui.framework.elements.input.keyframes.graphs;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.utils.TimeUtils;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.replays.KeyframeLoop;
import mchorse.bbs_mod.film.replays.KeyframeSection;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.settings.values.IValueListener;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeElement;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeGroup;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.shapes.IKeyframeShapeRenderer;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.shapes.KeyframeShapeRenderers;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.Scale;
import mchorse.bbs_mod.ui.utils.Scroll;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.renderers.TimelineRulerRenderer;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.KeyframeShape;
import org.joml.Matrix4f;
import mchorse.bbs_mod.graphics.window.BBSInput;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class UIKeyframeDopeSheet implements IUIKeyframeGraph
{
    private static final int INDENT_DEPTH_STEP = 4;
    private static final float TRACK_BAR_ALPHA = 0.3F;

    private static final int LABEL_TEXT_LEFT = 5;
    private static final int LABEL_RIGHT_PAD = 2;
    private static final int LABEL_ICON_SIZE = 16;
    private static final int LABEL_TEXT_ICON_GAP = 3;

    private UIKeyframes keyframes;

    private List<UIKeyframeElement> elements = new ArrayList<>();
    private List<UIKeyframeSheet> sheets = new ArrayList<>();
    private Map<UIKeyframeSheet, Integer> sheetYCache = new HashMap<>();
    private Map<UIKeyframeGroup, Integer> groupYCache = new HashMap<>();
    private UIKeyframeSheet lastSheet;
    private UIKeyframeSheet selectionAnchor;
    private Map<UIKeyframeElement, UIKeyframeGroup> parents = new HashMap<>();

    private Scroll dopeSheet;
    private double trackHeight;

    private KeyframeSection stretchingSection;
    private int stretchingRepeats;

    public static IKeyframeShapeRenderer renderShape(Keyframe frame, UIContext context, BufferBuilder builder, Matrix4f matrix, int x, int y, int offset, int c)
    {
        KeyframeShape keyframeShape = frame.getShape();
        IKeyframeShapeRenderer shape = KeyframeShapeRenderers.SHAPES.get(keyframeShape);

        shape.renderKeyframe(context, builder, matrix, x, y, offset, c);

        return shape;
    }

    public UIKeyframeDopeSheet(UIKeyframes keyframes)
    {
        this.keyframes = keyframes;
        this.dopeSheet = new Scroll(this.keyframes.area);
        this.dopeSheet.smoothScrolling(() -> !BBSSettings.scrollingDisableSmoothnessInEditors.get());
        this.dopeSheet.wheelScrollStep(() -> (int) this.trackHeight);

        this.setTrackHeight(16);
    }

    public double getTrackHeight()
    {
        return this.trackHeight;
    }

    public void setTrackHeight(double height)
    {
        this.trackHeight = MathUtils.clamp(height, 8D, 100D);
        this.updateScrollSize();

        this.dopeSheet.clamp();
    }

    private void updateScrollSize()
    {
        this.sheetYCache.clear();
        this.groupYCache.clear();
        this.dopeSheet.scrollSize = this.calculateLayout(this.elements, 0) + TOP_MARGIN;
        this.dopeSheet.clamp();
    }

    private int calculateLayout(List<UIKeyframeElement> elements, int y)
    {
        for (UIKeyframeElement element : elements)
        {
            if (element instanceof UIKeyframeSheet sheet)
            {
                if (!this.isVisible(sheet))
                {
                    continue;
                }

                this.sheetYCache.put(sheet, y);
            }
            else if (element instanceof UIKeyframeGroup group)
            {
                this.groupYCache.put(group, y);
            }

            y += (int) this.trackHeight;

            if (element instanceof UIKeyframeGroup group && !group.collapsed)
            {
                y = this.calculateLayout(group.children, y);
            }
        }

        return y;
    }

    private int getElementHeight(UIKeyframeElement element)
    {
        if (element instanceof UIKeyframeSheet sheet && !this.isVisible(sheet))
        {
            return 0;
        }

        if (element instanceof UIKeyframeGroup group)
        {
            int h = (int) this.trackHeight;

            if (!group.collapsed)
            {
                for (UIKeyframeElement child : group.children)
                {
                    h += this.getElementHeight(child);
                }
            }

            return h;
        }

        return (int) this.trackHeight;
    }

    /** A sheet is visible when no group above it is collapsed. */
    private boolean isVisible(UIKeyframeSheet sheet)
    {
        UIKeyframeGroup group = this.parents.get(sheet);

        while (group != null)
        {
            if (group.collapsed)
            {
                return false;
            }

            group = this.parents.get(group);
        }

        return true;
    }

    private int getSheetIndent(UIKeyframeSheet sheet)
    {
        if (sheet.indent <= 0)
        {
            return 0;
        }

        int labelWidth = Math.max(1, this.keyframes.getLabelWidth());
        float scale = MathUtils.clamp(labelWidth / 120F, 0.75F, 1.5F);
        int depthStep = Math.max(1, Math.round(INDENT_DEPTH_STEP * scale));

        return sheet.indent * depthStep;
    }

    /** Row index of a sheet among the laid-out rows, used to alternate its row shade. */
    private int getSheetRow(UIKeyframeSheet sheet)
    {
        Integer sheetY = this.sheetYCache.get(sheet);

        return sheetY == null ? 0 : sheetY / Math.max(1, (int) this.trackHeight);
    }

    private List<UIKeyframeSheet> getInteractiveSheets()
    {
        List<UIKeyframeSheet> sheets = new ArrayList<>();

        for (UIKeyframeSheet sheet : this.sheets)
        {
            if (this.isVisible(sheet))
            {
                sheets.add(sheet);
            }
        }

        return sheets;
    }

    /* Graphing */

    public Scroll getYAxis()
    {
        return this.dopeSheet;
    }

    public int getDopeSheetY()
    {
        return this.keyframes.area.y + TOP_MARGIN - (int) this.dopeSheet.getScroll();
    }

    public int getDopeSheetY(int sheet)
    {
        return this.getDopeSheetY(this.sheets.get(sheet));
    }

    public int getDopeSheetY(UIKeyframeSheet sheet)
    {
        Integer y = this.sheetYCache.get(sheet);

        return this.getDopeSheetY() + (y == null ? 0 : y);
    }

    /**
     * Whether given mouse coordinates are near the given point?
     */
    public static boolean isNear(double x, double y, int mouseX, int mouseY, boolean checkOnlyX)
    {
        if (checkOnlyX)
        {
            return Math.pow(mouseX - x, 2) < 25D;
        }

        return Math.pow(mouseX - x, 2) + Math.pow(mouseY - y, 2) < 25D;
    }

    /* Sheet management */

    @Override
    public void resetView()
    {
        this.keyframes.resetViewX();
    }

    @Override
    public UIKeyframeSheet getLastSheet()
    {
        List<UIKeyframeSheet> sheets = this.getInteractiveSheets();

        if (this.lastSheet != null && sheets.contains(this.lastSheet))
        {
            return this.lastSheet;
        }

        return CollectionUtils.getSafe(sheets, 0);
    }

    @Override
    public List<UIKeyframeSheet> getSheets()
    {
        return this.sheets;
    }

    /** Expand every group above the given sheet so its row is on screen. */
    public void reveal(UIKeyframeSheet sheet)
    {
        UIKeyframeGroup group = this.parents.get(sheet);

        while (group != null)
        {
            group.setCollapsed(false);
            group = this.parents.get(group);
        }

        this.updateScrollSize();
    }

    /**
     * Collapse or expand every group in the dope sheet at once, persisting each group's state
     * the same way a manual toggle does (see {@link UIKeyframeGroup#setCollapsed}). Collapsing
     * also drops selections that become hidden, so nothing stays selected off-screen.
     */
    public void setAllCollapsed(boolean collapsed)
    {
        this.setGroupsCollapsed(this.elements, collapsed);

        if (collapsed)
        {
            for (UIKeyframeSheet sheet : this.sheets)
            {
                if (!this.isVisible(sheet))
                {
                    sheet.selection.clear();
                }
            }
        }

        this.updateScrollSize();
    }

    private void setGroupsCollapsed(List<UIKeyframeElement> elements, boolean collapsed)
    {
        for (UIKeyframeElement element : elements)
        {
            if (element instanceof UIKeyframeGroup group)
            {
                group.setCollapsed(collapsed);
                this.setGroupsCollapsed(group.children, collapsed);
            }
        }
    }

    public void removeAllSheets()
    {
        this.elements.clear();
        this.sheets.clear();
        this.parents.clear();
        this.selectionAnchor = null;
        this.updateScrollSize();
    }

    public void addSheet(UIKeyframeSheet sheet)
    {
        this.elements.add(sheet);
        this.sheets.add(sheet);
        this.updateScrollSize();
    }

    public void addElement(UIKeyframeElement element)
    {
        this.elements.add(element);
        this.flatten(element, null);
        this.updateScrollSize();
    }

    @Override
    public void clearSelection()
    {
        for (UIKeyframeSheet sheet : this.sheets)
        {
            sheet.selection.clear();
        }

        this.pickKeyframe(null);
    }

    @Override
    public void selectAfter(float tick, int direction)
    {
        for (UIKeyframeSheet sheet : this.getInteractiveSheets())
        {
            sheet.selection.after(tick, direction);
        }

        this.pickSelected();
    }

    @Override
    public Keyframe getSelected()
    {
        if (this.lastSheet != null && this.sheets.contains(this.lastSheet))
        {
            Keyframe selected = this.lastSheet.selection.getFirst();

            if (selected != null)
            {
                return selected;
            }
        }

        for (UIKeyframeSheet sheet : this.sheets)
        {
            Keyframe first = sheet.selection.getFirst();

            if (first != null)
            {
                return first;
            }
        }

        return null;
    }

    @Override
    public UIKeyframeSheet getSheet(String id)
    {
        /* Lookup by id shouldn't depend on collapsed groups; callers reveal() when needed */
        for (UIKeyframeSheet sheet : this.sheets)
        {
            if (sheet.id.equals(id))
            {
                return sheet;
            }
        }

        return null;
    }

    @Override
    public void removeSelected()
    {
        for (UIKeyframeSheet sheet : this.sheets)
        {
            sheet.selection.removeSelected();
        }

        this.pickKeyframe(null);
    }

    private void flatten(UIKeyframeElement element, UIKeyframeGroup parent)
    {
        if (parent != null)
        {
            this.parents.put(element, parent);
        }

        if (element instanceof UIKeyframeSheet sheet)
        {
            this.sheets.add(sheet);
        }
        else if (element instanceof UIKeyframeGroup group)
        {
            for (UIKeyframeElement child : group.children)
            {
                this.flatten(child, group);
            }
        }
    }

    /* Selection */

    @Override
    public void selectByX(int mouseX)
    {
        for (int i = 0; i < sheets.size(); i++)
        {
            UIKeyframeSheet sheet = sheets.get(i);
            List keyframes = sheet.channel.getKeyframes();

            for (int j = 0; j < keyframes.size(); j++)
            {
                Keyframe keyframe = (Keyframe) keyframes.get(j);
                int x = this.keyframes.toGraphX(keyframe.getTick());
                int y = this.getDopeSheetY(sheet) + (int) this.trackHeight / 2;

                if (this.isNear(x, y, mouseX, 0, true))
                {
                    sheet.selection.add(j);
                }
            }
        }

        this.pickSelected();
    }

    @Override
    public void selectInArea(Area area)
    {
        List<UIKeyframeSheet> sheets = this.getInteractiveSheets();

        for (int i = 0; i < sheets.size(); i++)
        {
            UIKeyframeSheet sheet = sheets.get(i);
            List keyframes = sheet.channel.getKeyframes();

            for (int j = 0; j < keyframes.size(); j++)
            {
                Keyframe keyframe = (Keyframe) keyframes.get(j);
                int x = this.keyframes.toGraphX(keyframe.getTick());
                int y = this.getDopeSheetY(sheet) + (int) this.trackHeight / 2;

                if (area.isInside(x, y))
                {
                    sheet.selection.add(j);
                }
            }
        }

        /* Summary keyframes participate too: a column square caught in the box selects
         * every keyframe of that group at its tick (the cache holds only laid-out group
         * rows, so this covers exactly the header rows currently on the sheet) */
        for (Map.Entry<UIKeyframeGroup, Integer> entry : this.groupYCache.entrySet())
        {
            UIKeyframeGroup group = entry.getKey();
            int y = this.getDopeSheetY() + entry.getValue() + (int) this.trackHeight / 2;

            for (Float tick : group.getSummaryColumns().keySet())
            {
                if (area.isInside(this.keyframes.toGraphX(tick), y))
                {
                    group.selectColumn(tick);
                }
            }
        }

        this.pickSelected();
    }

    @Override
    public UIKeyframeSheet getSheet(int mouseY)
    {
        int relY = mouseY - this.getDopeSheetY();

        for (Map.Entry<UIKeyframeSheet, Integer> entry : this.sheetYCache.entrySet())
        {
            int y = entry.getValue();

            if (relY >= y && relY < y + this.trackHeight)
            {
                return entry.getKey();
            }
        }

        return null;
    }

    @Override
    public UIKeyframeGroup getGroup(int mouseY)
    {
        int relY = mouseY - this.getDopeSheetY();

        for (Map.Entry<UIKeyframeGroup, Integer> entry : this.groupYCache.entrySet())
        {
            int y = entry.getValue();

            if (relY >= y && relY < y + this.trackHeight)
            {
                return entry.getKey();
            }
        }

        return null;
    }

    public UIKeyframeGroup getHoveredGroup(int mouseY)
    {
        UIKeyframeGroup group = this.getGroup(mouseY);

        if (group != null)
        {
            return group;
        }

        UIKeyframeSheet sheet = this.getSheet(mouseY);

        return sheet == null ? null : this.parents.get(sheet);
    }

    private int getGroupY(UIKeyframeGroup group)
    {
        Integer y = this.groupYCache.get(group);

        return this.getDopeSheetY() + (y == null ? 0 : y);
    }

    private int getEditStripX()
    {
        int scrollbar = this.dopeSheet.hasScrollbar() ? this.dopeSheet.getScrollbarWidth() : 0;

        return this.keyframes.graphArea.ex() - scrollbar - KeyframeEditStrip.WIDTH;
    }

    private UIKeyframeSheet getEditStripSheet(UIContext context)
    {
        Area area = this.keyframes.graphArea;

        if (!area.isInside(context) || !KeyframeEditStrip.isHovered(this, context, this.getEditStripX()))
        {
            return null;
        }

        /* The ruler band up top is a scrub-only zone (see UIKeyframes.isRulerScrubZone) */
        if (context.mouseY < TimelineRulerRenderer.getRulerBottom(area))
        {
            return null;
        }

        UIKeyframeSheet sheet = this.getSheet(context.mouseY);

        return sheet != null && UIKeyframes.canEditSheet(sheet) ? sheet : null;
    }

    @Override
    public Keyframe addKeyframe(int mouseX, int mouseY)
    {
        float tick = (float) this.keyframes.fromGraphX(mouseX);
        UIKeyframeSheet sheet = this.getSheet(mouseY);

        if (!Window.isShiftPressed())
        {
            tick = Math.round(tick);
        }

        return sheet == null ? null : this.addKeyframe(sheet, tick, null);
    }

    @Override
    public Pair<Keyframe, KeyframeType> findKeyframe(int mouseX, int mouseY)
    {
        UIKeyframeGroup group = this.getGroup(mouseY);

        if (group != null)
        {
            int y = this.getGroupY(group) + (int) this.trackHeight / 2;

            for (UIKeyframeSheet sheet : group.getSheets())
            {
                List keyframes = sheet.channel.getKeyframes();

                for (int j = 0; j < keyframes.size(); j++)
                {
                    Keyframe keyframe = (Keyframe) keyframes.get(j);

                    if (this.isNear(this.keyframes.toGraphX(keyframe.getTick()), y, mouseX, mouseY, false))
                    {
                        return new Pair<>(keyframe, KeyframeType.SUMMARY);
                    }
                }
            }

            return null;
        }

        UIKeyframeSheet sheet = this.getSheet(mouseY);

        if (sheet == null)
        {
            return null;
        }

        List keyframes = sheet.channel.getKeyframes();
        for (int j = 0; j < keyframes.size(); j++)
        {
            Keyframe keyframe = (Keyframe) keyframes.get(j);
            int x = this.keyframes.toGraphX(keyframe.getTick());
            int y = this.getDopeSheetY(sheet) + (int) this.trackHeight / 2;

            if (this.isNear(x, y, mouseX, mouseY, false))
            {
                return new Pair<>(keyframe, KeyframeType.REGULAR);
            }
        }

        return null;
    }

    @Override
    public int getKeyframeY(Keyframe keyframe)
    {
        UIKeyframeSheet sheet = this.getSheet(keyframe);

        return (sheet == null ? this.getDopeSheetY() : this.getDopeSheetY(sheet)) + (int) this.trackHeight / 2;
    }

    @Override
    public void onCallback(Keyframe keyframe)
    {
        UIKeyframeSheet sheet = this.getSheet(keyframe);

        if (sheet != null)
        {
            this.lastSheet = sheet;
        }
    }

    @Override
    public void pickKeyframe(Keyframe keyframe)
    {
        this.keyframes.pickKeyframe(keyframe);
    }

    @Override
    public void selectKeyframe(Keyframe keyframe)
    {
        this.clearSelection();

        UIKeyframeSheet sheet = this.getSheet(keyframe);

        if (sheet != null)
        {
            this.reveal(sheet);

            sheet.selection.add(keyframe);
            this.pickKeyframe(keyframe);

            double x = keyframe.getTick();
            Integer sheetY = this.sheetYCache.get(sheet);
            int y = (sheetY == null ? 0 : sheetY) + TOP_MARGIN;

            this.keyframes.getXAxis().shiftIntoMiddle(x);
            this.dopeSheet.scrollTo((int) (y - (this.dopeSheet.area.h - this.trackHeight) / 2));
        }
    }

    @Override
    public void resize()
    {
        this.dopeSheet.clamp();
    }

    /* Input handling */

    @Override
    public boolean mouseClicked(UIContext context)
    {
        if (this.dopeSheet.mouseClicked(context))
        {
            return true;
        }

        if (context.mouseButton == 0 && this.keyframes.graphArea.isInside(context))
        {
            KeyframeSection handle = this.findSectionHandle(context.mouseX, context.mouseY);

            if (handle != null)
            {
                this.stretchingSection = handle;
                this.stretchingRepeats = handle.getRepeats();

                return true;
            }
        }

        if (context.mouseButton == 0)
        {
            UIKeyframeSheet sheet = this.getEditStripSheet(context);

            if (sheet != null)
            {
                this.keyframes.editSheet(sheet);
                UIUtils.playClick();

                return true;
            }
        }

        if (context.mouseButton == 0 && this.keyframes.area.isInside(context))
        {
            if (context.mouseX > this.keyframes.area.x + this.keyframes.getLabelWidth())
            {
                return false;
            }

            int y = this.getDopeSheetY();

            return this.clickElements(context, this.elements, 0, y);
        }

        return false;
    }

    private boolean clickElements(UIContext context, List<UIKeyframeElement> elements, int offset, int y)
    {
        for (UIKeyframeElement element : elements)
        {
            if (element instanceof UIKeyframeGroup group)
            {
                if (context.mouseY >= y && context.mouseY < y + this.trackHeight)
                {
                    group.toggle();

                    if (group.collapsed)
                    {
                        this.clearHiddenSelections(group);
                    }

                    this.updateScrollSize();

                    return true;
                }

                if (!group.collapsed)
                {
                    if (this.clickElements(context, group.children, offset + 10, y + (int) this.trackHeight))
                    {
                        return true;
                    }
                }
            }
            else if (element instanceof UIKeyframeSheet sheet)
            {
                if (!this.isVisible(sheet))
                {
                    continue;
                }

                if (context.mouseY >= y && context.mouseY < y + this.trackHeight)
                {
                    this.selectRow(sheet);

                    return true;
                }
            }

            y += this.getElementHeight(element);
        }

        return false;
    }

    private void selectRow(UIKeyframeSheet sheet)
    {
        boolean ctrl = Window.isCtrlPressed();
        boolean shift = Window.isShiftPressed();

        if (shift && this.selectionAnchor != null && this.isVisible(this.selectionAnchor))
        {
            this.selectRowRange(this.selectionAnchor, sheet);
        }
        else if (ctrl)
        {
            if (sheet.selection.hasAny())
            {
                sheet.selection.clear();
            }
            else
            {
                sheet.selection.all();
            }

            /* The first pick seeds the anchor; later Ctrl clicks keep it, like a UIList's. */
            if (this.selectionAnchor == null || !this.isVisible(this.selectionAnchor))
            {
                this.selectionAnchor = sheet;
            }
        }
        else
        {
            this.clearSelection();
            sheet.selection.all();
            this.selectionAnchor = sheet;
        }

        this.pickSelected();
    }

    /** Additively selects every visible row between the two anchors (inclusive), like a Shift-click range. */
    private void selectRowRange(UIKeyframeSheet from, UIKeyframeSheet to)
    {
        List<UIKeyframeSheet> sheets = this.getInteractiveSheets();
        int a = sheets.indexOf(from);
        int b = sheets.indexOf(to);

        if (a < 0)
        {
            to.selection.all();

            return;
        }

        for (int i = Math.min(a, b); i <= Math.max(a, b); i++)
        {
            sheets.get(i).selection.all();
        }
    }

    @Override
    public void mouseReleased(UIContext context)
    {
        if (this.stretchingSection != null)
        {
            if (this.stretchingSection.getRepeats() != this.stretchingRepeats)
            {
                this.stretchingSection.repeats.set(this.stretchingRepeats, IValueListener.FLAG_UNMERGEABLE);
            }
            this.stretchingSection = null;
        }

        this.dopeSheet.mouseReleased(context);
    }

    @Override
    public void mouseScrolled(UIContext context)
    {
        if (context.mouseWheelHorizontal != 0)
        {
            double offsetX = (25F * BBSSettings.scrollingSensitivityHorizontal.get() * context.mouseWheelHorizontal) / this.keyframes.getXAxis().getZoom();

            this.keyframes.getXAxis().setShift(this.keyframes.getXAxis().getShift() - offsetX);
        }
        else if (Window.isShiftPressed())
        {
            this.dopeSheet.mouseScroll(context);
        }
        else if (Window.isAltPressed() && context.mouseWheel != 0D)
        {
            if (this.getSelected() != null)
            {
                float delta = (float) (context.mouseWheel * 1F);
                this.moveSelectedBy(delta, true);
            }
            else
            {
                this.setTrackHeight(this.trackHeight - context.mouseWheel);
            }
        }
        else if (context.mouseWheel != 0D)
        {
            this.keyframes.getXAxis().zoomAnchor(Scale.getAnchorX(context, this.keyframes.graphArea), Math.copySign(this.keyframes.getXAxis().getZoomFactor(), context.mouseWheel));
        }
    }

    @Override
    public void handleMouse(UIContext context, int lastX, int lastY)
    {
        this.dopeSheet.drag(context);

        if (this.stretchingSection != null)
        {
            float start = this.stretchingSection.getStart();
            float duration = this.stretchingSection.getDuration();
            float tick = (float) this.keyframes.fromGraphX(context.mouseX);
            int repeats = duration <= 0F ? 1 : Math.max(1, Math.round((tick - start) / duration));

            repeats = Math.min(repeats, this.stretchingSection.maxRepeats());
            this.stretchingRepeats = Math.min(KeyframeSection.MAX_REPEATS, repeats);
        }

        if (this.keyframes.isNavigating())
        {
            int mouseX = context.mouseX;
            int mouseY = context.mouseY;
            double offset = (mouseX - lastX) / this.keyframes.getXAxis().getZoom();

            this.keyframes.getXAxis().setShift(this.keyframes.getXAxis().getShift() - offset);
            this.dopeSheet.scrollBy(-(mouseY - lastY));
        }
    }

    @Override
    public void dragKeyframes(UIContext context, Pair<Keyframe, KeyframeType> type, int originalX, int originalY, float originalT, Object originalV)
    {
        float offset = (float) (this.keyframes.fromGraphX(originalX) - originalT);
        float tick = (float) this.keyframes.fromGraphX(context.mouseX) - offset;

        if (!Window.isShiftPressed())
        {
            tick = Math.round(this.keyframes.fromGraphX(context.mouseX) - offset);
        }

        this.moveSelectedBy(tick - type.a.getTick(), false);
        this.keyframes.triggerChange();
    }

    /* Rendering */

    @Override
    public void render(UIContext context)
    {
        this.renderGrid(context);
        this.renderGraph(context);
        this.renderTimelineGrid(context);
        this.renderPreviewHints(context);
    }

    /**
     * Render the ruler's vertical lines over the tracks at full height (opt-in setting).
     */
    private void renderTimelineGrid(UIContext context)
    {
        if (!BBSSettings.editorTimelineGrid.get())
        {
            return;
        }

        Area area = this.keyframes.graphArea;
        int ht = (int) this.keyframes.fromGraphX(area.x);

        TimelineRulerRenderer.renderGrid(
            context,
            area,
            TimelineRulerRenderer.getRulerBottom(area),
            Math.max(ht, 0),
            this.keyframes.getDuration(),
            this.keyframes::toGraphX,
            TimeUtils::formatTime
        );
    }

    /**
     * Render grid that allows easier to see where are specific ticks
     */
    protected void renderGrid(UIContext context)
    {
        Area area = this.keyframes.graphArea;
        int ht = (int) this.keyframes.fromGraphX(area.x);
        int duration = this.keyframes.getDuration();

        TimelineRulerRenderer.render(
            context,
            area,
            Math.max(ht, 0),
            duration,
            this.keyframes::toGraphX,
            TimeUtils::formatTime,
            this.keyframes::renderRuler
        );

    }

    private void renderPreviewHints(UIContext context)
    {
        Area area = this.keyframes.graphArea;

        if (!area.isInside(context))
        {
            return;
        }

        if (this.keyframes.isStacking())
        {
            List<UIKeyframeSheet> sheets = new ArrayList<>();
            float currentTick = (float) this.keyframes.fromGraphX(context.mouseX);

            for (UIKeyframeSheet sheet : this.getInteractiveSheets())
            {
                if (sheet.selection.hasAny())
                {
                    sheets.add(sheet);
                }
            }

            for (UIKeyframeSheet current : sheets)
            {
                List<Keyframe> selected = current.selection.getSelected();
                float mmin = Integer.MAX_VALUE;
                float mmax = Integer.MIN_VALUE;

                for (Keyframe keyframe : selected)
                {
                    mmin = Math.min(keyframe.getTick(), mmin);
                    mmax = Math.max(keyframe.getTick(), mmax);
                }

                float length = mmax - mmin + this.keyframes.getStackOffset();
                int times = (int) Math.max(1, Math.ceil((currentTick - mmax) / length));
                float x = 0;

                for (int i = 0; i < times; i++)
                {
                    for (Keyframe keyframe : selected)
                    {
                        float tick = mmax + this.keyframes.getStackOffset() + (keyframe.getTick() - mmin) + x;

                        this.renderPreviewKeyframe(context, current, tick, Colors.YELLOW);
                    }

                    x += length;
                }
            }
        }
        else if (Window.isCtrlPressed() && Window.isAltPressed())
        {
            if (context.mouseY >= TimelineRulerRenderer.getRulerBottom(area))
            {
                this.renderColumnPreview(context);
            }
        }
        else if (Window.isCtrlPressed())
        {
            UIKeyframeSheet sheet = this.getSheet(context.mouseY);

            if (sheet != null)
            {
                float tick = (float) this.keyframes.fromGraphX(context.mouseX);

                if (!Window.isShiftPressed())
                {
                    tick = Math.round(tick);
                }

                this.renderPreviewKeyframe(context, sheet, tick, Colors.WHITE);
            }
        }
        else if (Window.isAltPressed() && !Window.isShiftPressed())
        {
            List<UIKeyframeSheet> sheets = new ArrayList<>();

            for (UIKeyframeSheet sheet : this.getInteractiveSheets())
            {
                if (sheet.selection.hasAny())
                {
                    sheets.add(sheet);
                }
            }

            if (sheets.size() == 1)
            {
                UIKeyframeSheet current = sheets.get(0);
                UIKeyframeSheet hovered = this.getSheet(context.mouseY);

                if (hovered == null || current.channel.getFactory() != hovered.channel.getFactory())
                {
                    return;
                }

                List<Keyframe> selected = current.selection.getSelected();

                for (int i = 0; i < selected.size(); i++)
                {
                    Keyframe first = selected.get(0);
                    Keyframe keyframe = selected.get(i);

                    this.renderPreviewKeyframe(context, hovered, Math.round(this.keyframes.fromGraphX(context.mouseX)) + (keyframe.getTick() - first.getTick()), Colors.YELLOW);
                }
            }
            else
            {
                float min = Float.MAX_VALUE;

                for (UIKeyframeSheet sheet : sheets)
                {
                    List<Keyframe> selected = sheet.selection.getSelected();

                    for (Keyframe keyframe : selected)
                    {
                        min = Math.min(min, keyframe.getTick());
                    }
                }

                for (UIKeyframeSheet sheet : sheets)
                {
                    List<Keyframe> selected = sheet.selection.getSelected();

                    for (int i = 0; i < selected.size(); i++)
                    {
                        Keyframe keyframe = selected.get(i);

                        this.renderPreviewKeyframe(context, sheet, Math.round(this.keyframes.fromGraphX(context.mouseX)) + (keyframe.getTick() - min), Colors.YELLOW);
                    }
                }
            }
        }
    }

    private void renderColumnPreview(UIContext context)
    {
        float tick = (float) this.keyframes.fromGraphX(context.mouseX);

        if (!Window.isShiftPressed())
        {
            tick = Math.round(tick);
        }

        UIKeyframeGroup group = this.getHoveredGroup(context.mouseY);

        if (group != null)
        {
            this.renderPreviewKeyframeAt(context, this.getGroupY(group) + (int) this.trackHeight / 2, tick, Colors.WHITE);

            if (!group.collapsed)
            {
                for (UIKeyframeSheet sheet : group.getSheets())
                {
                    if (this.isVisible(sheet))
                    {
                        this.renderPreviewKeyframe(context, sheet, tick, Colors.WHITE);
                    }
                }
            }

            return;
        }

        List<UIKeyframeSheet> sheets = this.getInteractiveSheets();

        if (sheets.isEmpty())
        {
            return;
        }

        for (UIKeyframeSheet sheet : sheets)
        {
            this.renderPreviewKeyframe(context, sheet, tick, Colors.WHITE);
        }
    }

    private void renderPreviewKeyframe(UIContext context, UIKeyframeSheet sheet, double tick, int color)
    {
        this.renderPreviewKeyframeAt(context, this.getDopeSheetY(sheet) + (int) this.trackHeight / 2, tick, color);
    }

    private void renderPreviewKeyframeAt(UIContext context, int y, double tick, int color)
    {
        int x = this.keyframes.toGraphX(tick);
        float a = (float) Math.sin(context.getTickTransition() / 2D) * 0.1F + 0.5F;
        int r = 4;

        context.batcher.box(x - r, y - r, x + r, y + r, Colors.setA(color, a));
    }

    /**
     * Render the graph
     */
    @SuppressWarnings({"rawtypes", "IntegerDivisionInFloatingPointContext"})
    protected void renderGraph(UIContext context)
    {
        if (this.elements.isEmpty())
        {
            return;
        }

        this.updateScrollSize();

        Area area = this.keyframes.graphArea;
        int rulerBottom = TimelineRulerRenderer.getRulerBottom(area);
        BufferBuilder builder = Tesselator.getInstance().getBuilder();
        Matrix4f matrix = context.batcher.getMatrix();

        context.batcher.clip(area.x, rulerBottom, area.w, area.ey() - rulerBottom, context);
        this.renderElements(context, builder, matrix, area, this.elements, 0, this.getDopeSheetY());
        this.renderOutOfRangeShading(context, builder, matrix, area);
        context.batcher.unclip(context);
    }

    private void renderOutOfRangeShading(UIContext context, BufferBuilder builder, Matrix4f matrix, Area area)
    {
        int timelineBottom = TimelineRulerRenderer.getTimelineBottom(area);
        int contentY = Math.min(area.ey(), timelineBottom + 1);

        if (contentY >= area.ey())
        {
            return;
        }

        int startX = this.keyframes.toGraphX(0);
        if (startX > area.x)
        {
            int leftEx = Math.min(startX, area.ex());

            context.batcher.box(area.x, contentY, leftEx, area.ey(), BBSColors.color(BBSColors.a25(), Colors.A75));
        }
        int duration = this.keyframes.getDuration();

        if (duration > 0)
        {
            int endX = this.keyframes.toGraphX(duration);

            if (endX < area.ex())
            {
                int rightX = Math.max(endX, area.x);

                context.batcher.box(rightX, contentY, area.ex(), area.ey(), BBSColors.color(BBSColors.a25(), Colors.A75));
            }
        }
    }

    private void renderLabels(UIContext context, BufferBuilder builder, Matrix4f matrix, List<UIKeyframeElement> elements, int offset, int y)
    {
        Area area = this.keyframes.area;
        int w = this.keyframes.getLabelWidth();

        context.batcher.clip(area.x, area.y, w, area.h, context);
        this.renderLabelElements(context, builder, matrix, area, elements, offset, y, w);
        context.batcher.unclip(context);
    }

    private int renderLabelElements(UIContext context, BufferBuilder builder, Matrix4f matrix, Area area, List<UIKeyframeElement> elements, int offset, int y, int w)
    {
        for (UIKeyframeElement element : elements)
        {
            if (y > area.ey())
            {
                break;
            }

            if (element instanceof UIKeyframeSheet sheet)
            {
                if (this.isVisible(sheet))
                {
                    this.renderSheetLabel(context, builder, matrix, area, sheet, offset, y, w);
                }
            }
            else if (element instanceof UIKeyframeGroup group)
            {
                this.renderGroupLabel(context, builder, matrix, area, group, offset, y, w);
            }

            /* The element's own row; an expanded group's children follow in the recursion */
            y += (int) this.trackHeight;

            if (element instanceof UIKeyframeGroup group && !group.collapsed)
            {
                y = this.renderLabelElements(context, builder, matrix, area, group.children, offset + 10, y, w);
            }
        }

        return y;
    }

    private void renderGroupLabel(UIContext context, BufferBuilder builder, Matrix4f matrix, Area area, UIKeyframeGroup group, int offset, int y, int w)
    {
        if (y + this.trackHeight < area.y || y > area.ey())
        {
            return;
        }

        /* Hover: whole row (label + track area) */
        boolean hover = area.isInside(context) && context.mouseY >= y && context.mouseY < y + this.trackHeight;
        int my = y + (int) this.trackHeight / 2;
        int lx = area.x;

        if (hover)
        {
            context.batcher.gradientHBox(lx, y, lx + w, y + (int) this.trackHeight, Colors.setA(group.color, 0.2F), Colors.setA(group.color, 0.04F));
        }

        context.batcher.box(lx, y, lx + 3, y + (int) this.trackHeight, group.color | Colors.A100);

        int arrowX = lx + w - LABEL_RIGHT_PAD - LABEL_ICON_SIZE;
        FontRenderer font = context.batcher.getFont();
        int textColor = hover ? Colors.WHITE : Colors.setA(Colors.WHITE, 0.75F);
        int textX = lx + LABEL_TEXT_LEFT + offset;
        String label = font.limitToWidth(group.title.get(), Math.max(0, arrowX - LABEL_TEXT_ICON_GAP - textX));

        context.batcher.textShadow(label, textX, my - font.getHeight() / 2, textColor);
        context.batcher.icon(group.collapsed ? Icons.ARROW_SMALL : Icons.ARROW_SMALL_DOWN, arrowX, my - 8);
    }

    private void renderSheetLabel(UIContext context, BufferBuilder builder, Matrix4f matrix, Area area, UIKeyframeSheet sheet, int offset, int y, int w)
    {
        if (y + this.trackHeight < area.y || y > area.ey())
        {
            return;
        }

        /* Hover: whole row (label + track area) */
        boolean hover = area.isInside(context) && context.mouseY >= y && context.mouseY < y + this.trackHeight;
        boolean highlighted = this.keyframes.isHighlighted(sheet);
        int my = y + (int) this.trackHeight / 2;
        int lx = area.x;

        /* Alternating row shade so the stacked track headers read as a list; group titles keep their
         * plain background so they stand out as section breaks. */
        context.batcher.box(lx, y, lx + w, y + (int) this.trackHeight, this.getSheetRow(sheet) % 2 == 0 ? Colors.A25 : Colors.A12);

        /* Editing highlight: the track the property panels are pointed at right now */
        if (highlighted)
        {
            context.batcher.gradientHBox(lx, y, lx + w, y + (int) this.trackHeight, BBSColors.accentOverlay(Colors.A50), BBSColors.accentOverlay(Colors.A12));
        }

        if (hover)
        {
            context.batcher.gradientHBox(lx, y, lx + w, y + (int) this.trackHeight, Colors.setA(sheet.color, 0.2F), Colors.setA(sheet.color, 0.04F));
        }

        context.batcher.box(lx, y, lx + 2, y + (int) this.trackHeight, sheet.color | Colors.A100);

        Icon icon = sheet.getIcon();
        boolean hasIcon = icon != null && this.trackHeight >= 12D;

        int iconX = lx + w - LABEL_RIGHT_PAD - LABEL_ICON_SIZE;
        FontRenderer font = context.batcher.getFont();
        int textColor = hover || highlighted ? Colors.WHITE : Colors.setA(Colors.WHITE, 0.75F);
        int textX = lx + LABEL_TEXT_LEFT + offset + this.getSheetIndent(sheet);
        int textRight = hasIcon ? iconX - LABEL_TEXT_ICON_GAP : lx + w - LABEL_RIGHT_PAD;
        String title = font.limitToWidth(sheet.title.get(), Math.max(0, textRight - textX));

        context.batcher.textShadow(title, textX, my - font.getHeight() / 2, textColor);

        if (hasIcon)
        {
            context.batcher.icon(icon, iconX, my - icon.h / 2);
        }
    }

    private int renderElements(UIContext context, BufferBuilder builder, Matrix4f matrix, Area area, List<UIKeyframeElement> elements, int offset, int y)
    {
        for (UIKeyframeElement element : elements)
        {
            if (y > area.ey())
            {
                break;
            }

            if (element instanceof UIKeyframeSheet sheet)
            {
                if (this.isVisible(sheet))
                {
                    this.renderSheet(context, builder, matrix, area, sheet, offset, y);
                }
            }
            else if (element instanceof UIKeyframeGroup group)
            {
                this.renderGroup(context, builder, matrix, area, group, offset, y);
            }

            /* The element's own row; an expanded group's children follow in the recursion */
            y += (int) this.trackHeight;

            if (element instanceof UIKeyframeGroup group && !group.collapsed)
            {
                y = this.renderElements(context, builder, matrix, area, group.children, offset + 10, y);
            }
        }

        return y;
    }

    private int getTrackGap()
    {
        return 0;
    }

    private int getTrackBodyY(int y)
    {
        return y + this.getTrackGap();
    }

    private int getTrackBodyHeight()
    {
        int gap = this.getTrackGap();

        return Math.max(2, (int) this.trackHeight - gap * 2);
    }

    private void renderGroup(UIContext context, BufferBuilder builder, Matrix4f matrix, Area area, UIKeyframeGroup group, int offset, int y)
    {
        if (y + this.trackHeight < area.y || y > area.ey())
        {
            return;
        }

        boolean hover = area.isInside(context) && context.mouseY >= y && context.mouseY < y + this.trackHeight;
        int by = this.getTrackBodyY(y);
        int bh = this.getTrackBodyHeight();
        /* Zebra parity must be content-relative (matching getSheetRow for sheets), not screen-relative:
         * with the old timeline-bottom origin, scrolling shifted y and flipped the group's shading. */
        int row = Math.max(0, (y - this.getDopeSheetY()) / Math.max(1, (int) this.trackHeight));
        int surface = row % 2 == 0 ? BBSColors.a25() : BBSColors.a50();

        context.batcher.box(area.x, by, area.ex(), by + bh, surface);

        if (hover)
        {
            context.batcher.box(area.x, by, area.ex(), by + bh, BBSColors.color(BBSColors.a75(), Colors.A25));
        }

        builder = context.batcher.beginColorBatch(PrimitiveTopology.QUADS);
        this.renderSummary(context, builder, matrix, area, group, y);
        context.batcher.flushColorBatch(builder);
    }

    private void renderSummary(UIContext context, BufferBuilder builder, Matrix4f matrix, Area area, UIKeyframeGroup group, int y)
    {
        if (y + this.trackHeight < area.y || y > area.ey())
        {
            return;
        }

        Map<Float, Boolean> columns = group.getSummaryColumns();

        if (columns.isEmpty())
        {
            return;
        }

        int my = y + (int) this.trackHeight / 2;
        IKeyframeShapeRenderer shape = KeyframeShapeRenderers.SHAPES.get(KeyframeShape.SQUARE);
        int xMin = area.x - IUIKeyframeGraph.CULL_PAD;
        int xMax = area.ex() + IUIKeyframeGraph.CULL_PAD;

        for (Map.Entry<Float, Boolean> column : columns.entrySet())
        {
            int x = this.keyframes.toGraphX(column.getKey());

            if (x < xMin || x > xMax)
            {
                continue;
            }

            boolean selected = column.getValue();
            boolean hover = this.isNear(x, my, context.mouseX, context.mouseY, false);
            boolean toRemove = Window.isCtrlPressed() && !Window.isAltPressed() && hover;

            /* Preview box selection: light up while the marquee passes over the square */
            if (this.keyframes.isSelecting())
            {
                hover = hover || this.keyframes.getGrabbingArea(context).isInside(x, my);
            }

            int c = (selected || hover ? Colors.WHITE : group.color) | Colors.A100;

            if (toRemove)
            {
                c = Colors.RED | Colors.A100;
            }

            shape.renderKeyframe(context, builder, matrix, x, my, toRemove ? 4 : 3, c);
            shape.renderKeyframe(context, builder, matrix, x, my, 2, (selected ? Colors.ACTIVE : 0) | Colors.A100);
        }
    }

    private void renderSheet(UIContext context, BufferBuilder builder, Matrix4f matrix, Area area, UIKeyframeSheet sheet, int offset, int y)
    {
        if (!this.isVisible(sheet))
        {
            return;
        }

        if (y + this.trackHeight < area.y || y > area.ey())
        {
            return;
        }

        List keyframes = sheet.channel.getKeyframes();

        boolean hover = area.isInside(context) && context.mouseY >= y && context.mouseY < y + this.trackHeight;
        int my = y + (int) this.trackHeight / 2;
        int by = this.getTrackBodyY(y);
        int bh = this.getTrackBodyHeight();
        int row = this.getSheetRow(sheet);
        int trackWidth = BBSSettings.editorTrackWidth.get();

        int surface = row % 2 == 0 ? BBSColors.a25() : BBSColors.a50();

        context.batcher.box(area.x, by, area.ex(), by + bh, surface);

        /* Editing highlight: a soft accent wash over the lane whose track the
         * property panels are pointed at (the label cell carries the stronger tint) */
        if (this.keyframes.isHighlighted(sheet))
        {
            context.batcher.box(area.x, by, area.ex(), by + bh, BBSColors.accentOverlay(Colors.A12));
        }

        if (hover)
        {
            context.batcher.box(area.x, by, area.ex(), by + bh, BBSColors.color(BBSColors.a75(), Colors.A25));
        }

        this.renderSection(context, area, sheet, by, bh);

        builder = context.batcher.beginColorBatch(PrimitiveTopology.QUADS);

        float minTick = (float) this.keyframes.fromGraphX(area.x - IUIKeyframeGraph.CULL_PAD);
        float maxTick = (float) this.keyframes.fromGraphX(area.ex() + IUIKeyframeGraph.CULL_PAD);

        /* Ghost keyframes from other animation layers (onion skin): dimmed and
         * drawn under the primary keyframes. They live only in sheet.ghosts, never
         * in sheet.channel, so hit-testing and selection ignore them. */
        if (!sheet.ghosts.isEmpty())
        {
            int ghostColor = Colors.setA(Colors.mulRGB(sheet.color, 0.5F), 0.4F);

            for (KeyframeChannel ghost : sheet.ghosts)
            {
                List ghostKeys = ghost.getKeyframes();
                int ghostFirst = IUIKeyframeGraph.firstVisibleKeyframe(ghostKeys, minTick);
                int ghostLast = IUIKeyframeGraph.lastVisibleKeyframe(ghostKeys, maxTick);

                for (int i = ghostFirst; i <= ghostLast; i++)
                {
                    Keyframe frame = (Keyframe) ghostKeys.get(i);

                    renderShape(frame, context, builder, matrix, this.keyframes.toGraphX(frame.getTick()), my, 2, ghostColor);
                }
            }
        }

        int first = IUIKeyframeGraph.firstVisibleKeyframe(keyframes, minTick);
        int last = IUIKeyframeGraph.lastVisibleKeyframe(keyframes, maxTick);

        /* Render bars indicating same values */
        for (int j = first + 1; j <= last; j++)
        {
            Keyframe previous = (Keyframe) keyframes.get(j - 1);
            Keyframe frame = (Keyframe) keyframes.get(j);
            int c = Colors.setA(sheet.color, TRACK_BAR_ALPHA);
            int xx = this.keyframes.toGraphX(previous.getTick());
            int xxx = this.keyframes.toGraphX(frame.getTick());

            if (previous.getFactory().compare(previous.getValue(), frame.getValue()))
            {
                int w = trackWidth + 2;

                context.batcher.fillRect(builder, matrix, xx, my - w / 2, this.keyframes.toGraphX(frame.getTick()) - xx, w, c, c, c, c);
            }

            if (Math.abs(xxx - xx) < 5)
            {
                c = Colors.setA(sheet.color, 0.5F);

                context.batcher.fillRect(builder, matrix, xx - 2, my + trackWidth / 2 + 4, xxx - xx + 4, 2, c, c, c, c);
            }
        }

        this.renderKeyframeHandles(context, builder, matrix, keyframes, sheet, my, true);
        this.renderSectionLoopGhosts(context, builder, matrix, sheet, my);

        context.batcher.flushColorBatch(builder);
    }

    private void renderSheetKeyframeShapes(UIContext context, BufferBuilder builder, Matrix4f matrix, Area area, UIKeyframeSheet sheet, int y)
    {
        if (!this.isVisible(sheet))
        {
            return;
        }

        if (y + this.trackHeight < area.y || y > area.ey())
        {
            return;
        }

        List keyframes = sheet.channel.getKeyframes();
        int my = y + (int) this.trackHeight / 2;
        this.renderKeyframeHandles(context, builder, matrix, keyframes, sheet, my, false);
    }

    /**
     * Draw a sheet's keyframe points: the outer point pass (with optional duration markers) followed
     * by the inner background pass. Shared by the in-track render ({@code durationMarkers=true}) and
     * the topmost overlay pass ({@code durationMarkers=false}).
     */
    private void renderKeyframeHandles(UIContext context, BufferBuilder builder, Matrix4f matrix, List keyframes, UIKeyframeSheet sheet, int my, boolean durationMarkers)
    {
        Area area = this.keyframes.graphArea;
        float minTick = (float) this.keyframes.fromGraphX(area.x - IUIKeyframeGraph.CULL_PAD);
        float maxTick = (float) this.keyframes.fromGraphX(area.ex() + IUIKeyframeGraph.CULL_PAD);
        int first = IUIKeyframeGraph.firstVisibleKeyframe(keyframes, minTick);
        int last = IUIKeyframeGraph.lastVisibleKeyframe(keyframes, maxTick);

        /* Draw keyframe handles (outer) */
        int forcedIndex = 0;

        for (int j = first; j <= last; j++)
        {
            Keyframe frame = (Keyframe) keyframes.get(j);
            float tick = frame.getTick();
            int x1 = this.keyframes.toGraphX(tick);
            int x2 = this.keyframes.toGraphX(tick + frame.getDuration());

            /* Render custom duration markers */
            if (x1 != x2)
            {
                if (durationMarkers)
                {
                    int y1 = my - 8 + (forcedIndex % 2 == 1 ? -4 : 0);
                    int color = sheet.selection.has(j) ? Colors.WHITE :  Colors.setA(Colors.mulRGB(sheet.color, 0.9F), 0.75F);

                    context.batcher.fillRect(builder, matrix, x1, y1 - 2, 1, 5, color, color, color, color);
                    context.batcher.fillRect(builder, matrix, x2, y1 - 2, 1, 5, color, color, color, color);
                    context.batcher.fillRect(builder, matrix, x1 + 1, y1, x2 - x1, 1, color, color, color, color);
                }

                forcedIndex += 1;
            }

            boolean isPointHover = this.isNear(x1, my, context.mouseX, context.mouseY, Window.isAltPressed() && Window.isShiftPressed());
            boolean toRemove = Window.isCtrlPressed() && !Window.isAltPressed() && isPointHover;

            if (this.keyframes.isSelecting())
            {
                isPointHover = isPointHover || this.keyframes.getGrabbingArea(context).isInside(x1, my);
            }

            int kc = frame.getColor() != null ? frame.getColor().getRGBColor() | Colors.A100 : sheet.color;
            int c = (sheet.selection.has(j) || isPointHover ? Colors.WHITE : kc) | Colors.A100;

            if (toRemove)
            {
                c = Colors.RED | Colors.A100;
            }

            int pointOffset = toRemove ? 4 : 3;

            renderShape(frame, context, builder, matrix, x1, my, pointOffset, c);
        }

        /* Render keyframe handles (inner) */
        for (int j = first; j <= last; j++)
        {
            Keyframe frame = (Keyframe) keyframes.get(j);
            int c = sheet.selection.has(j) ? Colors.ACTIVE : 0;
            int mx = this.keyframes.toGraphX(frame.getTick());
            int mc = c | Colors.A100;
            IKeyframeShapeRenderer shapeResult = renderShape(frame, context, builder, matrix, mx, my, 2, mc);

            shapeResult.renderKeyframeBackground(context, builder, matrix, mx, my, 2, mc);
        }
    }

    private int renderElementsTopmostKeyframes(UIContext context, BufferBuilder builder, Matrix4f matrix, Area area, List<UIKeyframeElement> elements, int y)
    {
        for (UIKeyframeElement element : elements)
        {
            if (y > area.ey())
            {
                break;
            }

            if (element instanceof UIKeyframeSheet sheet)
            {
                this.renderSheetKeyframeShapes(context, builder, matrix, area, sheet, y);
            }
            else if (element instanceof UIKeyframeGroup group)
            {
                this.renderSummary(context, builder, matrix, area, group, y);
            }

            /* The element's own row; an expanded group's children follow in the recursion */
            y += (int) this.trackHeight;

            if (element instanceof UIKeyframeGroup group && !group.collapsed)
            {
                y = this.renderElementsTopmostKeyframes(context, builder, matrix, area, group.children, y);
            }
        }

        return y;
    }

    @Override
    public void renderTopmostKeyframes(UIContext context)
    {
        if (this.elements.isEmpty())
        {
            return;
        }

        Area area = this.keyframes.graphArea;
        int rulerBottom = TimelineRulerRenderer.getRulerBottom(area);
        Matrix4f matrix = context.batcher.getMatrix();

        context.batcher.clippedColorBatch(area.x, rulerBottom, area.w, area.ey() - rulerBottom, context, PrimitiveTopology.QUADS, builder ->
            this.renderElementsTopmostKeyframes(context, builder, matrix, area, this.elements, this.getDopeSheetY()));
    }

    /** Drop selections on sheets a collapse just hid, so nothing stays selected off-screen. */
    private void clearHiddenSelections(UIKeyframeGroup group)
    {
        for (UIKeyframeElement child : group.children)
        {
            if (child instanceof UIKeyframeSheet sheet)
            {
                sheet.selection.clear();
            }
            else if (child instanceof UIKeyframeGroup childGroup)
            {
                this.clearHiddenSelections(childGroup);
            }
        }
    }

    @Override
    public void postRender(UIContext context)
    {
        if (!this.elements.isEmpty())
        {
            BufferBuilder builder = Tesselator.getInstance().getBuilder();
            Matrix4f matrix = context.batcher.getMatrix();

            this.renderLabels(context, builder, matrix, this.elements, 0, this.getDopeSheetY());
        }

        this.renderEditStrip(context);
        this.dopeSheet.renderScrollbar(context.batcher);
    }

    private int sectionRepeats(KeyframeSection section)
    {
        return section == this.stretchingSection ? this.stretchingRepeats : section.getRepeats();
    }

    private KeyframeSection findSectionHandle(int mouseX, int mouseY)
    {
        UIKeyframeSheet sheet = this.getSheet(mouseY);

        if (sheet == null)
        {
            return null;
        }

        for (KeyframeSection section : KeyframeLoop.sectionsForChannel(sheet.channel))
        {
            int x = this.keyframes.toGraphX(section.getOutputEnd(this.sectionRepeats(section)));

            if (Math.abs(mouseX - x) <= 4)
            {
                return section;
            }
        }

        return null;
    }

    private void renderSection(UIContext context, Area area, UIKeyframeSheet sheet, int by, int bh)
    {
        for (KeyframeSection section : KeyframeLoop.sectionsForChannel(sheet.channel))
        {
            this.renderSection(context, area, sheet, by, bh, section);
        }
    }

    private void renderSection(UIContext context, Area area, UIKeyframeSheet sheet, int by, int bh, KeyframeSection section)
    {
        int repeats = this.sectionRepeats(section);
        float start = section.getStart();
        float duration = section.getDuration();
        float outputEnd = section.getOutputEnd(repeats);
        int x1 = Math.max(area.x, this.keyframes.toGraphX(start));
        int xSource = this.keyframes.toGraphX(start + duration);
        int x2 = Math.min(area.ex(), this.keyframes.toGraphX(outputEnd));

        if (x2 <= area.x || x1 >= area.ex())
        {
            return;
        }

        context.batcher.box(x1, by, x2, by + bh, Colors.setA(sheet.color, 0.12F));

        int sourceEx = Math.min(x2, Math.max(x1, xSource));

        if (sourceEx > x1)
        {
            context.batcher.box(x1, by, sourceEx, by + bh, Colors.setA(sheet.color, 0.22F));
        }

        int hx = this.keyframes.toGraphX(outputEnd);

        if (hx >= area.x && hx <= area.ex())
        {
            boolean hover = this.stretchingSection == section
                || (this.keyframes.graphArea.isInside(context)
                    && Math.abs(context.mouseX - hx) <= 4
                    && context.mouseY >= by
                    && context.mouseY < by + bh);

            if (hover)
            {
                context.requestCursor(BBSInput.HRESIZE_CURSOR);
                context.batcher.box(hx - 1, by, hx + 1, by + bh, Colors.WHITE);
            }
            else
            {
                context.batcher.box(hx - 1, by, hx + 1, by + bh, Colors.setA(Colors.WHITE, 0.7F));
            }
        }
    }

    private void renderSectionLoopGhosts(UIContext context, BufferBuilder builder, Matrix4f matrix, UIKeyframeSheet sheet, int my)
    {
        for (KeyframeSection section : KeyframeLoop.sectionsForChannel(sheet.channel))
        {
            this.renderSectionLoopGhosts(context, builder, matrix, sheet, my, section);
        }
    }

    private void renderSectionLoopGhosts(UIContext context, BufferBuilder builder, Matrix4f matrix, UIKeyframeSheet sheet, int my, KeyframeSection section)
    {
        int repeats = this.sectionRepeats(section);

        if (repeats <= 1)
        {
            return;
        }

        float start = section.getStart();
        float duration = section.getDuration();
        List keyframes = sheet.channel.getKeyframes();
        int ghost = Colors.setA(sheet.color, 0.35F);

        for (int i = 1; i < repeats; i++)
        {
            for (int j = 0; j < keyframes.size(); j++)
            {
                Keyframe frame = (Keyframe) keyframes.get(j);
                float tick = frame.getTick();

                if (tick < start || tick > start + duration)
                {
                    continue;
                }

                int x = this.keyframes.toGraphX(tick + i * duration);

                renderShape(frame, context, builder, matrix, x, my, 3, ghost);
            }
        }
    }

    /**
     * The edit strip has no permanent visuals: it shows up only while the mouse
     * rests on it, as a highlight bar with an edit icon over the hovered row,
     * saying that a click there opens that row's curve editor.
     */
    private void renderEditStrip(UIContext context)
    {
        UIKeyframeSheet sheet = this.getEditStripSheet(context);

        if (sheet == null)
        {
            return;
        }

        Area area = this.keyframes.graphArea;
        int rulerBottom = TimelineRulerRenderer.getRulerBottom(area);

        /* The hovered row can run past the content area's edges, so keep the bar inside it */
        context.batcher.clip(area.x, rulerBottom, area.w, area.ey() - rulerBottom, context);
        KeyframeEditStrip.render(context, this.getEditStripX(), this.getDopeSheetY(sheet), (int) this.trackHeight, Icons.EDIT);
        context.batcher.unclip(context);
    }

    /* State recovery */

    @Override
    public void saveState(MapType extra)
    {
        extra.putDouble("track_height", this.trackHeight);
        extra.putDouble("scroll", this.dopeSheet.getScroll());
    }

    @Override
    public void restoreState(MapType extra)
    {
        this.setTrackHeight(extra.getDouble("track_height"));
        this.dopeSheet.setScroll(extra.getDouble("scroll"));
    }
}
