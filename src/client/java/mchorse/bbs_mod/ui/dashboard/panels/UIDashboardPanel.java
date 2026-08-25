package mchorse.bbs_mod.ui.dashboard.panels;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.utils.Direction;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

public class UIDashboardPanel extends UIElement
{
    protected static final int TOP_BAR_BUTTON_SIZE = 18;

    public final UIDashboard dashboard;

    /** The action-icon strip docked into the dashboard's bottom task bar.
     * Null until a subclass opts in by calling {@link #setupTopBarActions}. */
    protected UIElement topBarActions;

    public UIDashboardPanel(UIDashboard dashboard)
    {
        super();

        this.dashboard = dashboard;
        this.markContainer();
    }

    public boolean needsBackground()
    {
        return true;
    }

    /**
     * Build this panel's action strip, docked into the right end of the dashboard's bottom task bar.
     * Pass the icon buttons in display order; the strip's width is derived from them.
     * {@link UIDashboardPanels} shows/hides the strip with this panel (via {@link #getTaskbarActions()}),
     * so it's only visible while the panel is active.
     */
    protected void setupTopBarActions(UIElement... elements)
    {
        int width = 0;

        for (UIElement element : elements)
        {
            width += this.getTopBarActionWidth(element);
        }

        this.topBarActions = new UIElement();
        this.topBarActions.relative(this.dashboard.getPanels().taskBar).x(1F).y(0.5F).anchor(1F, 0.5F).wh(width, TOP_BAR_BUTTON_SIZE).row(0).resize();
        this.topBarActions.add(elements);
    }

    protected int getTopBarActionWidth(UIElement element)
    {
        return TOP_BAR_BUTTON_SIZE;
    }

    /**
     * Style an icon for the action strip: fixed square size + a top-anchored tooltip. The tooltip
     * is an {@link IKey}, so a lambda works for dynamic captions (e.g. lock/unlock).
     */
    protected UIIcon topBarIcon(UIIcon icon, IKey tooltip)
    {
        icon.wh(TOP_BAR_BUTTON_SIZE, TOP_BAR_BUTTON_SIZE).tooltip(tooltip, Direction.TOP);

        return icon;
    }

    /**
     * The action-icon strip this panel contributes to the dashboard's bottom task bar,
     * shown only while this panel is active (see {@link UIDashboardPanels#setPanel}).
     * Returns {@code null} when the panel has no task bar actions.
     */
    public UIElement getTaskbarActions()
    {
        return this.topBarActions;
    }

    public boolean canToggleVisibility()
    {
        return true;
    }

    public boolean canPause()
    {
        return true;
    }

    public boolean canRefresh()
    {
        return true;
    }

    public void appear()
    {}

    public void disappear()
    {}

    public void open()
    {}

    public void close()
    {}

    public void update()
    {}

    public void startRenderFrame(float tickDelta)
    {}

    public void renderInWorld(WorldRenderContext context)
    {}

    public void renderPanelBackground(UIContext context)
    {}
}