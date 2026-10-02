package mchorse.bbs_mod.ui.help.welcome;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.events.UIRemovedEvent;
import mchorse.bbs_mod.ui.framework.elements.utils.EventPropagation;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.framework.elements.utils.UIText;
import mchorse.bbs_mod.ui.help.IUIHelpBlocker;
import mchorse.bbs_mod.ui.help.UIHelp;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.FFMpegInstaller;
import mchorse.bbs_mod.utils.FFMpegUtils;
import mchorse.bbs_mod.utils.OS;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.graphics.window.BBSInput;

public class UIWelcomeOverlay extends UIElement implements IUIHelpBlocker
{
    private static final int PAGE_COUNT = 4;
    private static final int PAGE_LOCK_MS = 3000;

    private final UIIcon prev;
    private final UIIcon next;
    private final UIElement[] pages;
    private final boolean[] unlocked = new boolean[PAGE_COUNT];

    private UIButton download;
    private int page;
    private long pageEnteredAt;
    private volatile boolean ffmpegFound;
    private volatile boolean pingRunning = true;

    public static void open(UIContext context)
    {
        UIWelcomeOverlay overlay = new UIWelcomeOverlay();
        UIElement target = context.menu.overlay;

        overlay.full(target);
        target.add(overlay);
        overlay.resize();
    }

    public UIWelcomeOverlay()
    {
        this.eventPropagataion(EventPropagation.BLOCK);

        this.prev = new UIIcon(Icons.MOVE_LEFT, (b) -> this.setPage(this.page - 1));
        this.prev.relative(this).x(0).y(0.5F).wh(20, 200).anchorY(0.5F);
        this.prev.highlight(() -> this.arrowHighlight(this.prev, Direction.LEFT));

        this.next = new UIIcon(Icons.MOVE_RIGHT, (b) -> this.setPage(this.page + 1));
        this.next.relative(this).x(1F).y(0.5F).wh(20, 200).anchor(1F, 0.5F);
        this.next.highlight(() -> this.arrowHighlight(this.next, Direction.RIGHT));

        this.pages = new UIElement[]
        {
            this.createIntroPage(),
            this.createFFmpegPage(),
            this.createHelpPage(),
            this.createFunPage()
        };

        for (UIElement page : this.pages)
        {
            page.relative(this).x(0.5F).y(0.5F).w(240).anchor(0.5F, 0.5F);

            this.add(page);
        }

        this.add(this.prev, this.next);
        this.pageEnteredAt = System.currentTimeMillis();
        this.refreshPages();

        this.getEvents().register(UIRemovedEvent.class, (e) -> this.pingRunning = false);

        Thread thread = new Thread(this::pingFFmpeg, "BBS ffmpeg ping");

        thread.setDaemon(true);
        thread.start();
    }

    private UIElement createIntroPage()
    {
        return UI.column(8,
            this.title(UIKeys.WELCOME_INTRO_TITLE),
            this.subtitle(UIKeys.WELCOME_INTRO_DESCRIPTION)
        );
    }

    private UIElement createFFmpegPage()
    {
        UILabel title = this.title(UIKeys.WELCOME_FFMPEG_TITLE);
        UIElement action;

        title.color(() -> this.ffmpegFound ? Colors.GREEN : Colors.RED);

        if (OS.CURRENT == OS.WINDOWS)
        {
            this.download = new UIButton(UIKeys.GENERAL_DOWNLOAD, (b) -> FFMpegInstaller.start());

            action = this.download;
        }
        else
        {
            action = new UIButton(UIKeys.WELCOME_SEE_GUIDE, (b) ->
            {
                UIUtils.openWebLink(UIKeys.GENERAL_FFMPEG_ERROR_GUIDE_LINK.get());
            });
        }

        return UI.column(8, title, this.subtitle(UIKeys.WELCOME_FFMPEG_DESCRIPTION), action);
    }

    private UIElement createHelpPage()
    {
        UIIcon help = UIHelp.createButton(Direction.BOTTOM);
        UIElement helpRow = new UIElement();
        UIText subtitle = this.subtitle(UIKeys.WELCOME_HELP_DESCRIPTION);

        helpRow.h(20);
        help.relative(helpRow).x(0.5F).anchorX(0.5F);
        helpRow.add(help);
        subtitle.helpKey("welcome.help");

        return UI.column(8, this.title(UIKeys.WELCOME_HELP_TITLE), subtitle, helpRow);
    }

    private UIElement createFunPage()
    {
        UIButton go = new UIButton(UIKeys.WELCOME_LETS_GO, (b) -> this.finish());

        return UI.column(8,
            this.title(UIKeys.WELCOME_FUN_TITLE),
            this.subtitle(UIKeys.WELCOME_FUN_DESCRIPTION),
            go
        );
    }

    private UILabel title(IKey label)
    {
        UILabel title = UI.label(label).labelAnchor(0.5F, 0.5F).scale(4F);

        title.h(32);
        title.textShadow = false;

        return title;
    }

    private UIText subtitle(IKey label)
    {
        UIText uiText = new UIText(label);

        uiText.setColor(Colors.LIGHTER_GRAY, false);
        uiText.marginBottom(UIConstants.CONTROL_HEIGHT);

        return uiText.textAnchorX(0.5F);
    }

    private Direction arrowHighlight(UIIcon icon, Direction direction)
    {
        UIContext context = this.getContext();

        if (!icon.isEnabled() || context == null || !icon.area.isInside(context))
        {
            return null;
        }

        return direction;
    }

    private boolean setPage(int page)
    {
        if (page < 0 || page >= PAGE_COUNT)
        {
            return false;
        }

        if (page > this.page && !this.isUnlocked())
        {
            return false;
        }

        this.page = page;
        this.pageEnteredAt = System.currentTimeMillis();
        this.refreshPages();

        return true;
    }

    private boolean isUnlocked()
    {
        return this.unlocked[this.page] || System.currentTimeMillis() - this.pageEnteredAt >= PAGE_LOCK_MS;
    }

    private void refreshPages()
    {
        for (int i = 0; i < this.pages.length; i++)
        {
            this.pages[i].setVisible(i == this.page);
        }

        this.refreshArrows();
        this.resize();
    }

    private void refreshArrows()
    {
        this.prev.setEnabled(this.page > 0);
        this.next.setEnabled(this.page < PAGE_COUNT - 1 && this.isUnlocked());
    }

    private void updateDownload()
    {
        if (this.download == null || !this.ffmpegFound)
        {
            return;
        }

        this.download.label = UIKeys.WELCOME_ALL_DONE;
        this.download.setEnabled(false);
    }

    private void pingFFmpeg()
    {
        while (this.pingRunning)
        {
            this.ffmpegFound = FFMpegUtils.checkFFMPEG();

            try
            {
                Thread.sleep(3000L);
            }
            catch (InterruptedException e)
            {
                break;
            }
        }
    }

    private void finish()
    {
        BBSSettings.welcomeShown.set(true);
        this.removeFromParent();
    }

    @Override
    protected boolean subKeyPressed(UIContext context)
    {
        if (context.isPressed(BBSInput.KEY_LEFT) && this.setPage(this.page - 1))
        {
            UIUtils.playClick();

            return true;
        }
        else if (context.isPressed(BBSInput.KEY_RIGHT) && this.setPage(this.page + 1))
        {
            UIUtils.playClick();

            return true;
        }
        else if (context.isPressed(BBSInput.KEY_ESCAPE))
        {
            this.finish();
            UIUtils.playClick();

            return true;
        }

        return super.subKeyPressed(context);
    }

    @Override
    public void render(UIContext context)
    {
        if (!this.unlocked[this.page] && this.isUnlocked())
        {
            this.unlocked[this.page] = true;

            this.refreshArrows();
        }

        this.updateDownload();
        this.area.render(context.batcher, Colors.A75);

        float factor = Math.min((System.currentTimeMillis() - this.pageEnteredAt) / (float) PAGE_LOCK_MS, 1F);

        context.batcher.box(this.area.x, this.area.ey() - 4, this.area.x(Interpolations.CUBIC_OUT.interpolate(0F, 1F, factor)), this.area.ey(), BBSColors.primaryColor(Colors.A75));

        super.render(context);
    }
}
