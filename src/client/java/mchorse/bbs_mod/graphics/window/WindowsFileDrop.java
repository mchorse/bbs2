package mchorse.bbs_mod.graphics.window;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.win32.StdCallLibrary;
import mchorse.bbs_mod.ui.utils.IFileDropListener;
import mchorse.bbs_mod.utils.OS;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;

/**
 * Windows-only file drag and drop for the LWJGL 2 window, which has no drop
 * event of its own. It subclasses the window procedure to catch WM_DROPFILES.
 */
public class WindowsFileDrop
{
    private static final int GWLP_WNDPROC = -4;
    private static final int WM_DROPFILES = 0x0233;
    private static final int DRAG_QUERY_COUNT = 0xFFFFFFFF;

    private static final User32 USER32 = OS.CURRENT == OS.WINDOWS ? (User32) Native.loadLibrary("user32", User32.class) : null;
    private static final Shell32 SHELL32 = OS.CURRENT == OS.WINDOWS ? (Shell32) Native.loadLibrary("shell32", Shell32.class) : null;

    /* Must stay strongly referenced, or the GC frees the native callback while Windows still calls it */
    private static final WindowProc PROCEDURE = WindowsFileDrop::handle;

    private static final List<String> pending = new ArrayList<>();

    private static long window;
    private static Pointer previous;

    /**
     * Installs the hook on the current window (again, if LWJGL recreated it), and
     * passes dropped files to the open screen. Must run on the main thread.
     */
    public static void update()
    {
        if (USER32 == null)
        {
            return;
        }

        long handle = GameWindow.get().getHandle();

        if (handle != 0L && handle != window)
        {
            install(handle);
        }

        if (!pending.isEmpty())
        {
            String[] paths = pending.toArray(new String[0]);

            pending.clear();

            if (Minecraft.getMinecraft().currentScreen instanceof IFileDropListener listener)
            {
                listener.acceptFilePaths(paths);
            }
        }
    }

    private static void install(long handle)
    {
        Pointer hwnd = new Pointer(handle);

        previous = Native.POINTER_SIZE == 8 ? USER32.SetWindowLongPtrW(hwnd, GWLP_WNDPROC, PROCEDURE) : USER32.SetWindowLongW(hwnd, GWLP_WNDPROC, PROCEDURE);
        window = handle;

        SHELL32.DragAcceptFiles(hwnd, true);
    }

    private static Pointer handle(Pointer hwnd, int message, Pointer wParam, Pointer lParam)
    {
        if (message == WM_DROPFILES)
        {
            int count = SHELL32.DragQueryFileW(wParam, DRAG_QUERY_COUNT, null, 0);

            for (int i = 0; i < count; i++)
            {
                char[] buffer = new char[SHELL32.DragQueryFileW(wParam, i, null, 0) + 1];

                SHELL32.DragQueryFileW(wParam, i, buffer, buffer.length);
                pending.add(Native.toString(buffer));
            }

            SHELL32.DragFinish(wParam);

            return Pointer.NULL;
        }

        return USER32.CallWindowProcW(previous, hwnd, message, wParam, lParam);
    }

    private interface WindowProc extends StdCallLibrary.StdCallCallback
    {
        Pointer callback(Pointer hwnd, int message, Pointer wParam, Pointer lParam);
    }

    private interface User32 extends StdCallLibrary
    {
        Pointer SetWindowLongPtrW(Pointer window, int index, WindowProc procedure);

        Pointer SetWindowLongW(Pointer window, int index, WindowProc procedure);

        Pointer CallWindowProcW(Pointer procedure, Pointer window, int message, Pointer wParam, Pointer lParam);
    }

    private interface Shell32 extends StdCallLibrary
    {
        void DragAcceptFiles(Pointer window, boolean accept);

        int DragQueryFileW(Pointer drop, int index, char[] buffer, int size);

        void DragFinish(Pointer drop);
    }
}
