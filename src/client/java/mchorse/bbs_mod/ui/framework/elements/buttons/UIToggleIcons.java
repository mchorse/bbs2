package mchorse.bbs_mod.ui.framework.elements.buttons;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.dashboard.panels.UIDashboardPanels;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.tooltips.ITooltip;
import mchorse.bbs_mod.ui.framework.tooltips.LabelTooltip;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * A horizontal row of independently togglable icons — visually like
 * {@link UIIcons}, but instead of a single selection every item is an on/off
 * flag in a bit mask. Clicking an icon flips its flag (any combination can be
 * on at once, including none), and every enabled item carries the highlight.
 */
public class UIToggleIcons extends UIClickable<UIToggleIcons>
{
    protected List<Item> items = new ArrayList<>();
    protected int value;

    public UIToggleIcons(Consumer<UIToggleIcons> callback)
    {
        super(callback);

        this.h(UIConstants.CONTROL_HEIGHT);
    }

    public UIToggleIcons add(Icon icon, IKey tooltip, int flag)
    {
        this.items.add(new Item(icon, tooltip, flag, 0, false));

        return this;
    }

    /** Add an item whose active highlight is tinted with {@code color} (RGB) instead of the primary color. */
    public UIToggleIcons add(Icon icon, IKey tooltip, int flag, int color)
    {
        this.items.add(new Item(icon, tooltip, flag, color, true));

        return this;
    }

    public int getCount()
    {
        return this.items.size();
    }

    public int getValue()
    {
        return this.value;
    }

    public void setValue(int value)
    {
        this.value = value;
    }

    @Override
    protected UIToggleIcons get()
    {
        return this;
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (this.isEnabled() && context.mouseButton == 0 && this.area.isInside(context) && !this.items.isEmpty())
        {
            this.value ^= this.items.get(this.indexAt(context.mouseX)).flag;

            UIUtils.playClick();

            if (this.callback != null)
            {
                this.callback.accept(this);
            }

            return true;
        }

        return super.subMouseClicked(context);
    }

    private int indexAt(int mouseX)
    {
        int count = this.items.size();
        int index = (int) ((mouseX - this.area.x) / (this.area.w / (float) count));

        return Math.max(0, Math.min(index, count - 1));
    }

    @Override
    protected void renderSkin(UIContext context)
    {
        this.tooltip = null;

        int count = this.items.size();

        if (count == 0)
        {
            this.renderLockedArea(context);

            return;
        }

        float cellW = this.area.w / (float) count;
        int hovered = this.hover ? this.indexAt(context.mouseX) : -1;

        this.area.render(context.batcher, BBSColors.deepSurface());

        for (int i = 0; i < count; i++)
        {
            Item item = this.items.get(i);
            int x1 = this.area.x + (int) (i * cellW);
            int x2 = i == count - 1 ? this.area.ex() : this.area.x + (int) ((i + 1) * cellW);
            boolean active = (this.value & item.flag) != 0;
            boolean cellHover = i == hovered;

            if (active)
            {
                Area.SHARED.set(x1, this.area.y, x2 - x1, this.area.h);
                /* Tint the highlight with the item's own color, or the primary color when it has none */
                int highlight = item.colored ? item.color : BBSSettings.primaryColor.get();
                UIDashboardPanels.renderHighlight(context.batcher, Area.SHARED, Direction.BOTTOM, highlight);
            }
            else if (cellHover)
            {
                context.batcher.box(x1, this.area.y, x2, this.area.ey(), BBSColors.chromeSurface());
            }

            int iconColor = active ? Colors.WHITE : (cellHover ? Colors.LIGHTEST_GRAY : Colors.setA(Colors.WHITE, 0.6F));

            context.batcher.icon(item.icon, iconColor, (x1 + x2) / 2, this.area.my(), 0.5F, 0.5F);
        }

        if (hovered >= 0)
        {
            this.tooltip = this.items.get(hovered).tooltip;
        }

        this.renderLockedArea(context);
    }

    private static class Item
    {
        public final Icon icon;
        public final ITooltip tooltip;
        public final int flag;
        public final int color;
        public final boolean colored;

        public Item(Icon icon, IKey tooltip, int flag, int color, boolean colored)
        {
            this.icon = icon;
            this.tooltip = new LabelTooltip(tooltip, Direction.TOP);
            this.flag = flag;
            this.color = color;
            this.colored = colored;
        }
    }
}
