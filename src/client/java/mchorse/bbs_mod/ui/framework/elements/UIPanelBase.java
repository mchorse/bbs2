package mchorse.bbs_mod.ui.framework.elements;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.dashboard.panels.UIDashboardPanels;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.ScrollDirection;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.resizers.Flex;
import mchorse.bbs_mod.utils.Direction;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Panel base GUI
 * 
 * With this base class, you can add multi panel elements which could be 
 * switched between using buttons.
 */
public class UIPanelBase <T extends UIElement> extends UIElement
{
    public T view;
    public UIScrollView buttons;
    public List<T> panels = new ArrayList<>();
    public Direction direction;

    /* What each panel registered with, so other tab hosts can re-present the
     * same panels under their exact labels and icons */
    private final Map<T, IKey> panelTooltips = new HashMap<>();
    private final Map<T, Icon> panelIcons = new HashMap<>();

    public UIPanelBase()
    {
        this(Direction.BOTTOM);
    }

    public UIPanelBase(Direction direction)
    {
        super();

        this.direction = direction == null ? Direction.BOTTOM : direction;
        this.buttons = new UIScrollView();
        this.buttons.scroll.cancelScrolling().noScrollbar();
        this.buttons.scroll.scrollSpeed = 5;
        this.buttons.preRender((context) ->
        {
            for (int i = 0, c = this.panels.size(); i < c; i++)
            {
                if (this.view == this.panels.get(i))
                {
                    Area area = ((UIIcon) this.buttons.getChildren().get(i)).area;

                    UIDashboardPanels.renderHighlight(context.batcher, area, this.direction.opposite());
                }
            }
        });

        this.setButtonsPlacement();

        this.add(new UIRenderable(this::renderOverlay), this.buttons);
    }

    private void setButtonsPlacement()
    {
        this.buttons.scroll.direction = this.direction.factorX == 0 ? ScrollDirection.HORIZONTAL : ScrollDirection.VERTICAL;
        this.buttons.resetFlex();

        if (this.direction == Direction.TOP)
        {
            this.buttons.relative(this).w(1F).h(20).column(0).scroll();
        }
        else if (this.direction == Direction.LEFT)
        {
            this.buttons.relative(this).w(20).h(1F).column(0).scroll().vertical();
        }
        else if (this.direction == Direction.BOTTOM)
        {
            this.buttons.relative(this).y(1F, -20).w(1F).h(20).column(0).scroll();
        }
        else
        {
            this.buttons.relative(this).x(1F, -20).w(20).h(1F).column(0).scroll().vertical();
        }
    }

    private void setPanelPlacement(UIElement panel)
    {
        Flex flex = panel.getFlex();

        /* Reset the panel's flex without resetting the post resizer */
        flex.relative = null;

        flex.x.reset();
        flex.y.reset();
        flex.w.reset();
        flex.h.reset();

        if (this.direction == Direction.TOP)
        {
            panel.relative(this).y(20).w(1F).h(1F, -20);
        }
        else if (this.direction == Direction.LEFT)
        {
            panel.relative(this).x(20).w(1F, -20).h(1F);
        }
        else if (this.direction == Direction.RIGHT)
        {
            panel.relative(this).w(1F, -20).h(1F);
        }
        else
        {
            panel.relative(this).w(1F).h(1F, -20);
        }
    }

    public IKey getPanelTooltip(T panel)
    {
        return this.panelTooltips.get(panel);
    }

    public Icon getPanelIcon(T panel)
    {
        return this.panelIcons.get(panel);
    }

    /**
     * Register a panel with given texture and tooltip
     */
    public UIIcon registerPanel(T panel, IKey tooltip, Icon icon)
    {
        UIIcon button = new UIIcon(icon, (b) -> this.setPanel(panel));

        if (tooltip != null && !tooltip.get().isEmpty())
        {
            button.tooltip(tooltip, this.direction.opposite());
        }

        panel.markContainer();
        this.panels.add(panel);
        this.buttons.add(button);
        this.panelTooltips.put(panel, tooltip);
        this.panelIcons.put(panel, icon);

        return button;
    }

    /**
     * Register a panel and its tab button positioned right before {@code reference}, instead of
     * appended at the end (otherwise identical to {@link #registerPanel}). Falls back to a plain
     * append when {@code reference} isn't a registered panel. The film's inline form editor uses
     * this to slot its IK/physics animation tabs in ahead of the General tab.
     */
    public UIIcon registerPanelBefore(T panel, IKey tooltip, Icon icon, T reference)
    {
        int index = this.panels.indexOf(reference);

        if (index < 0)
        {
            return this.registerPanel(panel, tooltip, icon);
        }

        UIIcon button = new UIIcon(icon, (b) -> this.setPanel(panel));

        if (tooltip != null && !tooltip.get().isEmpty())
        {
            button.tooltip(tooltip, this.direction.opposite());
        }

        /* panels and buttons stay index-aligned, so insert the button before the one at the
         * reference's index (which shifts the reference and everything after it down by one) */
        panel.markContainer();
        this.buttons.addBefore(this.buttons.getChildren().get(index), button);
        this.panels.add(index, panel);
        this.panelTooltips.put(panel, tooltip);
        this.panelIcons.put(panel, icon);

        return button;
    }

    /**
     * Remove all registered panels (and their buttons) so the tab set can be
     * recomputed from scratch with {@link #registerPanel(UIElement, IKey, Icon)}.
     */
    public void clearPanels()
    {
        if (this.view != null)
        {
            this.view.removeFromParent();
            this.view = null;
        }

        this.panels.clear();
        this.buttons.removeAll();
        this.panelTooltips.clear();
        this.panelIcons.clear();
    }

    /**
     * Switch current panel to given one
     */
    public void setPanel(T panel)
    {
        if (this.view != null)
        {
            this.view.removeFromParent();
        }

        this.view = panel;

        if (this.view != null)
        {
            this.setPanelPlacement(panel);

            this.view.resize();
            this.prepend(this.view);
        }
    }

    protected void renderOverlay(UIContext context)
    {
        if (this.direction == Direction.TOP)
        {
            this.renderBackground(context, this.area.x, this.area.y, this.area.w, 20);
        }
        else if (this.direction == Direction.BOTTOM)
        {
            this.renderBackground(context, this.area.x, this.area.ey() - 20, this.area.w, 20);
        }
        else if (this.direction == Direction.LEFT)
        {
            this.renderBackground(context, this.area.x, this.area.y, 20, this.area.h);
        }
        else
        {
            this.renderBackground(context, this.area.ex() - 20, this.area.y, 20, this.area.h);
        }
    }

    protected void renderBackground(UIContext context, int x, int y, int w, int h)
    {}
}