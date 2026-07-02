package mchorse.bbs_mod.utils.watchdog;

import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.win32.StdCallLibrary;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Locale;
import java.util.function.BiConsumer;

/**
 * Windows-only watch dog engine. ReadDirectoryChangesW can watch an entire subtree
 * through a single handle (the {@code bWatchSubtree} flag), unlike java.nio.file.WatchService,
 * which always opens one handle per folder regardless of platform. One handle per folder is
 * what makes Windows refuse to delete a watched folder that has sub-folders: deleting it has
 * to remove the children first, and every child's own open watch handle blocks that. Watching
 * only the root here keeps a single handle open, on the root folder itself, so nested folders
 * stay deletable while the watch dog is running.
 */
public class WindowsChangeJournalEngine implements IWatchDogEngine
{
    private static final int FILE_LIST_DIRECTORY = 0x0001;
    private static final int FILE_SHARE_READ = 0x00000001;
    private static final int FILE_SHARE_WRITE = 0x00000002;
    private static final int FILE_SHARE_DELETE = 0x00000004;
    private static final int OPEN_EXISTING = 3;
    private static final int FILE_FLAG_BACKUP_SEMANTICS = 0x02000000;

    private static final int FILE_NOTIFY_CHANGE_FILE_NAME = 0x00000001;
    private static final int FILE_NOTIFY_CHANGE_DIR_NAME = 0x00000002;
    private static final int FILE_NOTIFY_CHANGE_SIZE = 0x00000008;
    private static final int FILE_NOTIFY_CHANGE_LAST_WRITE = 0x00000010;

    private static final int FILE_ACTION_ADDED = 1;
    private static final int FILE_ACTION_REMOVED = 2;
    private static final int FILE_ACTION_MODIFIED = 3;
    private static final int FILE_ACTION_RENAMED_OLD_NAME = 4;
    private static final int FILE_ACTION_RENAMED_NEW_NAME = 5;

    private static final int THREAD_TERMINATE = 0x0001;
    private static final int ERROR_OPERATION_ABORTED = 995;
    private static final int ERROR_NOTIFY_ENUM_DIR = 1022;

    private static final int BUFFER_SIZE = 64 * 1024;

    private interface Kernel32 extends StdCallLibrary
    {
        Kernel32 INSTANCE = Native.load("kernel32", Kernel32.class);

        Pointer CreateFileW(WString lpFileName, int dwDesiredAccess, int dwShareMode,
            Pointer lpSecurityAttributes, int dwCreationDisposition, int dwFlagsAndAttributes, Pointer hTemplateFile);

        boolean ReadDirectoryChangesW(Pointer hDirectory, Pointer lpBuffer, int nBufferLength,
            boolean bWatchSubtree, int dwNotifyFilter, IntByReference lpBytesReturned,
            Pointer lpOverlapped, Pointer lpCompletionRoutine);

        boolean CloseHandle(Pointer hObject);

        boolean CancelSynchronousIo(Pointer hThread);

        Pointer OpenThread(int dwDesiredAccess, boolean bInheritHandle, int dwThreadId);

        int GetCurrentThreadId();
    }

    /* checked without touching the Kernel32 interface, so non-Windows JVMs never load it */
    public static boolean isSupported()
    {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");
    }

    private Path root;
    private Pointer directoryHandle;
    private Memory buffer;
    private int watchThreadId;
    private volatile boolean closed;

    @Override
    public void open(Path root, boolean onlyTop) throws IOException
    {
        /* native subtree watching can't be scoped to a single level, so onlyTop is ignored here */
        this.root = root;
        this.watchThreadId = Kernel32.INSTANCE.GetCurrentThreadId();
        this.buffer = new Memory(BUFFER_SIZE);

        this.directoryHandle = Kernel32.INSTANCE.CreateFileW(
            new WString(root.toString()),
            FILE_LIST_DIRECTORY,
            FILE_SHARE_READ | FILE_SHARE_WRITE | FILE_SHARE_DELETE,
            Pointer.NULL,
            OPEN_EXISTING,
            FILE_FLAG_BACKUP_SEMANTICS,
            Pointer.NULL
        );

        if (Pointer.nativeValue(this.directoryHandle) == -1L)
        {
            int error = Native.getLastError();

            this.directoryHandle = null;

            throw new IOException("Failed to open a directory handle for " + root + " (GetLastError = " + error + ")");
        }
    }

    @Override
    public boolean poll(BiConsumer<Path, WatchDogEvent> onEvent)
    {
        if (this.closed)
        {
            return false;
        }

        IntByReference bytesReturned = new IntByReference();

        boolean ok = Kernel32.INSTANCE.ReadDirectoryChangesW(
            this.directoryHandle,
            this.buffer,
            BUFFER_SIZE,
            true,
            FILE_NOTIFY_CHANGE_FILE_NAME | FILE_NOTIFY_CHANGE_DIR_NAME | FILE_NOTIFY_CHANGE_SIZE | FILE_NOTIFY_CHANGE_LAST_WRITE,
            bytesReturned,
            Pointer.NULL,
            Pointer.NULL
        );

        if (this.closed)
        {
            /* close() cancelled the call above, or ran right after it returned; either way, stop */
            return false;
        }

        if (!ok)
        {
            int error = Native.getLastError();

            if (error == ERROR_NOTIFY_ENUM_DIR)
            {
                /* too many changes happened at once for the buffer; some notifications were dropped */
                return true;
            }

            if (error != ERROR_OPERATION_ABORTED)
            {
                System.err.println("Watch dog native poll failed (GetLastError = " + error + ")");
            }

            return false;
        }

        int length = bytesReturned.getValue();

        if (length == 0)
        {
            /* buffer overflow can also surface as a successful call with nothing returned */
            return true;
        }

        int offset = 0;

        while (true)
        {
            int nextEntryOffset = this.buffer.getInt(offset);
            int action = this.buffer.getInt(offset + 4);
            int nameLength = this.buffer.getInt(offset + 8);
            String name = new String(this.buffer.getByteArray(offset + 12, nameLength), StandardCharsets.UTF_16LE);

            this.handleAction(action, this.root.resolve(name), onEvent);

            if (nextEntryOffset == 0)
            {
                break;
            }

            offset += nextEntryOffset;
        }

        return true;
    }

    private void handleAction(int action, Path file, BiConsumer<Path, WatchDogEvent> onEvent)
    {
        if (Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) && file.toFile().length() == 0)
        {
            return;
        }

        if (action == FILE_ACTION_ADDED || action == FILE_ACTION_RENAMED_NEW_NAME)
        {
            onEvent.accept(file, WatchDogEvent.CREATED);
        }
        else if (action == FILE_ACTION_REMOVED || action == FILE_ACTION_RENAMED_OLD_NAME)
        {
            onEvent.accept(file, WatchDogEvent.DELETED);
        }
        else if (action == FILE_ACTION_MODIFIED)
        {
            onEvent.accept(file, WatchDogEvent.MODIFIED);
        }
    }

    @Override
    public void close()
    {
        this.closed = true;

        try
        {
            Pointer threadHandle = Kernel32.INSTANCE.OpenThread(THREAD_TERMINATE, false, this.watchThreadId);

            if (threadHandle != null)
            {
                /* unblocks the synchronous ReadDirectoryChangesW call on the watch thread, if any is pending */
                Kernel32.INSTANCE.CancelSynchronousIo(threadHandle);
                Kernel32.INSTANCE.CloseHandle(threadHandle);
            }

            if (this.directoryHandle != null)
            {
                Kernel32.INSTANCE.CloseHandle(this.directoryHandle);
            }
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }
    }
}
