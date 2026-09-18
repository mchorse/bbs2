package mchorse.bbs_mod.ui.framework.elements.input.list;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.colors.Colors;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

public class UIListActionManager<T>
{
    private static final int ACTION_SIZE = 16;
    private static final int GRADIENT_SIZE = 8;

    private final UIList<T> list;
    private final List<Action<T>> actions = new ArrayList<>();
    private boolean hoverOnly;
    private boolean backgroundGradient;

    private static boolean contains(Area area, UIContext context)
    {
        return context.mouseX >= area.x && context.mouseX < area.ex()
            && context.mouseY >= area.y && context.mouseY < area.ey();
    }

    public UIListActionManager(UIList<T> list)
    {
        this.list = list;
    }

    public UIListActionManager<T> action(Icon icon, Consumer<T> callback)
    {
        return this.action((element) -> icon, null, callback);
    }

    public UIListActionManager<T> action(Function<T, Icon> icon, Consumer<T> callback)
    {
        return this.action(icon, null, callback);
    }

    public UIListActionManager<T> action(Icon icon, IKey tooltip, Consumer<T> callback)
    {
        return this.action((element) -> icon, tooltip, callback);
    }

    public UIListActionManager<T> action(Function<T, Icon> icon, IKey tooltip, Consumer<T> callback)
    {
        return this.action(icon, tooltip, 0, callback);
    }

    public UIListActionManager<T> action(Icon icon, IKey tooltip, int margin, Consumer<T> callback)
    {
        return this.action((element) -> icon, tooltip, margin, callback);
    }

    public UIListActionManager<T> action(Function<T, Icon> icon, IKey tooltip, int margin, Consumer<T> callback)
    {
        this.actions.add(new Action<>(icon, tooltip, margin, callback));

        return this;
    }

    public UIListActionManager<T> hoverOnly()
    {
        return this.hoverOnly(true);
    }

    public UIListActionManager<T> hoverOnly(boolean hoverOnly)
    {
        this.hoverOnly = hoverOnly;

        return this;
    }

    public UIListActionManager<T> backgroundGradient()
    {
        return this.backgroundGradient(true);
    }

    public UIListActionManager<T> backgroundGradient(boolean backgroundGradient)
    {
        this.backgroundGradient = backgroundGradient;

        return this;
    }

    public boolean isEmpty()
    {
        return this.actions.isEmpty();
    }

    int getWidth(T element)
    {
        int width = 0;

        for (Action<T> action : this.actions)
        {
            if (action.icon.apply(element) != null)
            {
                width += ACTION_SIZE + action.margin;
            }
        }

        return width;
    }

    public boolean isActionAtCursor(UIContext context)
    {
        return this.getActionAtCursor(context) != null;
    }

    boolean mouseClicked(UIContext context)
    {
        if (context.mouseButton != 0)
        {
            return false;
        }

        Pair<PositionedAction<T>, T> action = this.getActionAtCursor(context);

        if (action == null)
        {
            return false;
        }

        this.list.dragging = -1;
        UIUtils.playClick();
        action.a.action.callback.accept(action.b);

        return true;
    }

    private boolean isVisible(UIContext context, Area bounds)
    {
        return !this.hoverOnly || (this.list.isEnabled() && !this.list.isDragging()
            && contains(this.list.area, context) && contains(bounds, context));
    }

    private List<PositionedAction<T>> layout(T element, Area bounds, boolean grid)
    {
        List<PositionedAction<T>> result = new ArrayList<>();
        int offset = 0;
        int left = grid ? bounds.x : bounds.ex() - this.getWidth(element);

        for (Action<T> action : this.actions)
        {
            Icon icon = action.icon.apply(element);

            if (icon == null)
            {
                continue;
            }

            int width = ACTION_SIZE + action.margin;

            if (grid && (bounds.h < ACTION_SIZE || offset + width > bounds.w))
            {
                break;
            }

            int x = grid ? bounds.ex() - offset - width : left + offset;
            Area area = new Area(x, bounds.y, ACTION_SIZE, grid ? ACTION_SIZE : bounds.h);

            result.add(new PositionedAction<>(action, icon, area));
            offset += width;
        }

        return result;
    }

    private Pair<PositionedAction<T>, T> getActionAtCursor(UIContext context)
    {
        if (this.isEmpty() || !this.list.isEnabled() || this.list.isDragging() || !contains(this.list.area, context))
        {
            return null;
        }

        int visible = this.list.isGrid() ? this.list.getGridIndexAt(context.mouseX, context.mouseY) : this.list.getHoveredIndex(context);
        T element = this.list.getElementAt(visible);

        if (element == null)
        {
            return null;
        }

        Area bounds = new Area();

        this.list.getElementArea(visible, bounds);

        if (!contains(bounds, context) || !this.isVisible(context, bounds))
        {
            return null;
        }

        for (PositionedAction<T> action : this.layout(element, bounds, this.list.isGrid()))
        {
            if (contains(action.area, context))
            {
                return new Pair<>(action, element);
            }
        }

        return null;
    }

    void render(UIContext context, T element, Area bounds, boolean grid)
    {
        if (this.isEmpty() || !this.isVisible(context, bounds))
        {
            return;
        }

        List<PositionedAction<T>> positioned = this.layout(element, bounds, grid);

        if (positioned.isEmpty())
        {
            return;
        }

        context.batcher.clip(bounds, context);

        if (this.backgroundGradient)
        {
            this.renderBackground(context, bounds, positioned, grid);
        }

        for (PositionedAction<T> action : positioned)
        {
            boolean hover = this.list.isEnabled() && !this.list.isDragging()
                && contains(this.list.area, context) && contains(bounds, context) && contains(action.area, context);

            context.batcher.icon(action.icon, hover ? Colors.LIGHTEST_GRAY : Colors.WHITE, action.area.mx(), action.area.my(), 0.5F, 0.5F);
        }

        context.batcher.unclip(context);
    }

    private void renderBackground(UIContext context, Area bounds, List<PositionedAction<T>> positioned, boolean grid)
    {
        int left = bounds.ex();
        int bottom = grid ? bounds.y + ACTION_SIZE : bounds.ey();

        for (PositionedAction<T> action : positioned)
        {
            left = Math.min(left, action.area.x);
        }

        context.batcher.box(left, bounds.y, bounds.ex(), bottom, Colors.A75);
        context.batcher.gradientHBox(left - GRADIENT_SIZE, bounds.y, left, bottom, 0, Colors.A75);

        if (grid)
        {
            context.batcher.gradientVBox(left, bottom, bounds.ex(), bottom + GRADIENT_SIZE, Colors.A75, 0);
        }
    }

    void renderTooltip(UIContext context)
    {
        Pair<PositionedAction<T>, T> action = this.getActionAtCursor(context);

        if (action == null)
        {
            return;
        }

        context.requestCursor(GLFW.GLFW_HAND_CURSOR);

        UIElement tooltip = action.a.action.tooltipElement;

        if (tooltip.tooltip != null)
        {
            tooltip.area.copy(action.a.area);
            context.tooltip.set(context, tooltip);
        }
    }

    private static class Action<T>
    {
        private final Function<T, Icon> icon;
        private final Consumer<T> callback;
        private final UIElement tooltipElement = new UIElement();
        private final int margin;

        private Action(Function<T, Icon> icon, IKey tooltip, int margin, Consumer<T> callback)
        {
            this.icon = icon;
            this.callback = callback;
            this.margin = Math.max(0, margin);

            if (tooltip != null)
            {
                this.tooltipElement.tooltip(tooltip);
            }
        }
    }

    private static class PositionedAction<T>
    {
        private final Action<T> action;
        private final Icon icon;
        private final Area area;

        private PositionedAction(Action<T> action, Icon icon, Area area)
        {
            this.action = action;
            this.icon = icon;
            this.area = area;
        }
    }
}
