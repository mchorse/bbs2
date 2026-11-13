package mchorse.bbs_mod.ui.framework.elements.input.keyframes.editors;

import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.context.UIContextMenu;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;

public class UIKeyframeValueContextMenu extends UIContextMenu
{
    private static final int WIDTH = 160;

    private UIElement column;

    public UIKeyframeValueContextMenu(UIElement... fields)
    {
        this(WIDTH, fields);
    }

    public UIKeyframeValueContextMenu(int width, UIElement... fields)
    {
        this.column = UI.column(UIConstants.MARGIN, UIConstants.SCROLL_PADDING, fields);
        this.column.relative(this).w(width);

        this.add(this.column);
        this.column.resize();
    }

    @Override
    public boolean isEmpty()
    {
        return false;
    }

    @Override
    public void setMouse(UIContext context)
    {
        this.xy(context.mouseX(), context.mouseY())
            .wh(this.column.area.w, this.column.area.h)
            .bounds(context.menu.overlay, 5);
    }
}
