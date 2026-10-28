package mchorse.bbs_mod.ui.framework;

import net.minecraft.util.text.TextComponentString;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.graphics.AlphaState;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.importers.IImportPathProvider;
import mchorse.bbs_mod.importers.ImporterContext;
import mchorse.bbs_mod.importers.Importers;
import mchorse.bbs_mod.importers.types.IImporter;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.utility.UIFFMpegOverlayPanel;
import mchorse.bbs_mod.ui.utils.IFileDropListener;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.utils.FFMpegUtils;
import mchorse.bbs_mod.client.WorldRenderContext;
import net.minecraft.client.Minecraft;
import mchorse.bbs_mod.graphics.DrawContext;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.text.ITextComponent;
import mchorse.bbs_mod.graphics.window.Input;

import java.io.File;
import java.io.IOException;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import java.util.ArrayList;
import java.util.List;

public class UIScreen extends GuiScreen implements IFileDropListener
{
    private UIBaseMenu menu;
    private UIRenderingContext context;

    private int lastGuiScale;
    private boolean lastHideHUD;
    private boolean opened;
    private boolean menuOpened;

    public static void open(UIBaseMenu menu)
    {
        Minecraft.getMinecraft().displayGuiScreen(new UIScreen(new TextComponentString(""), menu));
    }

    public static UIBaseMenu getCurrentMenu()
    {
        GuiScreen currentScreen = Minecraft.getMinecraft().currentScreen;

        if (currentScreen instanceof UIScreen uiScreen)
        {
            return uiScreen.menu;
        }

        return null;
    }

    public UIScreen(ITextComponent title, UIBaseMenu menu)
    {
        Minecraft mc = Minecraft.getMinecraft();

        this.menu = menu;
        this.context = new UIRenderingContext(new DrawContext(mc));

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

    public void renderInWorld(WorldRenderContext context)
    {
        this.menu.renderInWorld(context);
    }

    @Override
    public void onGuiClosed()
    {
        Window.resetCursor();
        Keyboard.enableRepeatEvents(false);
        this.mc.gameSettings.guiScale = this.lastGuiScale;
        this.mc.gameSettings.hideGUI = this.lastHideHUD;
        this.opened = false;
        this.menuOpened = false;
        this.menu.onClose(null);
    }

    @Override
    public boolean doesGuiPauseGame()
    {
        return this.menu.canPause();
    }

    @Override
    public void setWorldAndResolution(Minecraft client, int width, int height)
    {
        if (!this.opened)
        {
            this.opened = true;
            this.lastGuiScale = client.gameSettings.guiScale;
            this.lastHideHUD = client.gameSettings.hideGUI;
            client.gameSettings.guiScale = BBSModClient.getGUIScale();
            Keyboard.enableRepeatEvents(true);
        }

        ScaledResolution resolution = new ScaledResolution(client);

        super.setWorldAndResolution(client, resolution.getScaledWidth(), resolution.getScaledHeight());
    }

    @Override
    public void initGui()
    {
        if (!this.menuOpened)
        {
            this.menuOpened = true;
            this.menu.onOpen(null);
        }

        if (this.menu.canHideHUD())
        {
            this.mc.gameSettings.hideGUI = true;
        }

        this.menu.resize(this.width, this.height);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button)
    {
        this.menu.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int button)
    {
        this.menu.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void handleMouseInput() throws IOException
    {
        super.handleMouseInput();

        int wheel = Mouse.getEventDWheel();

        if (wheel != 0)
        {
            Window.setVerticalScroll(Integer.signum(wheel));
            int x = Mouse.getEventX() * this.width / this.mc.displayWidth;
            int y = this.height - Mouse.getEventY() * this.height / this.mc.displayHeight - 1;

            this.menu.mouseScrolled(x, y, 0D, Math.signum(wheel));
        }
    }

    @Override
    public void handleKeyboardInput()
    {
        int nativeKey = Keyboard.getEventKey();
        int key = Input.fromNativeKey(nativeKey);
        int action = Keyboard.getEventKeyState() ? (Keyboard.isRepeatEvent() ? Input.REPEAT : Input.PRESS) : Input.RELEASE;
        int modifiers = Input.getModifiers();

        BBSRendering.lastAction = action;
        this.menu.handleKey(key, nativeKey, action, modifiers);

        char character = Keyboard.getEventCharacter();

        if ((Keyboard.getEventKeyState() || nativeKey == 0) && character >= 32 && character != 127 && (modifiers & (Input.MOD_CONTROL | Input.MOD_ALT | Input.MOD_SUPER)) == 0)
        {
            this.menu.handleTextInput(character);
        }

        this.mc.dispatchKeypresses();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float delta)
    {
        try (AlphaState alpha = new AlphaState())
        {
            GlStateManager.disableAlpha();

            /* delta is getTickLength(), the frame duration in ticks, not the partial tick */
            this.menu.context.setTransition(this.mc.getRenderPartialTicks());
            this.menu.renderMenu(this.context, mouseX, mouseY);
            this.menu.context.render.executeRunnables();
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
