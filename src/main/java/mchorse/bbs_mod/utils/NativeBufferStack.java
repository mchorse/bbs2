package mchorse.bbs_mod.utils;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;

public class NativeBufferStack implements AutoCloseable
{
    private final List<ByteBuffer> buffers = new ArrayList<>();

    public static NativeBufferStack stackPush()
    {
        return new NativeBufferStack();
    }

    public ByteBuffer malloc(int size)
    {
        ByteBuffer buffer = NativeBuffers.memAlloc(size);

        this.buffers.add(buffer);

        return buffer;
    }

    public IntBuffer mallocInt(int count)
    {
        return this.malloc(Math.multiplyExact(count, 4)).asIntBuffer();
    }

    public FloatBuffer mallocFloat(int count)
    {
        return this.malloc(Math.multiplyExact(count, 4)).asFloatBuffer();
    }

    @Override
    public void close()
    {
        for (ByteBuffer buffer : this.buffers)
        {
            NativeBuffers.memFree(buffer);
        }

        this.buffers.clear();
    }
}
