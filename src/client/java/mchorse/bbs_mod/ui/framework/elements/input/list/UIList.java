package mchorse.bbs_mod.ui.framework.elements.input.list;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.Scroll;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.keys.KeyCodes;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.colors.Colors;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Abstract GUI list element
 * 
 * This element allows managing scrolling vertical lists much easier
 */
public abstract class UIList <T> extends UIElement
{
    private static final int ACTION_SIZE = 16;

    /** Padding around the preview inside a grid cell. */
    protected static final int GRID_CELL_PADDING = 4;
    /** Room reserved under the preview for the label line in a grid cell. */
    protected static final int GRID_LABEL_HEIGHT = 12;

    /**
     * List of elements
     */
    protected List<T> list = new ArrayList<>();

    /**
     * List for copying
     */
    private List<T> copy = new ArrayList<>();

    /**
     * Scrolling area
     */
    public Scroll scroll;

    /**
     * Callback which gets invoked when user selects an element
     */
    public Consumer<List<T>> callback;

    /**
     * Selected elements
     */
    public List<Integer> current = new ArrayList<>();

    /**
     * Whether this list supports multi selection
     */
    public boolean multi;

    /**
     * Whether this list supports reordering
     */
    public boolean sorting;

    /**
     * Whether up/down (and Enter) drive the selection via the keyboard; see {@link #navigateByKey}.
     */
    public boolean keyNavigation;

    public int background;

    private String filter = "";
    private List<Pair<T, Integer>> filtered = new ArrayList<>();

    /**
     * Grid view: 0 renders the normal vertical list; a value &gt; 0 renders an icon grid whose cells
     * show a preview of this size (px) with a label underneath. Cell content is drawn by
     * {@link #renderGridCellPart}, so subclasses opt in without reimplementing the grid mechanics.
     */
    protected int gridSize;
    private int gridColumns = 1;
    private int gridCellW = 1;
    private int gridCellH = 1;

    protected int dragging = -1;
    protected long dragTime;

    private final List<Action<T>> actions = new ArrayList<>();
    private final Area actionArea = new Area();

    public UIList(Consumer<List<T>> callback)
    {
        super();

        this.callback = callback;
        this.scroll = new Scroll(this.area, 20);
    }

    /* List element settings */

    public UIList<T> background()
    {
        return this.background(Colors.A50);
    }

    public UIList<T> background(int color)
    {
        this.background = color;

        return this;
    }

    public UIList<T> multi()
    {
        this.multi = true;

        return this;
    }

    public UIList<T> sorting()
    {
        this.sorting = true;

        return this;
    }

    public UIList<T> action(Icon icon, Consumer<T> callback)
    {
        return this.action((element) -> icon, null, callback);
    }

    public UIList<T> action(Function<T, Icon> icon, Consumer<T> callback)
    {
        return this.action(icon, null, callback);
    }

    public UIList<T> action(Icon icon, IKey tooltip, Consumer<T> callback)
    {
        return this.action((element) -> icon, tooltip, callback);
    }

    public UIList<T> action(Function<T, Icon> icon, IKey tooltip, Consumer<T> callback)
    {
        return this.action(icon, tooltip, 0, callback);
    }

    public UIList<T> action(Icon icon, IKey tooltip, int marginRight, Consumer<T> callback)
    {
        return this.action((element) -> icon, tooltip, marginRight, callback);
    }

    public UIList<T> action(Function<T, Icon> icon, IKey tooltip, int marginRight, Consumer<T> callback)
    {
        this.actions.add(new Action<>(icon, tooltip, marginRight, callback));

        return this;
    }

    public UIList<T> keyNavigation()
    {
        this.keyNavigation = true;

        return this;
    }

    public UIList<T> cancelScrolling()
    {
        this.scroll.cancelScrollEdge = true;

        return this;
    }

    /* Filtering elements */

    public void filter(String filter)
    {
        filter = filter.toLowerCase();

        if (this.filter.equals(filter))
        {
            return;
        }

        this.filter = filter;
        this.filtered.clear();

        if (filter.isEmpty())
        {
            this.update();

            return;
        }

        String qwerty = KeyCodes.cyrillicToQwerty(filter);

        for (int i = 0; i < this.list.size(); i ++)
        {
            T element = this.list.get(i);
            String target = this.elementToString(this.getContext(), i, element).toLowerCase();

            if (target.contains(filter) || target.contains(qwerty))
            {
                this.filtered.add(new Pair<>(element, i));
            }
        }

        this.update();
        this.scroll.updateTarget();
    }

    public boolean isFiltering()
    {
        return !this.filter.isEmpty();
    }

    /**
     * Get the element displayed at the given visible row index,
     * taking filtering into account.
     */
    protected T getElementAt(int visibleIndex)
    {
        if (visibleIndex < 0)
        {
            return null;
        }

        if (!this.isFiltering())
        {
            return this.exists(visibleIndex) ? this.list.get(visibleIndex) : null;
        }

        return this.exists(this.filtered, visibleIndex) ? this.filtered.get(visibleIndex).a : null;
    }

    /* Grid view */

    public boolean isGrid()
    {
        return this.gridSize > 0;
    }

    public int getGridSize()
    {
        return this.gridSize;
    }

    /**
     * Switch between the vertical list (0) and an icon grid (preview cell size in px). Recomputes the
     * grid geometry, resizes the scroll to the new content height and keeps the selection in view.
     */
    public void setGridSize(int gridSize)
    {
        gridSize = Math.max(0, gridSize);

        if (gridSize == this.gridSize)
        {
            return;
        }

        this.gridSize = gridSize;

        if (this.isGrid())
        {
            this.recalculateGrid();
        }

        this.update();
        this.scrollCurrentIntoView();
    }

    /** Recompute columns and cell dimensions from the current width (reserving the scrollbar gutter). */
    private void recalculateGrid()
    {
        int available = Math.max(1, this.area.w - this.scroll.getScrollbarWidth());
        int minCell = this.gridSize + GRID_CELL_PADDING * 2;

        this.gridColumns = Math.max(1, available / minCell);
        this.gridCellW = available / this.gridColumns;
        this.gridCellH = this.gridSize + GRID_CELL_PADDING * 2 + GRID_LABEL_HEIGHT;
    }

    /** Visible index of the grid cell under the cursor (mirrors {@link Scroll#getIndex}), or -1. */
    protected int getGridIndexAt(int mouseX, int mouseY)
    {
        if (!this.area.isInside(mouseX, mouseY))
        {
            return -1;
        }

        int col = (mouseX - this.area.x) / this.gridCellW;
        int row = (mouseY - this.area.y + (int) this.scroll.getScroll()) / this.gridCellH;

        if (col < 0 || col >= this.gridColumns || row < 0)
        {
            return -1;
        }

        int visible = row * this.gridColumns + col;
        int count = this.isFiltering() ? this.filtered.size() : this.list.size();

        return visible < count ? visible : -1;
    }

    /**
     * Move the grid selection by ({@code dx}, {@code dy}) cells and scroll it into view. Horizontal
     * steps wrap through the whole sequence; vertical steps wrap within the column (a short last row
     * lacking the target column wraps to the column's top). Respects the active filter.
     */
    public boolean moveGrid(int dx, int dy)
    {
        boolean filtering = this.isFiltering();
        int size = filtering ? this.filtered.size() : this.list.size();

        if (size == 0)
        {
            return true;
        }

        int cols = Math.max(1, this.gridColumns);
        int current = this.visibleIndexOf(this.getIndex());

        if (current < 0)
        {
            current = 0;
        }
        else if (dx != 0)
        {
            current += dx;

            if (current < 0) current = size - 1;
            else if (current >= size) current = 0;
        }
        else if (dy != 0)
        {
            int lastRow = (size - 1) / cols;
            int row = current / cols;
            int col = current % cols;

            row += dy;

            if (row < 0) row = lastRow;
            else if (row > lastRow) row = 0;

            current = row * cols + col;

            if (current >= size)
            {
                /* The (short) last row doesn't reach this column: wrap to the top of the column */
                current = col;
            }
        }

        this.setIndex(filtering ? this.filtered.get(current).b : current);
        this.scroll.scrollIntoView((current / cols) * this.gridCellH, this.gridCellH);

        return true;
    }

    public void scrollCurrentIntoView()
    {
        int visible = this.visibleIndexOf(this.getIndex());

        if (visible < 0)
        {
            return;
        }

        if (this.isGrid())
        {
            this.scroll.scrollIntoView((visible / Math.max(1, this.gridColumns)) * this.gridCellH, this.gridCellH);
        }
        else
        {
            this.scroll.scrollIntoView(visible * this.scroll.scrollItemSize);
        }
    }

    /* Index and current value(s) methods */

    public boolean isSelected()
    {
        return !this.isDeselected();
    }

    public boolean isDeselected()
    {
        if (this.current.isEmpty())
        {
            return true;
        }

        for (Integer index : this.current)
        {
            if (this.exists(index))
            {
                return false;
            }
        }

        return true;
    }

    public List<Integer> getCurrentIndices()
    {
        return this.current;
    }

    public List<T> getCurrent()
    {
        this.copy.clear();

        for (Integer integer : this.current)
        {
            if (this.exists(integer))
            {
                this.copy.add(this.list.get(integer));
            }
        }

        return this.copy;
    }

    public T getCurrentFirst()
    {
        if (!this.current.isEmpty())
        {
            int index = this.current.get(0);

            if (this.exists(index))
            {
                return this.list.get(index);
            }
        }

        return null;
    }

    public int getIndex()
    {
        if (this.current.isEmpty())
        {
            return -1;
        }

        int index = this.current.get(0);

        return this.exists(index) ? index : -1;
    }

    public int getHoveredIndex(UIContext context)
    {
        if (!this.area.isInside(context))
        {
            return -1;
        }

        return (context.mouseY - this.area.y + (int) this.scroll.getScroll()) / this.scroll.scrollItemSize;
    }

    /**
     * Backing list index under the cursor (for context menus). When filtering, maps the visible row to {@link #list}.
     */
    protected int getIndexAtCursor(UIContext context)
    {
        int row = this.getHoveredIndex(context);

        if (row < 0)
        {
            return -1;
        }

        if (this.isFiltering())
        {
            if (row >= this.filtered.size())
            {
                return -1;
            }

            return this.filtered.get(row).b;
        }

        return this.exists(row) ? row : -1;
    }

    public void deselect()
    {
        this.setIndex(-1);
    }

    public void setIndex(int index)
    {
        this.current.clear();
        this.addIndex(index);
    }

    public void addIndex(int index)
    {
        if (this.exists(index) && !this.current.contains(index))
        {
            this.current.add(index);
        }
    }

    public void toggleIndex(int index)
    {
        if (this.exists(index))
        {
            int i = this.current.indexOf(index);

            if (i == -1)
            {
                this.current.add(index);
            }
            else
            {
                this.current.remove(i);
            }
        }
    }

    public void setCurrent(T element)
    {
        this.current.clear();

        int index = this.list.indexOf(element);

        if (this.exists(index))
        {
            this.current.add(index);
        }
    }

    public void setCurrentDirect(T element)
    {
        this.current.clear();

        for (int i = 0; i < this.list.size(); i ++)
        {
            if (this.list.get(i) == element)
            {
                this.current.add(i);

                return;
            }
        }
    }

    public void setCurrent(List<T> elements)
    {
        if (!this.multi && !elements.isEmpty())
        {
            this.setCurrent(elements.get(0));

            return;
        }

        this.current.clear();

        for (T element : elements)
        {
            int index = this.list.indexOf(element);

            if (this.exists(index))
            {
                this.current.add(index);
            }
        }
    }

    public void setCurrentScroll(T element)
    {
        this.setCurrent(element);

        if (!this.current.isEmpty())
        {
            this.scroll.setScroll(this.current.get(0) * this.scroll.scrollItemSize);
        }
    }

    /**
     * Move the selection by {@code factor} VISIBLE rows (respecting the active filter) and scroll it
     * into view; {@code top} jumps to the first/last visible row instead. Wraps around the ends.
     */
    public boolean moveIndex(int factor, boolean top)
    {
        boolean filtering = this.isFiltering();
        int size = filtering ? this.filtered.size() : this.list.size();

        if (size == 0)
        {
            return true;
        }

        int next = this.visibleIndexOf(this.getIndex()) + factor;

        if (next < 0) next = size - 1;
        else if (next >= size) next = 0;

        if (top) next = factor > 0 ? size - 1 : 0;

        this.setIndex(filtering ? this.filtered.get(next).b : next);
        this.scroll.scrollIntoView(next * this.scroll.scrollItemSize);

        return true;
    }

    /** Visible row of the given backing index (identity when unfiltered), or -1 if it isn't shown. */
    private int visibleIndexOf(int index)
    {
        if (index < 0 || !this.isFiltering())
        {
            return index;
        }

        for (int i = 0; i < this.filtered.size(); i++)
        {
            if (this.filtered.get(i).b == index)
            {
                return i;
            }
        }

        return -1;
    }

    public boolean pick(int index)
    {
        if (index < 0 || index >= this.list.size())
        {
            return false;
        }

        this.setIndex(index);

        if (this.callback != null)
        {
            this.callback.accept(this.getCurrent());
        }

        return true;
    }

    public void selectAll()
    {
        if (!this.multi)
        {
            return;
        }

        this.current.clear();

        for (int i = 0; i < this.list.size(); i ++)
        {
            this.current.add(i);
        }
    }

    public List<T> getList()
    {
        return this.list;
    }

    /* Content management */

    public void clear()
    {
        this.filter("");

        this.current.clear();
        this.list.clear();
        this.update();
    }

    public void add(T element)
    {
        this.list.add(element);
        this.update();
    }

    public void add(Collection<T> elements)
    {
        this.list.addAll(elements);
        this.update();
    }

    public void replace(T element)
    {
        int index = this.current.size() == 1 ? this.current.get(0) : -1;

        if (this.exists(index))
        {
            this.list.set(index, element);
        }
    }

    public void setList(List<T> list)
    {
        if (list == null)
        {
            return;
        }

        this.list = list;
        this.update();
    }

    public void remove(T element)
    {
        this.list.remove(element);
        this.update();
    }

    /**
     * Sort elements in this array, the subsclasses should implement
     * the other sorting method in order for it to work
     */
    public final void sort()
    {
        List<T> current = this.getCurrent();

        if (this.sortElements())
        {
            this.current.clear();

            for (T element : current)
            {
                this.current.add(this.list.indexOf(element));
            }
        }
    }

    /**
     * Sort elements
     */
    protected boolean sortElements()
    {
        return false;
    }

    /* Miscellaneous methods */

    public void update()
    {
        int count = this.isFiltering() ? this.filtered.size() : this.list.size();

        if (this.isGrid())
        {
            int rows = (count + this.gridColumns - 1) / Math.max(1, this.gridColumns);

            this.scroll.scrollSize = rows * this.gridCellH;
        }
        else
        {
            this.scroll.setSize(count);
        }

        this.scroll.clamp();
    }

    public boolean exists(int index)
    {
        return this.exists(this.list, index);
    }

    public boolean exists(List list, int index)
    {
        return index >= 0 && index < list.size();
    }

    public boolean isDragging()
    {
        return this.exists(this.dragging) && System.currentTimeMillis() - this.dragTime > 100;
    }

    public int getDraggingIndex()
    {
        return this.dragging;
    }

    @Override
    public void resize()
    {
        super.resize();

        if (this.isGrid())
        {
            this.recalculateGrid();
            this.update();
        }

        this.scroll.clamp();
        this.scroll.updateTarget();
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (this.scroll.mouseClicked(context))
        {
            return true;
        }

        if (this.area.isInside(context) && context.mouseButton == 0)
        {
            Pair<Action<T>, T> action = this.getActionAtCursor(context);

            if (action != null)
            {
                this.dragging = -1;
                UIUtils.playClick();
                action.a.callback.accept(action.b);

                return true;
            }

            int index = this.isGrid()
                ? this.getGridIndexAt(context.mouseX, context.mouseY)
                : this.scroll.getIndex(context.mouseX, context.mouseY);
            boolean filtering = this.isFiltering();

            if (filtering)
            {
                index = this.exists(this.filtered, index) ? this.filtered.get(index).b : -1;
            }

            if (this.exists(index))
            {
                this.applySelectionOnClick(index);

                if (!filtering && this.sorting && this.current.size() == 1)
                {
                    this.dragging = index;
                    this.dragTime = System.currentTimeMillis();
                }

                List<T> current = this.getCurrent();

                if (this.callback != null)
                {
                    this.callback.accept(current);

                    return true;
                }
            }
        }

        return super.subMouseClicked(context);
    }

    @Override
    public boolean subKeyPressed(UIContext context)
    {
        if (this.keyNavigation && this.navigateByKey(context))
        {
            return true;
        }

        return super.subKeyPressed(context);
    }

    protected boolean navigateByKey(UIContext context)
    {
        if (this.navigateArrows(context))
        {
            return true;
        }

        if (context.isPressed(GLFW.GLFW_KEY_ENTER))
        {
            return this.keyNavigateEnter();
        }

        return false;
    }

    /**
     * Arrow-key movement: up/down (and grid left/right) move the selection via {@link #moveSelection},
     * Shift jumping a plain list to its ends. Returns whether an arrow was handled. Public so a
     * container that drives a list from its own {@code subKeyPressed} (e.g. the texture picker) can
     * reuse this key mapping instead of duplicating it.
     */
    public boolean navigateArrows(UIContext context)
    {
        if (context.isHeld(GLFW.GLFW_KEY_UP))
        {
            return this.moveSelection(0, -1, Window.isShiftPressed());
        }
        else if (context.isHeld(GLFW.GLFW_KEY_DOWN))
        {
            return this.moveSelection(0, 1, Window.isShiftPressed());
        }
        else if (this.isGrid() && context.isHeld(GLFW.GLFW_KEY_LEFT))
        {
            return this.moveSelection(-1, 0, false);
        }
        else if (this.isGrid() && context.isHeld(GLFW.GLFW_KEY_RIGHT))
        {
            return this.moveSelection(1, 0, false);
        }

        return false;
    }

    /**
     * Move the selection by ({@code dx}, {@code dy}): grid mode navigates both axes, a plain list only
     * vertically ({@code top} jumps to the ends, horizontal is a no-op). Fires {@link #onSelectionMoved}
     * after a move. Returns whether it counted as a move.
     */
    protected boolean moveSelection(int dx, int dy, boolean top)
    {
        boolean moved;

        if (this.isGrid())
        {
            moved = this.moveGrid(dx, dy);
        }
        else if (dy != 0)
        {
            moved = this.moveIndex(dy, top);
        }
        else
        {
            return false;
        }

        this.onSelectionMoved();

        return moved;
    }

    /**
     * Hook fired after {@link #moveSelection} moves the highlight via the keyboard. Default does
     * nothing; override to react (e.g. auto-preview the highlighted entry).
     */
    protected void onSelectionMoved()
    {}

    /**
     * What Enter does during {@link #keyNavigation()}. Default fires the selection callback on the
     * highlighted element; override for custom behaviour (e.g. stepping into a folder).
     */
    protected boolean keyNavigateEnter()
    {
        return this.pick(this.getIndex());
    }

    /**
     * Updates {@link #current} for a left-click on the given list index. Override in subclasses to change
     * multi-select behaviour (e.g. pose bone list: Shift toggles like Ctrl instead of range-select).
     */
    protected void applySelectionOnClick(int index)
    {
        if (this.multi && Window.isShiftPressed() && this.isSelected())
        {
            int first = this.current.get(0);
            int increment = first > index ? -1 : 1;

            for (int i = first + increment; i != index + increment; i += increment)
            {
                this.addIndex(i);
            }
        }
        else if (this.multi && Window.isCtrlPressed())
        {
            this.toggleIndex(index);
        }
        else
        {
            this.setIndex(index);
        }
    }

    @Override
    public boolean subMouseScrolled(UIContext context)
    {
        return this.scroll.mouseScroll(context);
    }

    protected int getSortingIndex(UIContext context)
    {
        int index = this.isGrid() ? this.getGridIndexAt(context.mouseX, context.mouseY) : this.scroll.getIndex(context.mouseX, context.mouseY);

        return index == -2 ? this.list.size() - 1 : index;
    }

    @Override
    public boolean subMouseReleased(UIContext context)
    {
        if (this.sorting && !this.isFiltering())
        {
            if (this.isDragging())
            {
                int index = this.getSortingIndex(context);

                if (index != this.dragging && this.exists(index))
                {
                    this.handleSwap(this.dragging, index);
                }
            }

            this.dragging = -1;
        }

        this.scroll.mouseReleased(context);

        return super.subMouseReleased(context);
    }

    protected void handleSwap(int from, int to)
    {
        T value = this.list.remove(this.dragging);

        this.list.add(to, value);
        this.setIndex(to);
    }

    @Override
    public void render(UIContext context)
    {
        this.scroll.drag(context);

        if (Colors.getA(this.background) > 0)
        {
            this.area.render(context.batcher, this.getAccent().wash(this.background));
        }

        context.batcher.clip(this.area, context);
        this.renderList(context);
        this.renderSortingHighlight(context);
        this.scroll.renderScrollbar(context.batcher);
        context.batcher.unclip(context);

        this.renderAccentBorder(context);
        this.renderLockedArea(context);

        super.render(context);

        if (this.isEnabled() && !this.isDragging())
        {
            Pair<Action<T>, T> action = this.getActionAtCursor(context);

            if (action != null)
            {
                context.requestCursor(GLFW.GLFW_HAND_CURSOR);

                if (action.a.tooltipElement.tooltip != null)
                {
                    action.a.tooltipElement.area.copy(this.actionArea);
                    context.tooltip.set(context, action.a.tooltipElement);
                }
            }
        }

        if (this.exists(this.dragging) && this.isDragging())
        {
            this.renderListElement(context, this.list.get(this.dragging), this.dragging, context.mouseX + 6, context.mouseY - this.scroll.scrollItemSize / 2, true, true);
        }
    }

    protected void renderSortingHighlight(UIContext context)
    {
        if (!this.sorting || this.isFiltering() || !this.isDragging() || !this.area.isInside(context))
        {
            return;
        }

        int index = this.getSortingIndex(context);

        if (!this.exists(index) || index == this.dragging)
        {
            return;
        }

        int color = Colors.A100 | BBSSettings.primaryColor.get();
        int scroll = (int) this.scroll.getScroll();
        int right = this.area.ex() - (this.scroll.scrollbar && this.scroll.hasScrollbar() ? this.scroll.getScrollbarWidth() : 0);
        int offset = index > this.dragging ? 1 : 0;

        if (this.isGrid())
        {
            int x = Math.min(this.area.x + (index % this.gridColumns + offset) * this.gridCellW, right - 2);
            int y = this.area.y + index / this.gridColumns * this.gridCellH - scroll;

            context.batcher.box(x, y, x + 2, y + this.gridCellH, color);
        }
        else
        {
            int y = this.area.y + (index + offset) * this.scroll.scrollItemSize - scroll;

            if (y >= this.area.y && y <= this.area.ey())
            {
                y = Math.min(y, this.area.ey() - 2);

                context.batcher.box(this.area.x, y, right, y + 2, color);
            }
        }
    }

    public void renderList(UIContext context)
    {
        if (this.isGrid())
        {
            this.renderGrid(context);

            return;
        }

        int i = 0;

        if (this.isFiltering())
        {
            for (Pair<T, Integer> element : this.filtered)
            {
                i = this.renderElement(context, element.a, i, element.b, false);

                if (i == -1)
                {
                    break;
                }
            }
        }
        else
        {
            for (T element : this.list)
            {
                i = this.renderElement(context, element, i, i, false);

                if (i == -1)
                {
                    break;
                }
            }
        }
    }

    public int renderElement(UIContext context, T element, int i, int index, boolean postDraw)
    {
        int mouseX = context.mouseX;
        int mouseY = context.mouseY;
        int s = this.scroll.scrollItemSize;

        int xSide = this.area.w;
        int ySide = this.scroll.scrollItemSize;

        int x = this.area.x;
        int y = this.area.y + i * s - (int) this.scroll.getScroll();

        int low = this.area.y;
        int high =this.area.ey();

        if (y + s < low || (!this.isFiltering() && this.isDragging() && this.dragging == i))
        {
            return i + 1;
        }

        if (y >= high)
        {
            return -1;
        }

        boolean hover = mouseX >= x && mouseY >= y && mouseX < x + xSide && mouseY < y + ySide;
        boolean selected = this.current.contains(index);

        if (postDraw)
        {
            this.renderPostListElement(context, element, index, x, y, hover, selected);
        }
        else
        {
            this.renderListElement(context, element, index, x, y, hover, selected);
        }

        return i + 1;
    }

    /**
     * Draw second pass of individual list element
     */
    public void renderPostListElement(UIContext context, T element, int i, int x, int y, boolean hover, boolean selected)
    {}

    /**
     * Draw individual element (with selection)
     */
    public void renderListElement(UIContext context, T element, int i, int x, int y, boolean hover, boolean selected)
    {
        this.renderElementBackground(context, x, y, this.area.w, this.scroll.scrollItemSize, hover, selected);

        if (this.actions.isEmpty())
        {
            this.renderElementPart(context, element, i, x, y, hover, selected);
        }
        else
        {
            int width = this.getRowWidth();
            Area content = new Area(x, y, Math.max(0, width - this.getActionsWidth(element)), this.scroll.scrollItemSize);

            context.batcher.clip(content, context);
            this.renderElementPart(context, element, i, x, y, hover, selected);
            context.batcher.unclip(context);
            this.renderActions(context, element, x, y, width, this.scroll.scrollItemSize);
        }
    }

    protected void renderElementBackground(UIContext context, int x, int y, int w, int h, boolean hover, boolean selected)
    {
        if (selected)
        {
            context.batcher.box(x, y, x + w, y + h, Colors.A50 | BBSSettings.primaryColor.get());
        }
        else if (hover)
        {
            context.batcher.box(x, y, x + w, y + h, Colors.A12 | BBSSettings.primaryColor.get());
        }
    }

    /**
     * Draw only the main part (without selection or any hover elements)
     */
    protected void renderElementPart(UIContext context, T element, int i, int x, int y, boolean hover, boolean selected)
    {
        String label = this.elementToString(context, i, element);

        if (!this.actions.isEmpty())
        {
            label = context.batcher.getFont().limitToWidth(label, this.getElementTextWidth(element));
        }

        context.batcher.textShadow(label, x + 4, y + (this.scroll.scrollItemSize - context.batcher.getFont().getHeight()) / 2, hover ? Colors.HIGHLIGHT : Colors.WHITE);
    }

    /* Grid rendering */

    private void renderGrid(UIContext context)
    {
        int count = this.isFiltering() ? this.filtered.size() : this.list.size();
        int scroll = (int) this.scroll.getScroll();
        int start = Math.max(0, scroll / this.gridCellH) * this.gridColumns;

        for (int visible = start; visible < count; visible++)
        {
            int row = visible / this.gridColumns;
            int col = visible % this.gridColumns;
            int x = this.area.x + col * this.gridCellW;
            int y = this.area.y + row * this.gridCellH - scroll;

            if (y >= this.area.ey())
            {
                break;
            }

            T element;
            int index;

            if (this.isFiltering())
            {
                Pair<T, Integer> pair = this.filtered.get(visible);
                element = pair.a;
                index = pair.b;
            }
            else
            {
                element = this.list.get(visible);
                index = visible;
            }

            boolean hover = this.area.isInside(context)
                && context.mouseX >= x && context.mouseX < x + this.gridCellW
                && context.mouseY >= y && context.mouseY < y + this.gridCellH;
            boolean selected = this.current.contains(index);

            this.renderGridCell(context, element, index, x, y, this.gridCellW, this.gridCellH, hover, selected);
        }
    }

    /**
     * Draw a grid cell with its selection highlight (covering the whole cell, like the list rows),
     * then delegate the content to {@link #renderGridCellPart}.
     */
    public void renderGridCell(UIContext context, T element, int i, int x, int y, int w, int h, boolean hover, boolean selected)
    {
        if (selected || hover)
        {
            context.batcher.box(x, y, x + w, y + h, (selected ? Colors.A50 : Colors.A12) | BBSSettings.primaryColor.get());
        }

        if (this.actions.isEmpty())
        {
            this.renderGridCellPart(context, element, i, x, y, w, h, hover, selected);
        }
        else
        {
            int width = Math.max(0, w - this.getActionsWidth(element));
            Area content = new Area(x, y, width, h);

            context.batcher.clip(content, context);
            this.renderGridCellPart(context, element, i, x, y, width, h, hover, selected);
            context.batcher.unclip(context);
            this.renderActions(context, element, x, y, w, h);
        }
    }

    private int getRowWidth()
    {
        return this.area.w - (this.scroll.scrollbar && this.scroll.hasScrollbar() && !this.scroll.opposite ? this.scroll.getScrollbarWidth() : 0);
    }

    protected int getElementTextWidth(T element)
    {
        return Math.max(0, this.getRowWidth() - this.getActionsWidth(element) - 8);
    }

    private int getActionsWidth(T element)
    {
        int width = 0;

        for (Action<T> action : this.actions)
        {
            if (action.icon.apply(element) != null)
            {
                width += ACTION_SIZE + action.marginRight;
            }
        }

        return width;
    }

    private Pair<Action<T>, T> getActionAtCursor(UIContext context)
    {
        if (this.actions.isEmpty() || !this.area.isInside(context))
        {
            return null;
        }

        int visible = this.isGrid() ? this.getGridIndexAt(context.mouseX, context.mouseY) : this.getHoveredIndex(context);
        T element = this.getElementAt(visible);

        if (element == null)
        {
            return null;
        }

        int x = this.area.x + (this.isGrid() ? visible % this.gridColumns * this.gridCellW : 0);
        int h = this.isGrid() ? this.gridCellH : this.scroll.scrollItemSize;
        int y = this.area.y + (this.isGrid() ? visible / this.gridColumns : visible) * h - (int) this.scroll.getScroll();
        int width = this.isGrid() ? this.gridCellW : this.getRowWidth();
        int left = x + width - this.getActionsWidth(element);

        if (context.mouseX < Math.max(x, left) || context.mouseX >= x + width)
        {
            return null;
        }

        for (Action<T> action : this.actions)
        {
            if (action.icon.apply(element) == null)
            {
                continue;
            }

            if (context.mouseX >= left && context.mouseX < left + ACTION_SIZE)
            {
                this.actionArea.set(left, y, ACTION_SIZE, h);

                return new Pair<>(action, element);
            }

            left += ACTION_SIZE + action.marginRight;
        }

        return null;
    }

    private void renderActions(UIContext context, T element, int x, int y, int w, int h)
    {
        int actionX = x + w - this.getActionsWidth(element);
        Area bounds = new Area(x, y, Math.max(0, w), h);

        context.batcher.clip(bounds, context);

        for (Action<T> action : this.actions)
        {
            Icon icon = action.icon.apply(element);

            if (icon == null)
            {
                continue;
            }

            boolean hover = this.isEnabled() && !this.isDragging() && this.area.isInside(context)
                && context.mouseX >= Math.max(x, actionX) && context.mouseX < actionX + ACTION_SIZE
                && context.mouseY >= y && context.mouseY < y + h;

            context.batcher.icon(icon, hover ? Colors.LIGHTEST_GRAY : Colors.WHITE, actionX + ACTION_SIZE / 2, y + h / 2, 0.5F, 0.5F);
            actionX += ACTION_SIZE + action.marginRight;
        }

        context.batcher.unclip(context);
    }

    /**
     * Draw the content of a grid cell (without the selection highlight). Subclasses override this to
     * render a preview; the default just centers the element's label.
     */
    protected void renderGridCellPart(UIContext context, T element, int i, int x, int y, int w, int h, boolean hover, boolean selected)
    {
        String label = context.batcher.getFont().limitToWidth(this.elementToString(context, i, element), w - 4);
        int tx = x + (w - context.batcher.getFont().getWidth(label)) / 2;
        int ty = y + (h - context.batcher.getFont().getHeight()) / 2;

        context.batcher.textShadow(label, tx, ty, hover ? Colors.HIGHLIGHT : Colors.WHITE);
    }

    /**
     * Convert element to string
     */
    protected String elementToString(UIContext context, int i, T element)
    {
        return element.toString();
    }

    private static class Action<T>
    {
        private final Function<T, Icon> icon;
        private final Consumer<T> callback;
        private final UIElement tooltipElement = new UIElement();
        private final int marginRight;

        private Action(Function<T, Icon> icon, IKey tooltip, int marginRight, Consumer<T> callback)
        {
            this.icon = icon;
            this.callback = callback;
            this.marginRight = Math.max(0, marginRight);

            if (tooltip != null)
            {
                this.tooltipElement.tooltip(tooltip);
            }
        }
    }
}
