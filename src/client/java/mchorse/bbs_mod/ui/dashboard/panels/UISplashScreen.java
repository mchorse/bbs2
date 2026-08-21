package mchorse.bbs_mod.ui.dashboard.panels;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.texture.TextureFilter;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIClickable;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.DataPath;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.List;
import java.util.function.Supplier;

/**
 * Blender-like splash screen for data editor panels (film editor, particle
 * editor). It shows the mod's logo, version, useful links, and data that was
 * recently opened in the panel's editor.
 */
public class UISplashScreen extends UICardScreen
{
    private static final Link BANNER = Link.assets("textures/banners/bg.png");
    private static final Link LOGO = Link.assets("textures/banners/logo.png");

    private static final String TUTORIAL_URL = "https://www.youtube.com/watch?v=X7bTb7QI-V8";
    private static final String WIKI_URL = "https://github.com/mchorse/bbs-mod-wiki/wiki/";
    private static final String YOUTUBE_URL = "https://www.youtube.com/@McHorsesCreations";
    private static final String PATREON_URL = "https://patreon.com/McHorse/";
    private static final String DISCORD_URL = "https://discord.gg/NpNvNtyrrH";

    private static final int CARD_W = 420;
    private static final int CARD_H = 298;
    private static final int BANNER_H = 150;
    private static final int PADDING = 12;
    private static final int HEADER_MARGIN = 8;
    private static final int HEADER_H = 16;
    private static final int ROW_H = 18;
    private static final int LOGO_H = 56;
    private static final int VERSION_GAP = 6;
    private static final int CARD_PADDING = 2;

    private final UIDataDashboardPanel<?> panel;
    private final Icon recentIcon;
    private final Supplier<List<String>> recent;
    private final UIElement recentColumn;
    private final String version;
    private final int openListRowIndex;

    private Link bannerTexture = BANNER;

    public UISplashScreen(UIDataDashboardPanel<?> panel, Icon recentIcon, IKey openListLabel, IKey recentLabel, Supplier<List<String>> recent)
    {
        super(CARD_W, CARD_H, BANNER_H);

        this.panel = panel;
        this.recentIcon = recentIcon;
        this.recent = recent;
        this.version = "v" + BBSMod.getVersion() + " (" + BBSMod.getGitCommit() + ")";

        int columnW = (CARD_W - PADDING * 3) / 2;
        int headerY = BANNER_H + HEADER_MARGIN;
        int rowsY = headerY + HEADER_H + 2;

        /* Left column: links */
        UILabel linksHeader = UI.label(UIKeys.SPLASH_LINKS, HEADER_H, Colors.GRAY).labelAnchor(0, 0.5F);
        UIElement linksColumn = new UIElement();

        linksHeader.relative(this.card).xy(PADDING, headerY).w(columnW).h(HEADER_H);
        linksColumn.relative(this.card).xy(PADDING, rowsY).w(columnW).hTo(this.card.area, 1F, -PADDING);

        UISplashRow[] links = {
            new UISplashRow(Icons.PLAY, UIKeys.SPLASH_TUTORIAL, () -> UIUtils.openWebLink(TUTORIAL_URL)),
            new UISplashRow(Icons.HELP, UIKeys.SPLASH_WIKI, () -> UIUtils.openWebLink(WIKI_URL)),
            new UISplashRow(Icons.YOUTUBE, UIKeys.SPLASH_YOUTUBE, () -> UIUtils.openWebLink(YOUTUBE_URL)),
            new UISplashRow(Icons.HEART, UIKeys.SPLASH_PATREON, () -> UIUtils.openWebLink(PATREON_URL)),
            new UISplashRow(Icons.DISCORD, UIKeys.SPLASH_DISCORD, () -> UIUtils.openWebLink(DISCORD_URL)),
            new UISplashRow(Icons.LIST, openListLabel, () -> this.panel.openListOverlay())
        };

        for (int i = 0; i < links.length; i++)
        {
            links[i].relative(linksColumn).y(i * ROW_H).w(1F).h(ROW_H);
            linksColumn.add(links[i]);
        }

        this.openListRowIndex = links.length - 1;

        /* Right column: recently opened data */
        UILabel recentHeader = UI.label(recentLabel, HEADER_H, Colors.GRAY).labelAnchor(0, 0.5F);

        this.recentColumn = new UIElement();

        recentHeader.relative(this.card).xy(PADDING * 2 + columnW, headerY).w(columnW).h(HEADER_H);
        this.recentColumn.relative(this.card).xy(PADDING * 2 + columnW, rowsY).w(columnW).hTo(this.card.area, 1F, -PADDING);

        this.card.add(linksHeader, linksColumn, recentHeader, this.recentColumn);

        this.refreshRecent();
    }

    @Override
    public void setVisible(boolean visible)
    {
        boolean wasVisible = this.isVisible();

        super.setVisible(visible);

        if (visible && !wasVisible)
        {
            this.refreshRecent();
        }
    }

    /**
     * Rebuild the recent data rows from the panel's recents supplier.
     */
    public void refreshRecent()
    {
        this.recentColumn.removeAll();

        List<String> recent = this.recent.get();
        int i = 0;

        if (recent.isEmpty())
        {
            UILabel label = UI.label(UIKeys.SPLASH_NO_RECENT, ROW_H, Colors.GRAY).labelAnchor(0, 0.5F);

            label.relative(this.recentColumn).y(i * ROW_H).w(1F).h(ROW_H);
            this.recentColumn.add(label);

            i += 1;
        }
        else
        {
            for (String id : recent)
            {
                String name = new DataPath(id).getLast();
                UISplashRow row = new UISplashRow(this.recentIcon, IKey.constant(name), () -> this.panel.pickData(id));

                if (!name.equals(id))
                {
                    row.tooltip(IKey.constant(id), Direction.TOP);
                }

                row.relative(this.recentColumn).y(i * ROW_H).w(1F).h(ROW_H);
                this.recentColumn.add(row);

                i += 1;
            }
        }

        /* Add-new-data row, the recent column's counterpart to the links column's "Open ... list"
         * row: pin it to that same line (dropping lower only if the recents would otherwise overlap
         * it). Shift-click auto-names it with a number, mirroring the data manager's add button. */
        UISplashRow addRow = new UISplashRow(Icons.ADD, UIKeys.SPLASH_NEW_DATA, () -> this.panel.overlay.createNewData(this.getContext(), Window.isShiftPressed()));

        addRow.relative(this.recentColumn).y(Math.max(i, this.openListRowIndex) * ROW_H).w(1F).h(ROW_H);
        this.recentColumn.add(addRow);

        if (this.getContext() != null)
        {
            this.recentColumn.resize();
        }
    }

    /**
     * Override the splash's banner image (defaults to the shared BBS banner).
     */
    public UISplashScreen banner(Link banner)
    {
        this.bannerTexture = banner;

        return this;
    }

    @Override
    protected Link getBannerTexture()
    {
        return this.bannerTexture;
    }

    @Override
    protected void renderBanner(UIContext context, Area area)
    {
        super.renderBanner(context, area);

        /* BBS logo on the left side of the banner, with the version label
         * underneath it, both on top of translucent cards */
        FontRenderer font = context.batcher.getFont();
        Texture logo = BBSModClient.getTextures().getTexture(LOGO, TextureFilter.LINEAR);
        int versionX = area.x + PADDING;
        int versionY = area.my(font.getHeight());

        if (logo != null)
        {
            int w = Math.max(1, (int) (LOGO_H * (logo.width / (float) logo.height)));
            int x = area.x + PADDING;
            int y = area.my() - (LOGO_H + VERSION_GAP + font.getHeight()) / 2;

            context.batcher.texturedBox(logo, Colors.WHITE, x, y, w, LOGO_H, 0, 0, logo.width, logo.height, logo.width, logo.height);

            versionX = x + (w - font.getWidth(this.version)) / 2;
            versionY = y + LOGO_H + VERSION_GAP;
        }

        context.batcher.textCard(this.version, versionX, versionY, Colors.WHITE, Colors.A50, CARD_PADDING);
    }

    /**
     * A flat clickable row with an icon and a label (a link, or a recent entry).
     */
    private static class UISplashRow extends UIClickable<UISplashRow>
    {
        private final Icon icon;
        private final IKey label;

        public UISplashRow(Icon icon, IKey label, Runnable callback)
        {
            super((row) -> callback.run());

            this.icon = icon;
            this.label = label;
        }

        @Override
        protected UISplashRow get()
        {
            return this;
        }

        @Override
        protected void renderSkin(UIContext context)
        {
            FontRenderer font = context.batcher.getFont();
            int color = this.hover ? Colors.WHITE : Colors.LIGHTEST_GRAY;
            String label = font.limitToWidth(this.label.get(), this.area.w - ROW_H - 4);

            if (this.hover)
            {
                context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), Colors.A25);
            }

            context.batcher.icon(this.icon, color, this.area.x + ROW_H / 2, this.area.my(), 0.5F, 0.5F);
            context.batcher.text(label, this.area.x + ROW_H + 2, this.area.my() - font.getHeight() / 2, color, true);
        }
    }
}
