package mchorse.bbs_mod.ui.framework;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.importers.IImportPathProvider;
import mchorse.bbs_mod.importers.ImporterContext;
import mchorse.bbs_mod.importers.Importers;
import mchorse.bbs_mod.importers.types.IImporter;
import mchorse.bbs_mod.mixin.client.RenderTickCounterAccessor;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.utility.UIFFMpegOverlayPanel;
import mchorse.bbs_mod.ui.utils.IFileDropListener;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.utils.FFMpegUtils;
import mchorse.bbs_mod.client.BBSWorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import mchorse.bbs_mod.graphics.window.BBSInput;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class UIScreen extends Screen implements IFileDropListener
{
    private UIBaseMenu menu;
    private UIRenderingContext context;

    private int lastGuiScale;
    private boolean lastHudHidden;

    public static void open(UIBaseMenu menu)
    {
        Minecraft.getInstance().gui.setScreen(new UIScreen(Component.empty(), menu));
    }

    public static UIBaseMenu getCurrentMenu()
    {
        Screen currentScreen = Minecraft.getInstance().gui.screen();

        if (currentScreen instanceof UIScreen uiScreen)
        {
            return uiScreen.menu;
        }

        return null;
    }

    public UIScreen(Component title, UIBaseMenu menu)
    {
        super(title);

        this.menu = menu;
        this.context = new UIRenderingContext();

        this.menu.context.setup(this.context);
    }

    public UIBaseMenu getMenu()
    {
        return this.menu;
    }

    public void update()
    {
        this.menu.update();
    }

    public void renderInWorld(BBSWorldRenderContext context)
    {
        this.menu.renderInWorld(context);
    }

    @Override
    public void onFilesDrop(List<Path> paths)
    {
        super.onFilesDrop(paths);

        String[] filePaths = new String[paths.size()];
        int i = 0;

        for (Path path : paths)
        {
            filePaths[i] = path.toAbsolutePath().toString();

            i += 1;
        }

        this.acceptFilePaths(filePaths);
    }

    @Override
    public void removed()
    {
        this.menu.context.stopTextInput();
        Window.resetCursor();

        Minecraft.getInstance().options.guiScale().set(this.lastGuiScale);
        Minecraft.getInstance().resizeGui();

        super.removed();

        this.menu.onClose(null);

        if (this.menu.canHideHUD() && Minecraft.getInstance().gui.hud.isHidden() != this.lastHudHidden)
        {
            Minecraft.getInstance().gui.hud.toggle();
        }
    }

    @Override
    public void added()
    {
        this.lastGuiScale = Minecraft.getInstance().options.guiScale().get();
        this.lastHudHidden = Minecraft.getInstance().gui.hud.isHidden();

        Minecraft.getInstance().options.guiScale().set(BBSModClient.getGUIScale());
        Minecraft.getInstance().resizeGui();

        super.added();

        this.menu.onOpen(null);
        this.menu.context.updateTextInputFocus();

        if (this.menu.canHideHUD() && !Minecraft.getInstance().gui.hud.isHidden())
        {
            Minecraft.getInstance().gui.hud.toggle();
        }
    }

    @Override
    public boolean isPauseScreen()
    {
        return this.menu.canPause();
    }

    @Override
    protected void init()
    {
        super.init();

        this.menu.resize(this.width, this.height);
    }

    @Override
    public void resize(int width, int height)
    {
        super.resize(width, height);

        this.menu.resize(width, height);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        return this.menu.mouseClicked((int) event.x(), (int) event.y(), BBSInput.fromNativeMouseButton(event.button()));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount)
    {
        return this.menu.mouseScrolled((int) mouseX, (int) mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event)
    {
        return this.menu.mouseReleased((int) event.x(), (int) event.y(), BBSInput.fromNativeMouseButton(event.button()));
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        return this.menu.handleKey(BBSInput.fromNativeKey(event.key()), event.key(), BBSRendering.lastAction, event.modifiers());
    }

    @Override
    public boolean keyReleased(KeyEvent event)
    {
        return this.menu.handleKey(BBSInput.fromNativeKey(event.key()), event.key(), BBSInput.RELEASE, event.modifiers());
    }

    @Override
    public boolean charTyped(CharacterEvent event)
    {
        this.menu.handleTextInput(event.codepoint());

        return true;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta)
    {}

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta)
    {
        super.extractRenderState(context, mouseX, mouseY, delta);

        this.context.batcher.setContext(context);

        try
        {
            this.menu.context.setTransition(((RenderTickCounterAccessor) this.minecraft.getDeltaTracker()).bbs$getTickDelta());
            this.menu.renderMenu(this.context, mouseX, mouseY);
            this.menu.context.render.executeRunnables();
        }
        finally
        {
            this.context.batcher.close();
        }
    }

    @Override
    public void acceptFilePaths(String[] paths)
    {
        if (this.menu != null)
        {
            if (!FFMpegUtils.checkFFMPEG())
            {
                UIFFMpegOverlayPanel.open(this.menu.context);

                return;
            }

            File directory = null;
            boolean open = true;

            for (IImportPathProvider provider : this.menu.getRoot().getChildren(IImportPathProvider.class))
            {
                directory = provider.getImporterPath();

                if (directory != null)
                {
                    open = false;

                    break;
                }
            }

            List<File> files = new ArrayList<>();

            for (String path : paths)
            {
                File file = new File(path);

                if (file.exists())
                {
                    files.add(file);
                }
            }

            ImporterContext context = new ImporterContext(files, directory);

            for (IImporter importer : Importers.getImporters())
            {
                if (importer.canImport(context))
                {
                    importer.importFiles(context);

                    if (open)
                    {
                        UIUtils.openFolder(context.getDestination(importer));
                    }

                    this.menu.context.notifySuccess(UIKeys.IMPORTER_SUCCESS_NOTIFICATION.format(importer.getName()));

                    return;
                }
            }
        }
    }
}
