package mchorse.bbs_mod.ui.utility;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSResources;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.UISeparator;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIStatusLogOverlayPanel;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.resources.CDNAssetSyncService;
import net.minecraft.client.MinecraftClient;

import java.io.File;
import java.util.Arrays;
import java.util.List;

public class UIUtilityOverlayPanel extends UIOverlayPanel
{
    public Runnable callback;

    public UIScrollView view;

    /** Last content height the panel was fitted to, so {@link #resize()} only re-lays out on a change. */
    private int lastScrollSize = -1;

    public UIUtilityOverlayPanel(IKey title, Runnable callback)
    {
        super(title);

        this.callback = callback;

        this.view = UI.scrollView(0, 10, 140);
        this.view.full(this.content);

        this.addResourceRow(Icons.FOLDER, UIKeys.UTILITY_OPEN_GAME_FOLDER, BBSMod.getGameFolder(), null);
        this.addResourceRow(Icons.MATERIAL, UIKeys.UTILITY_RELOAD_TEXTURES, BBSMod.getAssetsPath("textures"), () ->
        {
            this.print("Reloading textures!");
            BBSModClient.getTextures().delete();
            this.close();
        });
        this.addResourceRow(Icons.POSE, UIKeys.UTILITY_OPEN_MODELS_FOLDER, BBSMod.getAssetsPath("models"), () ->
        {
            this.print("Reloading models");
            BBSModClient.getModels().reload();
            BBSModClient.getStructures().delete();
            this.close();
        });
        this.addResourceRow(Icons.SOUND, UIKeys.UTILITY_AUDIO, BBSMod.getAudioFolder(), () ->
        {
            this.print("Reloading sounds");
            BBSModClient.getSounds().deleteSounds();
            this.close();
        });
        this.addResourceRow(Icons.CAMERA, UIKeys.UTILITY_OPEN_SCREENSHOTS_FOLDER, BBSMod.getGamePath("config/bbs/screenshots"), null);
        this.addResourceRow(Icons.FILM, UIKeys.UTILITY_OPEN_MOVIES_FOLDER, BBSMod.getGamePath("config/bbs/movies"), null);

        UIButton defaultCommands = new UIButton(UIKeys.UTILITY_EXECUTE_DEFAULT_COMMANDS, (b) -> this.executeDefaultCommands());

        UIButton cdnDownload = new UIButton(UIKeys.GENERAL_DOWNLOAD, (b) ->
        {
            UIStatusLogOverlayPanel panel = new UIStatusLogOverlayPanel(UIKeys.CDN_DOWNLOADING_TITLE);

            UIOverlay.addOverlay(this.getContext(), panel);

            Thread thread = new Thread(() ->
            {
                BBSResources.stopWatchdog();

                try
                {
                    CDNAssetSyncService syncService = new CDNAssetSyncService(BBSSettings.cdnUrl.get(), BBSMod.getAssetsFolder().toPath(), (p) ->
                    {
                        MinecraftClient.getInstance().execute(() -> panel.list.add(new Pair<>(p.a.color, p.b)));
                    });

                    syncService.syncOnce();
                }
                catch (Exception e)
                {
                    e.printStackTrace();
                }

                BBSResources.setupWatchdog();
                
                MinecraftClient.getInstance().execute(() ->
                {
                    BBSModClient.getTextures().delete();
                    BBSModClient.getSounds().deleteSounds();
                    BBSModClient.getModels().reload();
                    BBSModClient.getStructures().delete();
                });
            }, "CDNDownloadThread");

            thread.start();
        });

        UIButton cdnUpload = new UIButton(UIKeys.GENERAL_UPLOAD, (b) ->
        {
            UIStatusLogOverlayPanel panel = new UIStatusLogOverlayPanel(UIKeys.CDN_UPLOADING_TITLE);

            UIOverlay.addOverlay(this.getContext(), panel);

            Thread thread = new Thread(() ->
            {
                try
                {
                    CDNAssetSyncService syncService = new CDNAssetSyncService(BBSSettings.cdnUrl.get(), BBSMod.getAssetsFolder().toPath(), (p) ->
                    {
                        MinecraftClient.getInstance().execute(() -> panel.list.add(new Pair<>(p.a.color, p.b)));
                    });

                    syncService.pushChangedFiles(BBSSettings.cdnToken.get());
                }
                catch (Exception e)
                {
                    e.printStackTrace();
                }
            }, "CDNUploadThread");

            thread.start();
        });

        this.view.add(defaultCommands.marginTop(5).marginBottom(5 + UIConstants.SECTION_GAP));
        this.view.add(UI.label(UIKeys.CDN).marginBottom(5), UI.row(cdnDownload, cdnUpload));
        this.content.add(this.view);
    }

    private void addResourceRow(Icon icon, IKey label, File folder, Runnable reload)
    {
        UIIcon section = new UIIcon(icon, null);
        UIElement openFolder = new UIElement().wh(20, 20);
        UIElement reloadResources = new UIElement().wh(20, 20);

        section.setEnabled(false);
        section.disabledColor = section.iconColor;

        if (folder != null)
        {
            openFolder = new UIIcon(Icons.FOLDER, (b) -> this.openFolder(folder)).tooltip(UIKeys.UTILITY_OPEN_FOLDER);
        }

        if (reload != null)
        {
            reloadResources = new UIIcon(Icons.REFRESH, (b) -> reload.run()).tooltip(UIKeys.UTILITY_RELOAD_LABEL);
        }

        if (!this.view.getChildren().isEmpty())
        {
            this.view.add(new UISeparator(Direction.RIGHT).h(1));
        }

        this.view.add(UI.row(0, 0, 20, section, UI.label(label, 20).labelAnchor(0F, 0.5F), reloadResources, openFolder));
    }

    private void executeDefaultCommands()
    {
        List<String> commands = Arrays.asList(
            "gamerule doDaylightCycle false",
            "gamerule doWeatherCycle false",
            "gamerule doWardenSpawning false",
            "gamerule doMobSpawning false",
            "gamerule doTraderSpawning false",
            "gamerule randomTickSpeed 3"
        );

        for (String command : commands)
        {
            MinecraftClient.getInstance().player.networkHandler.sendCommand(command);
        }
    }

    private void openFolder(File gameFolder)
    {
        gameFolder.mkdirs();

        UIUtils.openFolder(gameFolder);
    }

    private void print(String string)
    {
        int longest = 0;
        String[] splits = string.split("\n");

        for (String s : splits)
        {
            longest = Math.max(s.length(), longest);
        }

        String separator = StringUtils.repeat("-", longest);

        System.out.println(separator);

        for (String s : splits)
        {
            System.out.println(s);
        }

        System.out.println(separator);
    }

    @Override
    public void applyDefaultSize()
    {
        /* Starting size; resize() then grows the height to fit the content without scrolling. */
        this.w(240).h(160);
    }

    @Override
    public void resize()
    {
        super.resize();

        /* Fit the panel to its content so it doesn't scroll: title bar (20px) plus the scroll
         * view's full content height, whose own bottom padding (10px) becomes the margin below
         * the last widget. Only re-lay out when the content height actually changed, so this
         * doesn't loop even when the ideal height gets clamped by the screen. */
        int scrollSize = this.view.scroll.scrollSize;

        if (scrollSize > 0 && scrollSize != this.lastScrollSize)
        {
            this.lastScrollSize = scrollSize;
            this.h(scrollSize + 20);
            this.resize();
        }
    }

    @Override
    public void onClose()
    {
        super.onClose();

        if (this.callback != null)
        {
            this.callback.run();
        }
    }
}
