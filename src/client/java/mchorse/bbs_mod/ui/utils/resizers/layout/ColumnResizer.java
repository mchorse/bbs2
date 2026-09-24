package mchorse.bbs_mod.ui.utils.resizers.layout;

import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.Scroll;
import mchorse.bbs_mod.ui.utils.ScrollDirection;
import mchorse.bbs_mod.ui.utils.resizers.AutomaticResizer;
import mchorse.bbs_mod.ui.utils.resizers.ChildResizer;
import mchorse.bbs_mod.ui.utils.resizers.IResizer;
import mchorse.bbs_mod.ui.utils.resizers.Margin;

public class ColumnResizer extends AutomaticResizer
{
    private int x;
    private int y;
    private int w;

    /**
     * Default width
     */
    private int width;

    /**
     * Keeps on adding elements vertically without shifting them into
     * the next row and resize the height of the element
     */
    private boolean vertical;

    /**
     * Stretch column to the full width of the parent element
     */
    private boolean stretch;

    /**
     * Scroll mode, this will automatically calculate the scroll area
     */
    private boolean scroll;

    /**
     * Place elements after it reached the bottom on the left, instead of the right
     */
    private boolean flip;

    /* Leftover vertical space distribution between expanding children
     * (see UIElement.expand), recalculated lazily every resize pass */
    private boolean expandComputed;
    private int expandShare;
    private int expandRemainder;
    private ChildResizer expandLast;

    public static ColumnResizer apply(UIElement element, int margin)
    {
        ColumnResizer resizer = new ColumnResizer(element, margin);

        element.post(resizer);

        return resizer;
    }

    protected ColumnResizer(UIElement element, int margin)
    {
        super(element, margin);
    }

    public ColumnResizer width(int width)
    {
        this.width = width;

        return this;
    }

    public ColumnResizer vertical()
    {
        return this.vertical(true);
    }

    public ColumnResizer vertical(boolean vertical)
    {
        this.vertical = vertical;

        return this;
    }

    public ColumnResizer stretch()
    {
        this.stretch = true;

        return this;
    }

    public ColumnResizer scroll()
    {
        this.scroll = true;

        return this;
    }

    public ColumnResizer flip()
    {
        this.flip = true;

        return this;
    }

    @Override
    public void apply(Area area)
    {
        this.x = 0;
        this.y = 0;
        this.w = 0;

        this.expandComputed = false;
        this.expandShare = 0;
        this.expandRemainder = 0;
        this.expandLast = null;
    }

    private void computeExpansion()
    {
        this.expandComputed = true;

        if (!this.vertical)
        {
            return;
        }

        int natural = this.padding * 2 - this.margin;
        int count = 0;
        ChildResizer last = null;
        int inner = Math.max(this.parent.area.w - this.padding * 2, 0);

        for (ChildResizer child : this.getResizers())
        {
            if (!child.element.isVisible())
            {
                continue;
            }

            int childW = this.stretch ? inner : this.preferredWidth(child);
            int h = this.childHeight(child, childW);

            natural += h + this.margin + child.element.margin.vertical();

            if (child.element.expand)
            {
                count += 1;
                last = child;
            }
        }

        int extra = this.parent.area.h - natural;

        if (count == 0 || extra <= 0)
        {
            return;
        }

        this.expandShare = extra / count;
        this.expandRemainder = extra - this.expandShare * count;
        this.expandLast = last;
    }

    @Override
    public void apply(Area area, IResizer resizer, ChildResizer child)
    {
        if (!this.expandComputed)
        {
            this.computeExpansion();
        }

        if (!child.element.isVisible())
        {
            area.set(this.parent.area.x + this.x + this.padding, this.parent.area.y + this.y + this.padding, 0, 0);

            return;
        }

        Margin margin = child.element.margin;
        int w = resizer == null ? this.width : resizer.getW();

        if (w == 0)
        {
            w = this.width;
        }

        if (this.stretch)
        {
            w = this.parent.area.w - this.padding * 2;
        }

        int h = this.childHeight(child, w);

        if (child.element.expand)
        {
            h += this.expandShare + (child == this.expandLast ? this.expandRemainder : 0);
        }

        int marginTop = margin.top;

        if (!this.vertical && this.y + h + marginTop > this.parent.area.h - this.padding * 2)
        {
            this.x += (this.w + this.margin) * (this.flip ? -1 : 1);
            this.y = this.w = 0;

            marginTop = 0;
        }

        int x = this.parent.area.x + this.x + this.padding + margin.left;
        int y = this.parent.area.y + this.y + this.padding + marginTop;

        area.set(x, y, w, h);

        this.w = Math.max(this.w, w + margin.horizontal());
        this.y += h + this.margin + marginTop + margin.bottom;
    }

    @Override
    public void postApply(Area area)
    {
        if (this.scroll && this.parent.area.scroll != null)
        {
            Scroll scroll = this.parent.area.scroll;

            if (this.vertical && scroll.direction == ScrollDirection.VERTICAL)
            {
                scroll.scrollSize = this.y - this.margin + this.padding * 2;
            }
            else if (!this.vertical && scroll.direction == ScrollDirection.HORIZONTAL)
            {
                scroll.scrollSize = this.x + this.w + this.padding * 2;
            }

            scroll.clamp();
        }
    }

    public int getHeightForWidth(int width)
    {
        if (!this.vertical)
        {
            return super.getH();
        }

        int inner = Math.max(width - this.padding * 2, 0);
        int y = this.padding * 2;
        boolean expanding = false;
        boolean any = false;

        for (ChildResizer child : this.getResizers())
        {
            if (!child.element.isVisible())
            {
                continue;
            }

            any = true;

            int childW = this.stretch ? inner : this.preferredWidth(child);
            int h = this.childHeight(child, childW);

            y += h + this.margin + child.element.margin.vertical();
            expanding = expanding || child.element.expand;
        }

        if (expanding)
        {
            int own = this.parent.getFlex().getOwnH();

            if (own > 0)
            {
                return own;
            }
        }

        return any ? y - this.margin : 0;
    }

    @Override
    public int getH()
    {
        if (this.vertical && !this.scroll)
        {
            return this.getHeightForWidth(this.parent.area.w);
        }

        return super.getH();
    }

    private int preferredWidth(ChildResizer child)
    {
        int w = child.resizer == null ? 0 : child.resizer.getW();

        if (w == 0)
        {
            w = this.width;
        }

        return w;
    }

    private int childHeight(ChildResizer child, int width)
    {
        int h;

        if (child.element.getFlex().post instanceof ColumnResizer nested)
        {
            h = nested.getHeightForWidth(width);
        }
        else
        {
            h = child.element.getHeightForWidth(width);
        }

        return h == 0 ? this.height : h;
    }
}
