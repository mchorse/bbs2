package mchorse.bbs_mod.ui.dashboard.panels;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UISeparator;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.events.UIEvent;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.utils.Direction;

import java.util.ArrayList;
import java.util.List;

public class UIDashboardPanels extends UIElement
{
    public List<UIDashboardPanel> panels = new ArrayList<>();
    public UIDashboardPanel panel;

    public UIElement taskBar;
    public UIElement pinned;
    public UIElement panelButtons;

    public UIDashboardPanels()
    {
        this.taskBar = new UIElement()
        {
            @Override
            public void render(UIContext context)
            {
                this.area.render(context.batcher, BBSColors.a25());

                super.render(context);
            }
        };
        this.taskBar.relative(this).y(1F, -20).w(1F).h(20);
        this.pinned = UI.row(0);
        this.pinned.h(20).row().resize();
        this.panelButtons = UI.row(0, this.pinned, new UISeparator());
        this.panelButtons.relative(this.taskBar).h(20).row().resize();

        this.taskBar.add(this.panelButtons);
        this.add(this.taskBar);
    }

    public <T> T getPanel(Class<T> clazz)
    {
        for (UIDashboardPanel panel : this.panels)
        {
            if (panel.getClass() == clazz)
            {
                return (T) panel;
            }
        }

        return null;
    }

    public boolean isFlightSupported()
    {
        return this.panel instanceof IFlightSupported;
    }

    public void open()
    {
        for (UIDashboardPanel panel : this.panels)
        {
            panel.open();
        }
    }

    public void close()
    {
        for (UIDashboardPanel panel : this.panels)
        {
            panel.close();
        }
    }

    public void delete()
    {
        for (UIDashboardPanel panel : this.panels)
        {
            panel.delete();
        }
    }

    public void setPanel(UIDashboardPanel panel)
    {
        UIDashboardPanel lastPanel = this.panel;

        if (this.panel != null)
        {
            this.panel.disappear();
            this.panel.removeFromParent();

            /* The action strip lives in the task bar, not in the panel, so it must be
             * pulled out explicitly when the panel is switched away from. */
            UIElement lastActions = this.panel.getTaskbarActions();

            if (lastActions != null)
            {
                lastActions.removeFromParent();
            }
        }

        this.panel = panel;

        this.getEvents().emit(new PanelEvent(this, lastPanel, panel));

        if (this.panel != null)
        {
            this.setPanelPlacement(panel);

            this.prepend(this.panel);

            /* Dock the new panel's action icons into the right end of the task bar. */
            UIElement actions = this.panel.getTaskbarActions();

            if (actions != null)
            {
                this.taskBar.add(actions);
                this.taskBar.resize();
            }

            this.panel.appear();
            this.panel.resize();
        }
    }

    private void setPanelPlacement(UIDashboardPanel panel)
    {
        panel.resetFlex().relative(this).w(1F).h(1F, -20);
    }

    public UIIcon registerPanel(UIDashboardPanel panel, IKey tooltip, Icon icon)
    {
        UIIcon button = new UIIcon(icon, (b) -> this.setPanel(panel));

        button.tooltip(tooltip, Direction.TOP);
        button.highlight(() -> this.panel == panel ? Direction.BOTTOM : null);

        if (panel.getHelpKey() != null)
        {
            button.helpKey(panel.getHelpKey());
        }

        this.panels.add(panel);
        this.panelButtons.add(button);

        return button;
    }

    public static class PanelEvent extends UIEvent<UIDashboardPanels>
    {
        public final UIDashboardPanel lastPanel;
        public final UIDashboardPanel panel;

        public PanelEvent(UIDashboardPanels element, UIDashboardPanel lastPanel, UIDashboardPanel panel)
        {
            super(element);

            this.lastPanel = lastPanel;
            this.panel = panel;
        }
    }
}
