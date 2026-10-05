package mchorse.bbs_mod.utils;

import com.sun.jna.Native;
import com.sun.jna.Pointer;

import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public class NativeBuffers
{
    public static final long NULL = 0L;

    private static final Set<Long> ALLOCATIONS = Collections.synchronizedSet(new HashSet<>());

    public static ByteBuffer memAlloc(int size)
    {
        if (size < 0)
        {
            throw new IllegalArgumentException("Negative buffer size: " + size);
        }

        long address = Native.malloc(Math.max(size, 1));

        if (address == 0L)
        {
            throw new OutOfMemoryError("Cannot allocate " + size + " bytes");
        }

        ALLOCATIONS.add(address);

        return memByteBuffer(address, size);
    }

    public static FloatBuffer memAllocFloat(int size)
    {
        return memAlloc(Math.multiplyExact(size, 4)).asFloatBuffer();
    }

    public static ShortBuffer memAllocShort(int size)
    {
        return memAlloc(Math.multiplyExact(size, 2)).asShortBuffer();
    }

    public static ByteBuffer memByteBuffer(long address, int size)
    {
        return new Pointer(address).getByteBuffer(0L, size).order(ByteOrder.nativeOrder());
    }

    public static IntBuffer memIntBuffer(long address, int size)
    {
        return memByteBuffer(address, Math.multiplyExact(size, 4)).asIntBuffer();
    }

    public static long memAddress(Buffer buffer)
    {
        return memAddress(buffer, buffer.position());
    }

    public static long memAddress(Buffer buffer, int position)
    {
        int stride = buffer instanceof ByteBuffer ? 1 : buffer instanceof ShortBuffer ? 2 : buffer instanceof IntBuffer || buffer instanceof FloatBuffer ? 4 : 8;

        return Pointer.nativeValue(Native.getDirectBufferPointer(buffer)) + (long) position * stride;
    }

    public static void memFree(Buffer buffer)
    {
        if (buffer != null)
        {
            long address = Pointer.nativeValue(Native.getDirectBufferPointer(buffer));

            if (ALLOCATIONS.remove(address))
            {
                Native.free(address);
            }
        }
    }

    public static void memCopy(long source, long destination, long bytes)
    {
        while (bytes > 0L)
        {
            int length = (int) Math.min(bytes, Integer.MAX_VALUE);

            memByteBuffer(destination, length).put(memByteBuffer(source, length));

            source += length;
            destination += length;
            bytes -= length;
        }
    }
}
