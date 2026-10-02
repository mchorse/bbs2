package mchorse.bbs_mod.ui.utility;

import mchorse.bbs_mod.settings.ui.UISettingsOverlayPanel;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.utils.UIText;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.FFMpegInstaller;
import mchorse.bbs_mod.utils.FFMpegUtils;
import mchorse.bbs_mod.utils.OS;
import net.minecraft.client.MinecraftClient;

import java.io.File;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Overlay panel that shows up when ffmpeg couldn't be found. On Windows it
 * offers to download a pinned FFmpeg build and set everything up automatically
 * (see {@link FFMpegInstaller}); on other systems it points at the system's
 * package manager and video settings.
 */
public class UIFFMpegOverlayPanel extends UIOverlayPanel
{
    /* Guards against launching several concurrent full-disk ffmpeg searches */
    private static AtomicBoolean searchingFFMpeg = new AtomicBoolean();

    public UIText message;
    public UIElement buttons;

    private UIButton download;
    private UIButton settings;
    private UIButton cancel;
    private UIButton done;

    private FFMpegInstaller installer;

    public static void open(UIContext context)
    {
        UIOverlay.addOverlay(context, new UIFFMpegOverlayPanel());
    }

    /**
     * Walk all drives on a background thread looking for a bin/ffmpeg.exe, and
     * apply the found path to the encoder setting. The walk can take minutes on
     * big or slow drives, which used to freeze the UI when it ran synchronously.
     */
    public static void findFFMpegOnDisk(UITextbox textbox, ValueString value)
    {
        if (!searchingFFMpeg.compareAndSet(false, true))
        {
            return;
        }

        textbox.getContext().notifyInfo(UIKeys.GENERAL_FFMPEG_SEARCHING);

        new Thread(() ->
        {
            Optional<Path> ffmpeg = Optional.empty();

            for (File root : File.listRoots())
            {
                ffmpeg = FFMpegUtils.findFFMpeg(root.toPath());

                if (ffmpeg.isPresent())
                {
                    break;
                }
            }

            Optional<Path> found = ffmpeg;

            MinecraftClient.getInstance().execute(() ->
            {
                searchingFFMpeg.set(false);

                UIBaseMenu menu = UIScreen.getCurrentMenu();

                if (found.isPresent())
                {
                    String path = found.get().toAbsolutePath().toString();

                    value.set(path);
                    textbox.setText(path);

                    if (menu != null)
                    {
                        menu.context.notifySuccess(UIKeys.GENERAL_FFMPEG_SEARCH_FOUND.format(path));
                    }
                }
                else if (menu != null)
                {
                    menu.context.notifyError(UIKeys.GENERAL_FFMPEG_SEARCH_NOT_FOUND);
                }
            });
        }, "BBS ffmpeg disk search").start();
    }

    public UIFFMpegOverlayPanel()
    {
        super(UIKeys.GENERAL_FFMPEG_TITLE);

        this.message = new UIText().textAnchorX(0.5F);
        this.message.relative(this.content).xy(UIConstants.SCROLL_PADDING, UIConstants.SCROLL_PADDING).w(1F, -UIConstants.SCROLL_PADDING * 2);

        this.download = new UIButton(UIKeys.GENERAL_DOWNLOAD, (b) -> this.attach(FFMpegInstaller.start()));
        this.settings = new UIButton(UIKeys.GENERAL_FFMPEG_SETTINGS, (b) -> this.openSettings());
        this.cancel = new UIButton(UIKeys.GENERAL_CANCEL, (b) -> this.cancelDownload());
        this.done = new UIButton(UIKeys.GENERAL_CLOSE, (b) -> this.close());

        this.buttons = UI.row();
        this.buttons.relative(this.content).x(0.5F).y(1F, -UIConstants.SCROLL_PADDING).w(1F, -UIConstants.SCROLL_PADDING * 2).h(20).anchor(0.5F, 1F);

        UIIcon guide = new UIIcon(Icons.HELP, (b) -> UIUtils.openWebLink(UIKeys.GENERAL_FFMPEG_ERROR_GUIDE_LINK.get()));

        guide.tooltip(UIKeys.GENERAL_FFMPEG_ERROR_GUIDE, Direction.LEFT);

        this.icons.add(guide);
        this.content.add(this.message, this.buttons);

        FFMpegInstaller running = FFMpegInstaller.getCurrent();

        if (running != null && !running.isFinished())
        {
            this.attach(running);
        }
        else
        {
            this.setIdle();
        }
    }

    @Override
    public void applyDefaultSize()
    {
        this.w(280);
    }

    @Override
    public void resize()
    {
        super.resize();

        this.fitMessageHeight(this.message);
    }

    private void setIdle()
    {
        boolean windows = OS.CURRENT == OS.WINDOWS;

        this.message.text(windows ? UIKeys.GENERAL_FFMPEG_DESCRIPTION : UIKeys.GENERAL_FFMPEG_DESCRIPTION_UNIX);

        if (windows)
        {
            this.setState(this.download, this.settings);
        }
        else
        {
            this.setState(this.settings);
        }
    }

    private void setState(UIButton... buttons)
    {
        this.buttons.removeAll();

        for (UIButton button : buttons)
        {
            this.buttons.add(button);
        }

        this.resize();
    }

    private void attach(FFMpegInstaller installer)
    {
        this.installer = installer;

        this.message.text(UIKeys.GENERAL_FFMPEG_DESCRIPTION);
        this.setState(this.cancel);
    }

    private void cancelDownload()
    {
        if (this.installer != null)
        {
            this.installer.cancel();

            this.installer = null;
        }

        this.setIdle();
    }

    private void openSettings()
    {
        UIContext context = this.getContext();
        UISettingsOverlayPanel panel = new UISettingsOverlayPanel();

        panel.showCategory("bbs", "video");

        this.close();

        UIOverlay.addOverlay(context, panel);
    }

    private void poll()
    {
        if (this.installer == null || !this.installer.isFinished())
        {
            return;
        }

        FFMpegInstaller installer = this.installer;

        this.installer = null;

        if (installer.getPhase() == FFMpegInstaller.Phase.DONE)
        {
            this.message.text(UIKeys.GENERAL_FFMPEG_SUCCESS);
            this.setState(this.done);
        }
        else
        {
            this.message.text(UIKeys.GENERAL_FFMPEG_FAILED.format(installer.getError().get()));
            this.setState(this.download, this.settings);
        }
    }

    @Override
    public void render(UIContext context)
    {
        this.poll();

        super.render(context);
    }
}
