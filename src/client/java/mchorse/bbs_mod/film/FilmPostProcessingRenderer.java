package mchorse.bbs_mod.film;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.util.TextureViewAndSampler;
import mchorse.bbs_mod.camera.clips.misc.FilterClip.FilterPass;
import mchorse.bbs_mod.graphics.shader.BBSMesh;
import mchorse.bbs_mod.graphics.shader.BBSShader;
import org.joml.Vector4f;
import org.joml.Vector4fc;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public class FilmPostProcessingRenderer implements AutoCloseable
{
    private RenderTarget first;
    private RenderTarget second;

    public void render(List<FilterPass> filters, RenderTarget target, BBSShader shader, float tanHalfFov)
    {
        if (filters.isEmpty() || target.width <= 0 || target.height <= 0)
        {
            return;
        }

        this.resize(target.width, target.height);

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        GpuTextureView source = target.getColorTextureView();
        RenderTarget destination = this.first;

        for (FilterPass filter : filters)
        {
            shader.getUniform("FilterType").set(filter.type());
            shader.getUniform("Parameters").set(filter.first(), filter.second(), filter.third());
            shader.getUniform("Strength").set(filter.strength());
            shader.getUniform("TanHalfFov").set(tanHalfFov);
            this.draw(encoder, shader, source, destination.getColorTextureView(), ColorTargetState.WRITE_ALL, Optional.empty());

            source = destination.getColorTextureView();
            destination = destination == this.first ? this.second : this.first;
        }

        shader.getUniform("FilterType").set(-1);
        shader.getUniform("Strength").set(0F);
        this.draw(encoder, shader, source, target.getColorTextureView(), ColorTargetState.WRITE_ALL, Optional.empty());
    }

    /**
     * Box-filters a supersampled frame in linear light. The destination stays opaque, same as with blitOpaque()
     */
    public void downsample(GpuTextureView source, GpuTextureView destination, int scale, BBSShader shader)
    {
        shader.getUniform("Scale").set(scale);
        this.draw(RenderSystem.getDevice().createCommandEncoder(), shader, source, destination, ColorTargetState.WRITE_COLOR, Optional.of(new Vector4f(0F, 0F, 0F, 1F)));
    }

    private void resize(int width, int height)
    {
        if (this.first != null && this.first.width == width && this.first.height == height)
        {
            return;
        }

        this.close();

        try
        {
            this.first = new TextureTarget("BBS film filter first", width, height, GpuFormat.RGBA16_FLOAT, null);
            this.second = new TextureTarget("BBS film filter second", width, height, GpuFormat.RGBA16_FLOAT, null);
        }
        catch (RuntimeException | Error e)
        {
            this.close();

            throw e;
        }
    }

    private void draw(CommandEncoder encoder, BBSShader shader, GpuTextureView source, GpuTextureView destination, int colorMask, Optional<Vector4fc> clearColor)
    {
        GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        BBSShader.DrawState state = new BBSShader.DrawState(PrimitiveTopology.QUADS, false, Optional.empty(), Optional.empty(), destination.texture().getFormat(), colorMask);
        BBSMesh.Prepared prepared;

        try (ByteBufferBuilder memory = new ByteBufferBuilder(80))
        {
            BufferBuilder builder = new BufferBuilder(memory, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX);

            builder.addVertex(-1F, -1F, 0F).setUv(0F, 0F);
            builder.addVertex(1F, -1F, 0F).setUv(1F, 0F);
            builder.addVertex(1F, 1F, 0F).setUv(1F, 1F);
            builder.addVertex(-1F, 1F, 0F).setUv(0F, 1F);

            try (MeshData mesh = builder.buildOrThrow())
            {
                prepared = new BBSMesh(mesh, shader, state, Map.of("Sampler0", new TextureViewAndSampler(source, sampler))).prepare(encoder);
            }
        }

        try (RenderPass pass = encoder.createRenderPass(() -> "BBS film filter", destination, clearColor))
        {
            prepared.render(pass);
        }
    }

    @Override
    public void close()
    {
        if (this.first != null)
        {
            this.first.destroyBuffers();
            this.first = null;
        }

        if (this.second != null)
        {
            this.second.destroyBuffers();
            this.second = null;
        }
    }
}
