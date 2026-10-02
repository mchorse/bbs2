package mchorse.bbs_mod.ui.framework.elements;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.utils.Direction;

public class UISeparator extends UIElement
{
    public final Direction direction;

    public UISeparator()
    {
        this(Direction.TOP);
    }

    public UISeparator(Direction direction)
    {
        this.direction = direction;

        if (direction.isHorizontal())
        {
            this.h(5);
        }
        else
        {
            this.w(5);
        }
    }

    @Override
    public void render(UIContext context)
    {
        if (this.direction.isHorizontal())
        {
            int y = this.area.my();

            context.batcher.box(this.area.x, y, this.area.ex(), y + 1, BBSColors.a100());
        }
        else
        {
            int x = this.area.mx();

            context.batcher.box(x, this.area.y + 3, x + 1, this.area.ey() - 3, BBSColors.a100());
        }

        super.render(context);
    }
}
