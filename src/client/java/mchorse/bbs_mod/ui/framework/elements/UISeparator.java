package mchorse.bbs_mod.ui.framework.elements;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.ui.framework.UIContext;

public class UISeparator extends UIElement
{
    public UISeparator()
    {
        this.w(5);
    }

    @Override
    public void render(UIContext context)
    {
        int x = this.area.mx();

        context.batcher.box(x, this.area.y + 3, x + 1, this.area.ey() - 3, BBSColors.a100());

        super.render(context);
    }
}
