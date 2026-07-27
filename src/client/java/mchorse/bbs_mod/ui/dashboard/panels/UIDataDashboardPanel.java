package mchorse.bbs_mod.ui.dashboard.panels;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.ui.ContentType;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.dashboard.panels.overlay.UICRUDOverlayPanel;
import mchorse.bbs_mod.ui.dashboard.panels.overlay.UIDataOverlayPanel;
import mchorse.bbs_mod.ui.dashboard.panels.tabs.DataTab;
import mchorse.bbs_mod.ui.dashboard.panels.tabs.UIDataTabs;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.UIDataUtils;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.Timer;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.interps.Lerps;
import mchorse.bbs_mod.ui.utils.UIUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.IntPredicate;

public abstract class UIDataDashboardPanel <T extends ValueGroup> extends UICRUDDashboardPanel
{
    protected static final int TOP_BAR_BUTTON_SIZE = UIDataTabs.TABS_HEIGHT_PX;
    protected static final int TOP_BAR_SEPARATOR_WIDTH = 8;

    /** How long (ms) the "just saved" highlight flash behind the save icon lasts. */
    private static final long SAVE_FLASH_MS = 500L;

    public UIIcon saveIcon;

    /** The launcher-style start screen shown while no data is open; wired via {@link #setupSplash}. */
    public UISplashScreen splash;

    /** The action-icon strip docked into the dashboard's task bar, and its single divider, both
     * built by {@link #setupTopBarActions}. Null until a subclass opts in by calling it. */
    protected UIElement topBarActions;
    protected UIElement topBarSeparator;

    public final List<DataTab> tabs = new ArrayList<>();
    public int currentTab = -1;
    public UIDataTabs tabBar;

    protected T data;

    private boolean openedBefore;
    private boolean tabsEnabled;

    /** Whether there are unsaved changes: the save icon shows SAVE when set, SAVED when clean. */
    private boolean dirty;
    /** Timestamp (ms) of the last save, driving the flash behind the save icon; 0 = never. */
    private long saveFlashStart;

    private Timer savingTimer = new Timer(0);

    public UIDataDashboardPanel(UIDashboard dashboard)
    {
        super(dashboard);

        /* A whole locked panel is the case the padlock is actually for: it marks the one area the
         * user has to unlock, rather than repeating itself over every field inside it. */
        this.lockIcon();

        this.saveIcon = new UIIcon(() -> this.dirty ? Icons.SAVE : Icons.SAVED, (b) -> this.save());

        this.iconBar.add(this.saveIcon);

        /* The divider between icon groups in the docked action strip; positioned by setupTopBarActions. */
        this.topBarSeparator = new UIElement();
        this.topBarSeparator.wh(TOP_BAR_SEPARATOR_WIDTH, UIDataTabs.TABS_HEIGHT_PX);

        /* A separate element is needed to make save keybind a more priority than other keybinds, because
         * the keybinds are processed afterwards. */
        UIElement savePlease = new UIElement().noCulling();

        savePlease.keys().register(Keys.SAVE, () -> 
        {
            UIUtils.playClick();
            this.save();
        }).active(() -> this.data != null);
        savePlease.keys().register(Keys.OPEN_NEW_TAB, this::addTab).active(this::areTabsEnabled);
        this.add(savePlease);
    }

    protected final void enableTabs()
    {
        if (this.tabsEnabled)
        {
            return;
        }

        this.tabsEnabled = true;

        this.tabBar = new UIDataTabs(this);
        this.tabBar.relative(this).w(1F).h(UIDataTabs.TABS_HEIGHT_PX);
        this.setupTabsLayout();
        this.add(this.tabBar);

        this.tabs.add(new DataTab(null));
        this.currentTab = 0;
        this.tabBar.sync();
    }

    /**
     * Whether the content tab bar is currently shown: this panel supports tabs and the
     * user hasn't hidden it via {@link BBSSettings#editorTabBar}.
     */
    public boolean isTabBarVisible()
    {
        return this.tabsEnabled && BBSSettings.editorTabBar.get();
    }

    /**
     * Vertical offset (px) the tab bar pushes the panel's content (editor, splash) down by;
     * 0 when the bar is hidden so the content reclaims that space.
     */
    public int getContentTopOffsetPx()
    {
        return this.isTabBarVisible() ? UIDataTabs.TABS_HEIGHT_PX : 0;
    }

    private void setupTabsLayout()
    {
        if (!this.tabsEnabled)
        {
            return;
        }

        this.tabBar.updateVisibility();

        int tabsHeight = this.getContentTopOffsetPx();
        int sidebarWidth = Math.max(0, this.getSidebarWidthPx());

        this.tabBar.setRightInsetPx(this.getTabsRightInsetPx());
        this.iconBar.relative(this).x(1F, -sidebarWidth).y(tabsHeight).w(sidebarWidth).h(1F, -tabsHeight).column(0).stretch();
        this.iconBar.setVisible(sidebarWidth > 0);

        if (sidebarWidth > 0)
        {
            this.editor.relative(this).y(tabsHeight).wTo(this.iconBar.area).h(1F, -tabsHeight);
        }
        else
        {
            this.editor.relative(this).y(tabsHeight).w(1F).h(1F, -tabsHeight);
        }
    }

    protected int getSidebarWidthPx()
    {
        return 20;
    }

    protected int getTabsRightInsetPx()
    {
        return 0;
    }

    public boolean areTabsEnabled()
    {
        return this.tabsEnabled;
    }

    public IKey getNewTabLabel()
    {
        return UIKeys.PANELS_TABS_NEW_TAB;
    }

    public Icon getTabIcon(DataTab tab)
    {
        return tab != null && tab.dataId == null ? Icons.SEARCH : Icons.FOLDER;
    }

    public DataTab getCurrentDataTab()
    {
        return this.currentTab >= 0 && this.currentTab < this.tabs.size() ? this.tabs.get(this.currentTab) : null;
    }

    public boolean isNewTab(DataTab tab)
    {
        return tab != null && tab.dataId == null;
    }

    public int findNewTabIndex()
    {
        for (int i = 0; i < this.tabs.size(); i++)
        {
            if (this.isNewTab(this.tabs.get(i)))
            {
                return i;
            }
        }

        return -1;
    }

    public void addTab()
    {
        if (!this.tabsEnabled)
        {
            this.openDataManager();

            return;
        }

        int index = this.findNewTabIndex();

        if (index >= 0)
        {
            this.switchTab(index);

            return;
        }

        this.tabs.add(new DataTab(null));
        this.switchTab(this.tabs.size() - 1);
    }

    public void closeTab(DataTab tab)
    {
        if (tab == null)
        {
            return;
        }

        int index = this.tabs.indexOf(tab);

        if (index >= 0)
        {
            this.closeTab(index);
        }
    }

    public void closeTab(int index)
    {
        if (!this.tabsEnabled || index < 0 || index >= this.tabs.size())
        {
            return;
        }

        if (this.tabs.size() <= 1)
        {
            if (this.data != null)
            {
                this.save();
            }

            this.tabs.get(0).dataId = null;
            this.currentTab = 0;
            this.fill(null);

            return;
        }

        boolean wasCurrent = this.currentTab == index;

        if (wasCurrent && this.data != null)
        {
            this.save();
            this.data = null;
        }

        this.tabs.remove(index);

        if (this.currentTab >= index)
        {
            this.currentTab = Math.max(0, this.currentTab - 1);
        }

        if (wasCurrent)
        {
            this.switchTab(this.currentTab, true);
        }
        else if (this.tabBar != null)
        {
            this.tabBar.sync();
        }
    }

    public void closeOtherTabs(DataTab tab)
    {
        int index = this.tabs.indexOf(tab);

        if (index >= 0)
        {
            this.closeTabsKeeping((i) -> i == index, index);
        }
    }

    public void closeTabsLeft(DataTab tab)
    {
        int index = this.tabs.indexOf(tab);

        if (index >= 0)
        {
            this.closeTabsKeeping((i) -> i >= index, index);
        }
    }

    public void closeTabsRight(DataTab tab)
    {
        int index = this.tabs.indexOf(tab);

        if (index >= 0)
        {
            this.closeTabsKeeping((i) -> i <= index, index);
        }
    }

    private void closeTabsKeeping(IntPredicate keep, int targetIndex)
    {
        if (!this.tabsEnabled || this.tabs.size() <= 1 || targetIndex < 0 || targetIndex >= this.tabs.size())
        {
            return;
        }

        if (this.data != null)
        {
            this.save();
        }

        DataTab target = this.tabs.get(targetIndex);
        ArrayList<DataTab> kept = new ArrayList<>();

        for (int i = 0; i < this.tabs.size(); i++)
        {
            if (keep.test(i))
            {
                kept.add(this.tabs.get(i));
            }
        }

        if (kept.isEmpty())
        {
            kept.add(target);
        }

        this.tabs.clear();
        this.tabs.addAll(kept);

        int newIndex = this.tabs.indexOf(target);

        if (newIndex < 0)
        {
            newIndex = 0;
        }

        this.currentTab = -1;
        this.switchTab(newIndex, true);
    }

    public void switchTab(DataTab tab)
    {
        if (!this.tabsEnabled || tab == null)
        {
            return;
        }

        int index = this.tabs.indexOf(tab);

        if (index >= 0)
        {
            this.switchTab(index);
        }
    }

    public void switchTab(int index)
    {
        if (!this.tabsEnabled || index < 0 || index >= this.tabs.size())
        {
            return;
        }

        this.switchTab(index, false);
    }

    private void switchTab(int index, boolean force)
    {
        if (!force && this.currentTab == index)
        {
            return;
        }

        if (this.currentTab >= 0 && this.currentTab < this.tabs.size() && this.data != null)
        {
            this.save();
            this.tabs.get(this.currentTab).dataId = this.data.getId();
        }

        this.currentTab = index;

        DataTab tab = this.tabs.get(index);

        if (tab.dataId == null)
        {
            this.fill(null);
        }
        else
        {
            this.requestData(tab.dataId);
        }
    }

    public void onDataRenamed(String from, String to)
    {
        if (!this.tabsEnabled || from == null || to == null || from.equals(to))
        {
            return;
        }

        boolean changed = false;

        for (DataTab tab : this.tabs)
        {
            if (from.equals(tab.dataId))
            {
                tab.dataId = to;
                changed = true;
            }
        }

        if (changed && this.tabBar != null)
        {
            this.tabBar.sync();
        }
    }

    public void onDataFolderRenamed(String fromPath, String name)
    {
        if (!this.tabsEnabled || fromPath == null || name == null || name.trim().isEmpty())
        {
            return;
        }

        String oldPrefix = fromPath + "/";
        int slash = fromPath.lastIndexOf('/');
        String parentPath = slash >= 0 ? fromPath.substring(0, slash + 1) : "";
        String newPrefix = parentPath + name + "/";
        boolean changed = false;

        for (DataTab tab : this.tabs)
        {
            if (tab.dataId != null && tab.dataId.startsWith(oldPrefix))
            {
                tab.dataId = newPrefix + tab.dataId.substring(oldPrefix.length());
                changed = true;
            }
        }

        if (changed && this.tabBar != null)
        {
            this.tabBar.sync();
        }
    }

    public void onDataRemoved(String id)
    {
        if (!this.tabsEnabled || id == null)
        {
            return;
        }

        boolean changed = false;

        for (DataTab tab : this.tabs)
        {
            if (id.equals(tab.dataId))
            {
                tab.dataId = null;
                changed = true;
            }
        }

        if (this.data != null && id.equals(this.data.getId()))
        {
            this.fill(null);

            return;
        }

        if (changed && this.tabBar != null)
        {
            this.tabBar.sync();
        }
    }

    public void onDataFolderRemoved(String path)
    {
        if (!this.tabsEnabled || path == null || path.isEmpty())
        {
            return;
        }

        String prefix = path.endsWith("/") ? path : path + "/";
        boolean changed = false;

        for (DataTab tab : this.tabs)
        {
            if (tab.dataId != null && tab.dataId.startsWith(prefix))
            {
                tab.dataId = null;
                changed = true;
            }
        }

        if (this.data != null && this.data.getId() != null && this.data.getId().startsWith(prefix))
        {
            this.fill(null);

            return;
        }

        if (changed && this.tabBar != null)
        {
            this.tabBar.sync();
        }
    }

    public T getData()
    {
        return this.data;
    }

    /**
     * Get the content type of this panel
     */
    public abstract ContentType getType();

    @Override
    protected UICRUDOverlayPanel createOverlayPanel()
    {
        return new UIDataOverlayPanel<>(this.getTitle(), this, this::pickData);
    }

    @Override
    protected void openDataManager()
    {
        super.openDataManager();
    }

    @Override
    public void pickData(String id)
    {
        if (this.tabsEnabled)
        {
            if (this.currentTab < 0 || this.currentTab >= this.tabs.size())
            {
                if (this.tabs.isEmpty())
                {
                    this.tabs.add(new DataTab(null));
                }

                this.currentTab = 0;
            }

            this.tabs.get(this.currentTab).dataId = id;
            this.requestData(id);

            if (this.tabBar != null)
            {
                this.tabBar.sync();
            }

            return;
        }

        this.save();
        this.requestData(id);
    }

    public void requestData(String id)
    {
        this.getType().getRepository().load(id, (data) -> this.fill((T) data));
    }

    /* Data population */

    public void fill(T data)
    {
        this.data = data;

        if (this.tabsEnabled && this.currentTab >= 0 && this.currentTab < this.tabs.size())
        {
            this.tabs.get(this.currentTab).dataId = data == null ? null : data.getId();
        }

        this.saveIcon.setEnabled(data != null);
        this.editor.setVisible(data != null);
        this.overlay.dupe.setEnabled(data != null);
        this.overlay.rename.setEnabled(data != null);
        this.overlay.remove.setEnabled(data != null);

        this.fillData(data);

        if (data != null && data.getId() != null)
        {
            this.overlay.namesList.setCurrentFile(data.getId());
        }

        if (this.tabsEnabled && this.tabBar != null)
        {
            this.tabBar.sync();
        }

        /* Freshly loaded (or cleared) data is clean — do this last, after fillData's
         * field population (which may fire change callbacks, e.g. the particle sections). */
        this.dirty = false;

        this.savingTimer.mark(BBSSettings.editorPeriodicSave.get() * 1000L);
    }

    protected abstract void fillData(T data);

    public void fillDefaultData(T data)
    {}

    public void fillNames(Collection<String> names)
    {
        String value;

        if (this.tabsEnabled)
        {
            DataTab tab = this.getCurrentDataTab();

            value = tab == null ? null : tab.dataId;
        }
        else
        {
            value = this.data == null ? null : this.data.getId();
        }

        if (value == null && this.data != null)
        {
            value = this.data.getId();

            if (this.tabsEnabled)
            {
                DataTab tab = this.getCurrentDataTab();

                if (tab != null && tab.dataId == null)
                {
                    tab.dataId = value;
                }
            }
        }

        this.overlay.namesList.fill(names);

        if (value != null)
        {
            this.overlay.namesList.setCurrentFile(value);
        }
    }

    /**
     * Build this panel's action strip, docked into the right end of the dashboard's bottom task bar
     * (away from the window's close button). Pass the icon buttons in display order, including
     * {@link #topBarSeparator} wherever the divider should sit; the strip's width is derived from
     * them. {@link UIDashboardPanels} shows/hides the strip with this panel (via {@link #getTaskbarActions()}),
     * so it's only visible while the panel is active.
     */
    protected void setupTopBarActions(UIElement... elements)
    {
        int width = 0;

        for (UIElement element : elements)
        {
            width += element == this.topBarSeparator ? TOP_BAR_SEPARATOR_WIDTH : TOP_BAR_BUTTON_SIZE;
        }

        this.topBarActions = new UIElement();
        this.topBarActions.relative(this.dashboard.getPanels().taskBar).x(1F).y(0.5F).anchor(1F, 0.5F).wh(width, TOP_BAR_BUTTON_SIZE).row(0).resize();
        this.topBarActions.add(new UIRenderable(this::renderTopBarActions));
        this.topBarActions.add(elements);
    }

    /**
     * Style an icon for the top action strip: fixed square size + a top-anchored tooltip. The tooltip
     * is an {@link IKey}, so a lambda works for dynamic captions (e.g. lock/unlock).
     */
    protected UIIcon topBarIcon(UIIcon icon, IKey tooltip)
    {
        icon.wh(TOP_BAR_BUTTON_SIZE, TOP_BAR_BUTTON_SIZE).tooltip(tooltip, Direction.TOP);

        return icon;
    }

    /**
     * Pull the sidebar's CRUD icons (data manager + save) out of the sidebar so the panel can dock
     * them into its top action strip instead, applying their standard top-bar styling and tooltips.
     */
    protected void detachSidebarCrudIconsForTopBar()
    {
        this.iconBar.remove(this.openOverlay);
        this.iconBar.remove(this.saveIcon);

        this.topBarIcon(this.openOverlay, UIKeys.PANELS_KEYS_OPEN_DATA_MANAGER);
        this.topBarIcon(this.saveIcon, UIKeys.GENERAL_SAVE);
    }

    @Override
    public UIElement getTaskbarActions()
    {
        return this.topBarActions;
    }

    /* Behind-the-icons render pass for the action strip: the divider and the transient save flash.
     * Active-state icon highlights live on the icons themselves via UIIcon.highlight(). */
    private void renderTopBarActions(UIContext context)
    {
        if (this.topBarActions == null || !this.topBarActions.isVisible())
        {
            return;
        }

        this.renderTopBarSeparator(context, this.topBarSeparator);
        this.renderSaveFlash(context);
    }

    protected void renderTopBarSeparator(UIContext context, UIElement separator)
    {
        if (separator == null || !separator.isVisible())
        {
            return;
        }

        Area area = separator.area;
        int x = area.mx();

        context.batcher.box(x, area.y + 3, x + 1, area.ey() - 3, BBSColors.a100());
    }

    /**
     * Wire up the launcher-style start screen: lay it out over the content area (below the tab bar,
     * left of the sidebar) and add it on top. Shown/hidden via {@link #updateSplashVisibility}.
     */
    protected void setupSplash(UISplashScreen splash)
    {
        this.splash = splash;
        this.splash.relative(this).y(UIDataTabs.TABS_HEIGHT_PX).wTo(this.iconBar.area).h(1F, -UIDataTabs.TABS_HEIGHT_PX);
        this.add(this.splash);
    }

    /** Whether the start screen should currently show; by default whenever no data is open. */
    protected boolean isSplashVisible()
    {
        return this.data == null;
    }

    /** Re-evaluate {@link #isSplashVisible} and show/hide the splash accordingly. */
    protected void updateSplashVisibility()
    {
        if (this.splash != null)
        {
            this.splash.setVisible(this.isSplashVisible());
        }
    }

    @Override
    public void resize()
    {
        /* Apply the tab/editor constraints BEFORE the layout cascade, so a change to the
         * content top offset (e.g. toggling the tab bar) takes effect this frame rather than
         * lagging until the next resize. The editor binds its right edge to iconBar.area by
         * reference, and the cascade lays iconBar out before editor, so the value is fresh. */
        this.setupTabsLayout();

        /* Keep the start screen covering the content area (its width tracks iconBar.area by ref). */
        if (this.splash != null)
        {
            int top = this.getContentTopOffsetPx();

            this.splash.y(top).h(1F, -top);
        }

        super.resize();

        if (!this.openedBefore && this.getContext() != null && this.shouldAutoOpenListOnFirstResize())
        {
            this.openDataManager();

            this.openedBefore = true;
        }
    }

    /** If false, the list overlay is not auto-opened when the panel is first shown. Default true. */
    protected boolean shouldAutoOpenListOnFirstResize()
    {
        return true;
    }

    @Override
    public void requestNames()
    {
        UIDataUtils.requestNames(this.getType(), this::fillNames);
    }

    public void save()
    {
        if (!this.update && this.data != null && this.editor.isEnabled())
        {
            this.forceSave();
        }
    }

    public void forceSave()
    {
        this.getType().getRepository().save(this.data.getId(), this.data.toData().asMap());

        this.dirty = false;
        this.saveFlashStart = System.currentTimeMillis();
    }

    /** Flag the data as having unsaved changes, so the save icon shows {@link Icons#SAVE}. */
    public void markDirty()
    {
        this.dirty = true;
    }

    public boolean isDirty()
    {
        return this.dirty;
    }

    /**
     * Draw the transient "just saved" highlight behind the save icon: a quick fade in
     * then a slow fade out over {@link #SAVE_FLASH_MS}, via {@link Lerps#envelope}. Panels
     * that dock the save icon call this from their behind-the-icons render pass.
     */
    protected void renderSaveFlash(UIContext context)
    {
        if (this.saveIcon == null || !this.saveIcon.isVisible() || this.saveFlashStart == 0L)
        {
            return;
        }

        long elapsed = System.currentTimeMillis() - this.saveFlashStart;

        if (elapsed < 0L || elapsed >= SAVE_FLASH_MS)
        {
            return;
        }

        /* Normalized time; quick attack (first 15%), then a long release back to 0 */
        float t = elapsed / (float) SAVE_FLASH_MS;
        float alpha = Lerps.envelope(t, 0F, 0.15F, 0.15F, 1F);

        if (alpha > 0F)
        {
            UIIcon.renderHighlight(context.batcher, this.saveIcon.area, Direction.BOTTOM, BBSSettings.primaryColor.get(), alpha);
        }
    }

    @Override
    public void open()
    {
        super.open();

        int seconds = BBSSettings.editorPeriodicSave.get();

        if (seconds > 0)
        {
            this.savingTimer.mark(seconds * 1000L);
        }
    }

    @Override
    public void close()
    {
        super.close();

        this.save();
    }

    @Override
    public void render(UIContext context)
    {
        if (this.data == null)
        {
            double ticks = context.getTickTransition() % 15D;
            double factor = Math.abs(ticks / 15D * 2 - 1F);

            int x = this.openOverlay.area.x - 10 + (int) Interpolations.SINE_INOUT.interpolate(-10, 0, factor);
            int y = this.openOverlay.area.my();

            context.batcher.icon(Icons.ARROW_RIGHT, x, y, 0.5F, 0.5F);
        }

        super.render(context);

        if (!this.editor.isEnabled() && this.data != null)
        {
            this.renderLockedArea(context);
        }

        this.checkPeriodicSave(context);
    }

    private void checkPeriodicSave(UIContext context)
    {
        if (this.data == null)
        {
            return;
        }

        int seconds = BBSSettings.editorPeriodicSave.get();

        if (seconds > 0)
        {
            if (this.savingTimer.check() && this.canSave(context))
            {
                this.savingTimer.mark(seconds * 1000L);

                this.save();
            }
        }
    }

    protected boolean canSave(UIContext context)
    {
        return true;
    }
}
