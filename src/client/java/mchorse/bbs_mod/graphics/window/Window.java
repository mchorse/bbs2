package mchorse.bbs_mod.graphics.window;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorType;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import mchorse.bbs_mod.data.DataParser;
import mchorse.bbs_mod.data.DataToString;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.InputQuirks;
import org.joml.Vector2d;
import org.joml.Vector2f;
import org.lwjgl.sdl.SDLKeyboard;
import org.lwjgl.sdl.SDLMouse;
import org.lwjgl.system.MemoryStack;

import java.nio.FloatBuffer;

public class Window
{
    private static int verticalScroll;
    private static long lastScroll;

    public static long getWindow()
    {
        return Minecraft.getInstance().getWindow().handle();
    }

    public static void setVerticalScroll(int scroll)
    {
        verticalScroll = scroll;
        lastScroll = System.currentTimeMillis();
    }

    public static int getVerticalScroll()
    {
        if (lastScroll + 5 < System.currentTimeMillis())
        {
            return 0;
        }

        return verticalScroll;
    }

    public static boolean isMouseButtonPressed(int mouse)
    {
        int button = BBSInput.toNativeMouseButton(mouse);

        return button != 0 && (SDLMouse.SDL_GetMouseState(null, null) & (1 << (button - 1))) != 0;
    }

    public static boolean isCtrlPressed()
    {
        return (SDLKeyboard.SDL_GetModState() & InputQuirks.EDIT_SHORTCUT_KEY_MODIFIER) != 0;
    }

    public static boolean isShiftPressed()
    {
        return (SDLKeyboard.SDL_GetModState() & InputConstants.MOD_SHIFT) != 0;
    }

    public static boolean isAltPressed()
    {
        return (SDLKeyboard.SDL_GetModState() & InputConstants.MOD_ALT) != 0;
    }

    public static boolean isKeyPressed(int key)
    {
        int scancode = BBSInput.toNativeKey(key);

        return scancode != 0 && InputConstants.isKeyDown(scancode);
    }

    public static String getClipboard()
    {
        return Minecraft.getInstance().keyboardHandler.getClipboard();
    }

    public static MapType getClipboardMap()
    {
        BaseType data = parseClipboard(getClipboard());

        return data instanceof MapType map ? map : null;
    }

    /**
     * Get a data map from clipboard with verification key.
     */
    public static MapType getClipboardMap(String verificationKey)
    {
        MapType data = getClipboardMap();

        return data != null && data.getBool(verificationKey) ? data : null;
    }

    public static ListType getClipboardList()
    {
        BaseType data = parseClipboard(getClipboard());

        return data instanceof ListType list ? list : null;
    }

    private static BaseType parseClipboard(String text)
    {
        try
        {
            return text == null ? null : DataParser.parse(text);
        }
        catch (RuntimeException e)
        {
            return null;
        }
    }

    public static void setClipboard(String string)
    {
        Minecraft.getInstance().keyboardHandler.setClipboard(string);
    }

    public static void setClipboard(BaseType data)
    {
        if (data != null)
        {
            setClipboard(DataToString.toString(data, true));
        }
    }

    /**
     * Save given data to clipboard with a verification key that could be
     * used in {@link #getClipboardMap(String)} to decode data.
     */
    public static void setClipboard(MapType data, String verificationKey)
    {
        if (data != null)
        {
            data.putBool(verificationKey, true);
        }

        setClipboard(data);
    }

    public static void moveCursor(double x, double y)
    {
        SDLMouse.SDL_WarpMouseInWindow(getWindow(), (float) x, (float) y);
    }

    public static Vector2d getCursor()
    {
        try (MemoryStack stack = MemoryStack.stackPush())
        {
            FloatBuffer x = stack.mallocFloat(1);
            FloatBuffer y = stack.mallocFloat(1);

            SDLMouse.SDL_GetMouseState(x, y);

            return new Vector2d(x.get(0), y.get(0));
        }
    }

    public static double getCursorX()
    {
        try (MemoryStack stack = MemoryStack.stackPush())
        {
            FloatBuffer x = stack.mallocFloat(1);

            SDLMouse.SDL_GetMouseState(x, null);

            return x.get(0);
        }
    }

    public static void setCursorDisabled(boolean disabled)
    {
        long window = getWindow();

        if (SDLMouse.SDL_GetWindowRelativeMouseMode(window) != disabled)
        {
            SDLMouse.SDL_SetWindowRelativeMouseMode(window, disabled);
            SDLMouse.SDL_GetRelativeMouseState(null, null);
        }
    }

    public static void consumeMouseDelta(Vector2f delta)
    {
        try (MemoryStack stack = MemoryStack.stackPush())
        {
            FloatBuffer x = stack.mallocFloat(1);
            FloatBuffer y = stack.mallocFloat(1);

            SDLMouse.SDL_GetRelativeMouseState(x, y);

            if (Minecraft.getInstance().isWindowActive() && SDLMouse.SDL_GetWindowRelativeMouseMode(getWindow()))
            {
                delta.set(x.get(0), y.get(0));
            }
            else
            {
                delta.zero();
            }
        }
    }

    public static CursorType getStandardCursor(int shape)
    {
        return switch (shape)
        {
            case BBSInput.IBEAM_CURSOR -> CursorTypes.IBEAM;
            case BBSInput.CROSSHAIR_CURSOR -> CursorTypes.CROSSHAIR;
            case BBSInput.HAND_CURSOR -> CursorTypes.POINTING_HAND;
            case BBSInput.HRESIZE_CURSOR -> CursorTypes.RESIZE_EW;
            case BBSInput.VRESIZE_CURSOR -> CursorTypes.RESIZE_NS;
            default -> CursorTypes.ARROW;
        };
    }

    public static void setStandardCursor(int shape)
    {
        if (SDLMouse.SDL_GetWindowRelativeMouseMode(getWindow()))
        {
            return;
        }

        Minecraft.getInstance().getWindow().selectCursor(getStandardCursor(shape));
    }

    public static void resetCursor()
    {
        setStandardCursor(BBSInput.ARROW_CURSOR);
    }
}
