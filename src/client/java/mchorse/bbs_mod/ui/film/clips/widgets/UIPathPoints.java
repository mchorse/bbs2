package mchorse.bbs_mod.ui.film.clips.widgets;

import mchorse.bbs_mod.camera.clips.overwrite.PathClip;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.Scroll;
import mchorse.bbs_mod.ui.utils.ScrollDirection;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.function.Consumer;

public class UIPathPoints extends UIElement
{
    public final PathClip path;
    public final IUIClipsDelegate editor;
    public final Consumer<Integer> picker;
    public final Area strip = new Area();
    public final Scroll scroll = new Scroll(this.strip, 20);
    public final UIIcon add;
    public final UIIcon remove;
    public int index;

    public UIPathPoints(PathClip path, IUIClipsDelegate editor, Consumer<Integer> picker)
    {
        this.path = path;
        this.editor = editor;
        this.picker = picker;

        this.add = new UIIcon(Icons.ADD, (b) -> this.addPoint());
        this.add.tooltip(UIKeys.CAMERA_PANELS_POINTS_CONTEXT_ADD);
        this.add.relative(this).x(1F, -20).wh(20, 20);
        this.remove = new UIIcon(Icons.REMOVE, (b) -> this.removePoint());
        this.remove.tooltip(UIKeys.CAMERA_PANELS_POINTS_CONTEXT_REMOVE);
        this.remove.relative(this).wh(20, 20);

        this.add(this.add, this.remove);

        this.scroll.direction = ScrollDirection.HORIZONTAL;
        this.scroll.cancelScrolling();
        this.scroll.setSize(path.size());

        this.context((menu) ->
        {
            menu.action(Icons.ADD, UIKeys.CAMERA_PANELS_POINTS_CONTEXT_ADD, this::addPoint);
            menu.action(Icons.REMOVE, UIKeys.CAMERA_PANELS_POINTS_CONTEXT_REMOVE, this::removePoint);
            menu.action(Icons.SHIFT_BACKWARD, UIKeys.CAMERA_PANELS_POINTS_CONTEXT_MOVE_BACK, this::moveBack);
            menu.action(Icons.SHIFT_FORWARD, UIKeys.CAMERA_PANELS_POINTS_CONTEXT_MOVE_FORWARD, this::moveForward);
        });
    }

    public void setIndex(int index)
    {
        this.index = MathUtils.clamp(index, 0, Math.max(this.path.size() - 1, 0));
        this.scroll.setSize(this.path.size());
        this.scroll.clamp();
        this.scroll.scrollIntoView(this.index * this.scroll.scrollItemSize);
    }

    private void select(int index)
    {
        this.setIndex(index);
        this.picker.accept(this.index);
    }

    public void moveBack()
    {
        if (this.index <= 0 || this.index >= this.path.size())
        {
            return;
        }

        int index = this.index - 1;

        this.path.points.move(this.index, index);
        this.select(index);
    }

    public void moveForward()
    {
        if (this.index >= this.path.size() - 1)
        {
            return;
        }

        int index = this.index + 1;

        this.path.points.move(this.index, index);
        this.select(index);
    }

    public void addPoint()
    {
        Position position = new Position(this.editor.getCamera());
        Film film = this.editor.getFilm();

        if (film != null)
        {
            position.point.subtract(film.relativeCoordinates.get());
        }

        int index = Math.min(this.index + 1, this.path.size());

        this.path.points.add(index, position);
        this.select(index);
    }

    public void removePoint()
    {
        if (this.path.size() <= 1 || this.index >= this.path.size())
        {
            return;
        }

        int index = this.index;

        this.path.points.remove(index);
        this.select(index - 1);
    }

    @Override
    protected void afterResizeApplied()
    {
        super.afterResizeApplied();

        this.strip.set(this.area.x + 20, this.area.y, Math.max(this.area.w - 40, 0), this.area.h);
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (this.strip.isInside(context))
        {
            if (context.mouseButton == 2 || (context.mouseButton == 0 && Window.isCtrlPressed()))
            {
                this.scroll.dragging = true;

                return true;
            }
            else if (context.mouseButton == 0)
            {
                int index = this.scroll.getIndex(context.mouseX, context.mouseY);

                if (index >= 0 && index < this.path.size())
                {
                    this.select(index);
                }

                return true;
            }
        }

        return super.subMouseClicked(context);
    }

    @Override
    public boolean subMouseScrolled(UIContext context)
    {
        return this.scroll.mouseScroll(context);
    }

    @Override
    public boolean subMouseReleased(UIContext context)
    {
        this.scroll.mouseReleased(context);

        return super.subMouseReleased(context);
    }

    @Override
    public void render(UIContext context)
    {
        this.index = MathUtils.clamp(this.index, 0, Math.max(this.path.size() - 1, 0));
        this.scroll.setSize(this.path.size());
        this.scroll.clamp();
        this.scroll.drag(context);

        int x = this.strip.x;
        int y = this.strip.y;

        context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), Colors.A50);
        context.batcher.clip(this.strip, context);

        for (int i = 0; i < this.path.size(); i++)
        {
            String label = String.valueOf(i);
            int xx = x + i * this.scroll.scrollItemSize - (int) this.scroll.getScroll();
            int w = context.batcher.getFont().getWidth(label);

            context.batcher.box(xx, y, xx + 20, y + 20, this.index == i ? 0xffcc1170 : 0xffff2280);
            context.batcher.box(xx + 19, y, xx + 20, y + 20, Colors.A12);
            context.batcher.textShadow(label, xx + 10 - w / 2, y + 6);
        }

        context.batcher.unclip(context);

        int scrollbar = this.scroll.getScrollbar();

        if (scrollbar != 0)
        {
            int bx = x + (int) (this.scroll.getScroll() / (float) (this.scroll.scrollSize - this.strip.w) * (this.strip.w - scrollbar));
            int by = y + this.strip.h + 2;

            context.batcher.box(bx, by, bx + scrollbar, by + 2, Colors.A50);
        }

        if (this.scroll.getScroll() > 0 && this.scroll.scrollSize >= this.strip.w - 40)
        {
            context.batcher.gradientHBox(x, y, x + 4, y + this.strip.h, Colors.A50, 0);
        }

        if (this.scroll.getScroll() < this.scroll.scrollSize - this.strip.w && this.scroll.scrollSize >= this.strip.w)
        {
            context.batcher.gradientHBox(x + this.strip.w - 4, y, x + this.strip.w, y + this.strip.h, 0, Colors.A50);
        }

        super.render(context);
    }
}
