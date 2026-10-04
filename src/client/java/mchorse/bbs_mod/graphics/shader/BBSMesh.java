package mchorse.bbs_mod.graphics.shader;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.mojang.renderpearl.api.vertex.VertexFormatElement;
import com.mojang.renderpearl.api.buffers.TransientMemory;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.util.TextureViewAndSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import mchorse.bbs_mod.graphics.BBSRenderCommand;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import mchorse.bbs_mod.graphics.BBSTransparency;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.joml.Matrix4fc;
import org.joml.Matrix4fStack;

import java.nio.ByteBuffer;
import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class BBSMesh implements BBSRenderCommand
{
    private static Adapter adapter;
    private static int modelViewOverrides;

    final BBSGeometry geometry;
    final List<VertexFormat> formats;
    final byte[] instanceData;
    final int first;
    final int count;
    final MeshData.DrawState meshState;
    final BBSShader shader;
    final BBSShader.DrawState drawState;
    final BBSShader.Parameters parameters;
    private final Map<String, TextureViewAndSampler> samplers;

    public static void setAdapter(Adapter adapter)
    {
        BBSMesh.adapter = adapter;
    }

    public static boolean hasModelViewOverride()
    {
        return modelViewOverrides > 0;
    }

    public BBSMesh(MeshData mesh, BBSShader shader, BBSShader.DrawState drawState, Map<String, TextureViewAndSampler> samplers)
    {
        this(new BBSGeometry(mesh, false), shader, drawState, samplers);
    }

    public BBSMesh(MeshData mesh, BBSShader shader, BBSShader.DrawState drawState, Map<String, TextureViewAndSampler> samplers, Set<String> deferredSamplers)
    {
        this(new BBSGeometry(mesh, false), shader, drawState, samplers, null, null, 0, mesh.drawState().vertexCount(), deferredSamplers);
    }

    public BBSMesh(BBSGeometry geometry, BBSShader shader, BBSShader.DrawState drawState, Map<String, TextureViewAndSampler> samplers)
    {
        this(geometry, shader, drawState, samplers, null, null, 0, geometry.getState().vertexCount());
    }

    public BBSMesh(BBSGeometry geometry, BBSShader shader, BBSShader.DrawState drawState, Map<String, TextureViewAndSampler> samplers, VertexFormat instanceFormat, ByteBuffer instanceData, int first, int count)
    {
        this(geometry, shader, drawState, samplers, instanceFormat, instanceData, first, count, Set.of());
    }

    private BBSMesh(BBSGeometry geometry, BBSShader shader, BBSShader.DrawState drawState, Map<String, TextureViewAndSampler> samplers, VertexFormat instanceFormat, ByteBuffer instanceData, int first, int count, Set<String> deferredSamplers)
    {
        this.geometry = geometry;
        this.meshState = geometry.getState();
        this.formats = instanceFormat == null ? List.of(this.meshState.format()) : List.of(this.meshState.format(), instanceFormat);
        this.instanceData = instanceData == null ? null : new byte[instanceData.remaining()];
        this.first = first;
        this.count = count;

        if (first < 0 || count < 0 || first > this.meshState.vertexCount() - count || this.meshState.primitiveTopology() != drawState.topology())
        {
            throw new IllegalArgumentException("Invalid mesh draw range or topology");
        }

        if (geometry.hasIndices() && (first != 0 || count != this.meshState.vertexCount()))
        {
            throw new IllegalArgumentException("Indexed meshes require the complete vertex range");
        }

        if (instanceFormat != null)
        {
            if (instanceFormat.getStepRate() != 1 || this.instanceData == null || this.instanceData.length != instanceFormat.getVertexSize())
            {
                throw new IllegalArgumentException("Mesh requires exactly one instance of its per-draw attributes");
            }

            instanceData.duplicate().get(this.instanceData);
        }
        else if (this.instanceData != null)
        {
            throw new IllegalArgumentException("Instance data requires an instance format");
        }

        Set<String> attributes = new HashSet<>();

        for (VertexFormat format : this.formats)
        {
            for (VertexFormatElement element : format.getElements())
            {
                if (!attributes.add(element.name()))
                {
                    throw new IllegalArgumentException("Duplicate vertex attribute: " + element.name());
                }
            }
        }

        for (VertexFormatElement element : shader.getVertexFormat().getElements())
        {
            if (!attributes.contains(element.name()))
            {
                throw new IllegalArgumentException("Mesh is missing " + element.name() + " for shader " + shader.getId());
            }
        }

        this.shader = shader;
        this.drawState = drawState;
        this.parameters = shader.snapshot();
        this.samplers = Map.copyOf(samplers);

        Set<String> bindings = new HashSet<>(this.samplers.keySet());

        bindings.addAll(deferredSamplers);

        if (!bindings.containsAll(shader.getSamplers()) || !shader.getSamplers().containsAll(deferredSamplers))
        {
            throw new IllegalArgumentException("Missing texture bindings for shader " + shader.getId());
        }
    }

    private BBSMesh(BBSMesh source, BBSShader.Parameters parameters)
    {
        this.geometry = source.geometry;
        this.formats = source.formats;
        this.instanceData = source.instanceData;
        this.first = source.first;
        this.count = source.count;
        this.meshState = source.meshState;
        this.shader = source.shader;
        this.drawState = source.drawState;
        this.parameters = parameters;
        this.samplers = source.samplers;
    }

    @Override
    public BBSMesh transform(Matrix4fc projection, Matrix4fc modelView)
    {
        return new BBSMesh(this, this.shader.transform(this.parameters, projection, modelView));
    }

    public boolean shouldRender()
    {
        return BBSTransparency.shouldRender(this.drawState);
    }

    @Override
    public void render(CommandEncoder encoder, GpuTextureView color, GpuTextureView depth, ScreenRectangle scissor)
    {
        BBSRenderContext.renderMeshes(List.of(this), encoder, color, depth, scissor);
    }

    public Prepared prepare(CommandEncoder encoder)
    {
        return this.prepare(encoder, Map.of());
    }

    public Prepared prepare(CommandEncoder encoder, Map<String, TextureViewAndSampler> overrides)
    {
        Map<String, TextureViewAndSampler> samplers = new HashMap<>(this.samplers);

        samplers.putAll(overrides);

        if (!samplers.keySet().containsAll(this.shader.getSamplers()))
        {
            throw new IllegalStateException("Deferred texture bindings are missing for shader " + this.shader.getId());
        }

        samplers = Map.copyOf(samplers);

        if (this.meshState.indexCount() == 0 || this.count == 0)
        {
            return new Prepared(null, null, null, null, this.meshState, samplers, null, this.first, 0);
        }

        if (adapter != null)
        {
            Prepared prepared = adapter.prepare(this, encoder, samplers);

            if (prepared != null)
            {
                return prepared;
            }
        }

        TransientMemory memory = encoder.transientMemory();
        BBSGeometry.Buffers buffers = this.geometry.prepare(encoder);

        GpuBufferSlice instance = null;

        if (this.instanceData != null)
        {
            ByteBuffer data = memory.allocateCpu(this.instanceData.length, 4L);

            data.put(this.instanceData).flip();
            instance = memory.uploadGpu(data, 4L, GpuBuffer.USAGE_VERTEX);
        }

        long alignment = RenderSystem.getDevice().getDeviceInfo().limits().minUniformOffsetAlignment();
        GpuBufferSlice uniforms = this.parameters.data().hasRemaining() ? this.parameters.upload(memory, alignment) : null;
        CompiledRenderPipeline pipeline = RenderSystem.getCompiledPipeline(BBSTransparency.pipeline(this.shader.pipeline(this.drawState, this.formats)));

        return new Prepared(pipeline, buffers.vertices(), buffers.indices(), uniforms, this.meshState, samplers, instance, this.first, this.count);
    }

    public interface Adapter
    {
        Prepared prepare(BBSMesh mesh, CommandEncoder encoder, Map<String, TextureViewAndSampler> samplers);
    }

    public record Prepared(CompiledRenderPipeline pipeline, GpuBufferSlice vertices, GpuBufferSlice indices, GpuBufferSlice uniforms, MeshData.DrawState state, Map<String, TextureViewAndSampler> samplers, GpuBufferSlice instance, int first, int count, Map<String, GpuBufferSlice> nativeUniforms, Matrix4fc modelView)
    {
        public Prepared(CompiledRenderPipeline pipeline, GpuBufferSlice vertices, GpuBufferSlice indices, GpuBufferSlice uniforms, MeshData.DrawState state, Map<String, TextureViewAndSampler> samplers, GpuBufferSlice instance, int first, int count, Map<String, GpuBufferSlice> nativeUniforms)
        {
            this(pipeline, vertices, indices, uniforms, state, samplers, instance, first, count, nativeUniforms, null);
        }

        public Prepared(CompiledRenderPipeline pipeline, GpuBufferSlice vertices, GpuBufferSlice indices, GpuBufferSlice uniforms, MeshData.DrawState state, Map<String, TextureViewAndSampler> samplers, GpuBufferSlice instance, int first, int count)
        {
            this(pipeline, vertices, indices, uniforms, state, samplers, instance, first, count, Map.of());
        }

        public Prepared(CompiledRenderPipeline pipeline, GpuBufferSlice vertices, GpuBufferSlice indices, GpuBufferSlice uniforms, MeshData.DrawState state, Map<String, TextureViewAndSampler> samplers)
        {
            this(pipeline, vertices, indices, uniforms, state, samplers, null, 0, state.vertexCount());
        }

        public void render(RenderPass pass)
        {
            if (this.state.indexCount() == 0 || this.count == 0)
            {
                return;
            }

            Matrix4fStack modelView = this.modelView == null ? null : RenderSystem.getModelViewStack();

            if (modelView != null)
            {
                /* Iris reads the normal and inverse matrices from RenderSystem at draw time. */
                modelView.pushMatrix();
                modelView.set(this.modelView);
                modelViewOverrides++;
            }

            try
            {
                this.draw(pass);
            }
            finally
            {
                if (modelView != null)
                {
                    modelView.popMatrix();
                    modelViewOverrides--;
                }
            }
        }

        private void draw(RenderPass pass)
        {
            pass.setPipeline(this.pipeline);
            pass.setVertexBuffer(0, this.vertices);

            if (!this.nativeUniforms.isEmpty())
            {
                RenderSystem.bindDefaultUniforms(pass);

                for (Map.Entry<String, GpuBufferSlice> uniform : this.nativeUniforms.entrySet())
                {
                    pass.setUniform(uniform.getKey(), uniform.getValue());
                }
            }

            if (this.instance != null)
            {
                pass.setVertexBuffer(1, this.instance);
            }

            if (this.uniforms != null)
            {
                pass.setUniform(BBSShader.UNIFORM_BLOCK, this.uniforms);
            }

            for (Map.Entry<String, TextureViewAndSampler> sampler : this.samplers.entrySet())
            {
                pass.setUniform(sampler.getKey(), sampler.getValue().view(), sampler.getValue().sampler());
            }

            if (this.indices == null)
            {
                pass.draw(this.count, 1, this.first, 0);
            }
            else
            {
                pass.setIndexBuffer(this.indices.buffer(), this.state.indexType());
                pass.drawIndexed(this.state.indexCount(), 1, Math.toIntExact(this.indices.offset() / this.state.indexType().bytes), 0, 0);
            }
        }
    }
}
