package mchorse.bbs_mod.ui.framework.elements.context;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

public class UIIconContextMenu extends UIContextMenu
{
    public UIIconContextMenu(Consumer<Icon> callback)
    {
        List<Icon> icons = new ArrayList<>(Icons.ICONS.values());
        icons.sort(Comparator.comparing((Icon icon) -> icon.id));

        UIScrollView view = UI.scrollView(0, 0);
        view.full(this);

        for (int i = 0; i < icons.size(); i += 10)
        {
            UIElement row = UI.row(0);

            for (int j = i; j < Math.min(i + 10, icons.size()); j++)
            {
                Icon icon = icons.get(j);
                UIIcon button = new UIIcon(icon, (b) ->
                {
                    callback.accept(icon);
                    this.removeFromParent();
                });

                button.tooltip(IKey.constant(icon.id));
                row.add(button);
            }

            if (i + 10 > icons.size())
            {
                row.add(new UIElement().h(20));
            }

            view.add(row);
        }

        this.wh(200, Math.min(160, ((icons.size() + 9) / 10) * 20));
        this.add(view);
    }

    @Override
    public boolean isEmpty()
    {
        return Icons.ICONS.isEmpty();
    }

    @Override
    public void setMouse(UIContext context)
    {
        this.xy(context.mouseX(), context.mouseY()).bounds(context.menu.overlay, 5);
    }
}
