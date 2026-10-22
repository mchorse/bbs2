package mchorse.bbs_mod.graphics.window;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.win32.StdCallLibrary;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.utils.OS;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.LWJGLException;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.DisplayMode;

import java.lang.reflect.Field;

public class GameWindow
{
    private static final GameWindow INSTANCE = new GameWindow();
    private static final User32 USER32 = OS.CURRENT == OS.WINDOWS ? (User32) Native.loadLibrary("user32", User32.class) : null;

    public static GameWindow get()
    {
        return INSTANCE;
    }

    public long getHandle()
    {
        if (USER32 != null && Display.isCreated())
        {
            try
            {
                Field implementation = Display.class.getDeclaredField("display_impl");

                implementation.setAccessible(true);

                Object display = implementation.get(null);
                Field handle = display.getClass().getDeclaredField("hwnd");

                handle.setAccessible(true);

                return handle.getLong(display);
            }
            catch (ReflectiveOperationException e)
            {
                throw new IllegalStateException("Cannot access the Minecraft window", e);
            }
        }

        return 0L;
    }

    public int getWidth()
    {
        return BBSRendering.canReplaceFramebuffer() ? BBSRendering.getVideoWidth() : Display.getWidth();
    }

    public int getHeight()
    {
        return BBSRendering.canReplaceFramebuffer() ? BBSRendering.getVideoHeight() : Display.getHeight();
    }

    public int getFramebufferWidth()
    {
        return BBSRendering.canReplaceFramebuffer() ? BBSRendering.getRenderWidth() : Minecraft.getMinecraft().displayWidth;
    }

    public int getFramebufferHeight()
    {
        return BBSRendering.canReplaceFramebuffer() ? BBSRendering.getRenderHeight() : Minecraft.getMinecraft().displayHeight;
    }

    public double getScaleFactor()
    {
        return new ScaledResolution(Minecraft.getMinecraft()).getScaleFactor();
    }

    public int getScaledWidth()
    {
        return (int) Math.ceil(this.getFramebufferWidth() / this.getScaleFactor());
    }

    public int getScaledHeight()
    {
        return (int) Math.ceil(this.getFramebufferHeight() / this.getScaleFactor());
    }

    public void setWindowedSize(int width, int height)
    {
        try
        {
            Display.setDisplayMode(new DisplayMode(Math.max(2, width), Math.max(2, height)));
            Minecraft.getMinecraft().resize(width, height);
        }
        catch (LWJGLException e)
        {
            throw new IllegalStateException("Cannot resize the Minecraft window", e);
        }
    }

    public boolean isMaximized()
    {
        return USER32 != null && USER32.IsZoomed(new Pointer(this.getHandle()));
    }

    public void setMaximized(boolean maximized)
    {
        if (USER32 != null)
        {
            USER32.ShowWindow(new Pointer(this.getHandle()), maximized ? 3 : 9);
        }
    }

    private interface User32 extends StdCallLibrary
    {
        boolean IsZoomed(Pointer window);

        boolean ShowWindow(Pointer window, int command);
    }
}
