package mchorse.bbs_mod.graphics;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.GpuQueryPool;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import org.lwjgl.PointerBuffer;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class BBSResumableRenderPass implements RenderPass
{
    private final Supplier<RenderPass> reopen;
    private final Map<String, Consumer<RenderPass>> uniforms = new LinkedHashMap<>();
    private final Map<Integer, GpuBufferSlice> vertices = new LinkedHashMap<>();
    private final List<Supplier<String>> debugGroups = new ArrayList<>();
    protected RenderPass delegate;
    private CompiledRenderPipeline pipeline;
    private GpuBuffer indices;
    private IndexType indexType;
    private ByteBuffer constants;
    private int[] scissor;

    public BBSResumableRenderPass(RenderPass delegate, Supplier<RenderPass> reopen)
    {
        this.delegate = delegate;
        this.reopen = reopen;
    }

    public void suspend(Runnable render)
    {
        for (int i = this.debugGroups.size() - 1; i >= 0; i--)
        {
            this.delegate.popDebugGroup();
        }

        this.delegate.close();
        this.delegate = null;

        try
        {
            render.run();
        }
        finally
        {
            this.delegate = this.reopen.get();
            this.restore();
        }
    }

    protected void restore()
    {
        for (Supplier<String> group : this.debugGroups)
        {
            this.delegate.pushDebugGroup(group);
        }

        if (this.pipeline != null) this.delegate.setPipeline(this.pipeline);

        for (Consumer<RenderPass> uniform : this.uniforms.values())
        {
            uniform.accept(this.delegate);
        }

        for (Map.Entry<Integer, GpuBufferSlice> vertex : this.vertices.entrySet())
        {
            this.delegate.setVertexBuffer(vertex.getKey(), vertex.getValue());
        }

        if (this.indices != null) this.delegate.setIndexBuffer(this.indices, this.indexType);
        if (this.constants != null) this.delegate.pushConstants(this.constants.duplicate());
        if (this.scissor != null) this.delegate.enableScissor(this.scissor[0], this.scissor[1], this.scissor[2], this.scissor[3]);
    }

    @Override
    public void pushDebugGroup(Supplier<String> label)
    {
        this.debugGroups.add(label);
        this.delegate.pushDebugGroup(label);
    }

    @Override
    public void popDebugGroup()
    {
        this.delegate.popDebugGroup();
        this.debugGroups.removeLast();
    }

    @Override
    public void writeTimestamp(GpuQueryPool pool, int index)
    {
        this.delegate.writeTimestamp(pool, index);
    }

    @Override
    public void setPipeline(CompiledRenderPipeline pipeline)
    {
        this.pipeline = pipeline;
        this.delegate.setPipeline(pipeline);
    }

    @Override
    public void setUniform(String name, GpuTextureView view, GpuSampler sampler)
    {
        this.uniforms.put(name, (RenderPass pass) -> pass.setUniform(name, view, sampler));
        this.delegate.setUniform(name, view, sampler);
    }

    @Override
    public void setUniform(String name, GpuBuffer buffer)
    {
        this.uniforms.put(name, (RenderPass pass) -> pass.setUniform(name, buffer));
        this.delegate.setUniform(name, buffer);
    }

    @Override
    public void setUniform(String name, GpuBufferSlice slice)
    {
        this.uniforms.put(name, (RenderPass pass) -> pass.setUniform(name, slice));
        this.delegate.setUniform(name, slice);
    }

    @Override
    public void pushConstants(ByteBuffer data)
    {
        if (this.constants == null || this.constants.capacity() < data.remaining())
        {
            this.constants = ByteBuffer.allocateDirect(data.remaining());
        }

        this.constants.clear().order(data.order());
        this.constants.put(data.duplicate()).flip();
        this.delegate.pushConstants(this.constants.duplicate());
    }

    @Override
    public void enableScissor(int x, int y, int width, int height)
    {
        this.scissor = new int[] {x, y, width, height};
        this.delegate.enableScissor(x, y, width, height);
    }

    @Override
    public void disableScissor()
    {
        this.scissor = null;
        this.delegate.disableScissor();
    }

    @Override
    public void setVertexBuffer(int slot, GpuBufferSlice slice)
    {
        this.vertices.put(slot, slice);
        this.delegate.setVertexBuffer(slot, slice);
    }

    @Override
    public void setIndexBuffer(GpuBuffer buffer, IndexType type)
    {
        this.indices = buffer;
        this.indexType = type;
        this.delegate.setIndexBuffer(buffer, type);
    }

    @Override
    public void drawIndexed(int count, int instances, int first, int base, int firstInstance)
    {
        this.delegate.drawIndexed(count, instances, first, base, firstInstance);
    }

    @Override
    public void multiDrawIndexed(IntBuffer data, int offset, int count, int stride)
    {
        this.delegate.multiDrawIndexed(data, offset, count, stride);
    }

    @Override
    public void multiDrawIndexed(PointerBuffer offsets, IntBuffer counts, IntBuffer bases, int size)
    {
        this.delegate.multiDrawIndexed(offsets, counts, bases, size);
    }

    @Override
    public void drawIndexedIndirect(GpuBufferSlice data, int count)
    {
        this.delegate.drawIndexedIndirect(data, count);
    }

    @Override
    public <T> void drawMultipleIndexed(Collection<RenderPass.Draw<T>> draws, GpuBuffer buffer, IndexType type, Collection<String> uniforms, T argument)
    {
        this.delegate.drawMultipleIndexed(draws, buffer, type, uniforms, argument);
    }

    @Override
    public void draw(int count, int instances, int first, int firstInstance)
    {
        this.delegate.draw(count, instances, first, firstInstance);
    }

    @Override
    public void multiDraw(IntBuffer data, int offset, int count, int stride)
    {
        this.delegate.multiDraw(data, offset, count, stride);
    }

    @Override
    public void multiDraw(IntBuffer first, IntBuffer counts, int size)
    {
        this.delegate.multiDraw(first, counts, size);
    }

    @Override
    public void drawIndirect(GpuBufferSlice data, int count)
    {
        this.delegate.drawIndirect(data, count);
    }

    @Override
    public void close()
    {
        if (this.delegate != null)
        {
            this.delegate.close();
            this.delegate = null;
        }
    }
}
