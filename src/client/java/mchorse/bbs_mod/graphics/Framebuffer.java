package mchorse.bbs_mod.graphics;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.backend.opengl.GlConst;
import com.mojang.renderpearl.backend.opengl.GlStateManager;
import mchorse.bbs_mod.graphics.texture.Texture;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.resources.Identifier;
import org.joml.Vector4f;
import org.joml.Vector4fc;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

public class Framebuffer implements AutoCloseable
{
    private static final Map<GpuFormat, RenderPipeline> BLIT_PIPELINES = new EnumMap<>(GpuFormat.class);
    private static final Map<GpuFormat, RenderPipeline> OPAQUE_BLIT_PIPELINES = new EnumMap<>(GpuFormat.class);

    public int id = -1;
    public final List<Texture> textures = new ArrayList<>();

    private final Map<Texture, Integer> attachments = new HashMap<>();
    private final Map<Integer, Integer> attachedIds = new HashMap<>();
    private boolean deleteTextures;
    private boolean closed;

    public static void blit(GpuTextureView source, GpuTextureView destination, FilterMode filter)
    {
        blit(source, destination, filter, false);
    }

    public static void blitOpaque(GpuTextureView source, GpuTextureView destination, FilterMode filter)
    {
        blit(source, destination, filter, true);
    }

    private static void blit(GpuTextureView source, GpuTextureView destination, FilterMode filter, boolean opaque)
    {
        if (source.texture() == destination.texture())
        {
            throw new IllegalArgumentException("Cannot blit a texture onto itself");
        }

        Map<GpuFormat, RenderPipeline> pipelines = opaque ? OPAQUE_BLIT_PIPELINES : BLIT_PIPELINES;
        int mask = opaque ? ColorTargetState.WRITE_COLOR : ColorTargetState.WRITE_ALL;
        String name = opaque ? "pipeline/blit_opaque_" : "pipeline/blit_";
        RenderPipeline pipeline = pipelines.computeIfAbsent(destination.texture().getFormat(), format -> RenderPipeline.builder().withLocation(Identifier.fromNamespaceAndPath("bbs", name + format.ordinal())).withVertexShader("core/screenquad").withFragmentShader("core/blit_screen").withBindGroupLayout(BindGroupLayouts.IN_SAMPLER).withPrimitiveTopology(PrimitiveTopology.TRIANGLES).withCull(false).withDepthStencilState(Optional.empty()).withColorTargetState(new ColorTargetState(Optional.empty(), format, mask)).build());
        Optional<Vector4fc> clearColor = opaque ? Optional.of(new Vector4f(0F, 0F, 0F, 1F)) : Optional.empty();

        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "BBS framebuffer blit", destination, clearColor))
        {
            pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
            pass.setUniform("InSampler", source, RenderSystem.getSamplerCache().getClampToEdge(filter));
            pass.draw(3, 1, 0, 0);
        }
    }

    public Framebuffer deleteTextures()
    {
        this.deleteTextures = true;

        return this;
    }

    public Texture getMainTexture()
    {
        for (Texture texture : this.textures)
        {
            if (this.attachments.get(texture) == GlConst.GL_COLOR_ATTACHMENT0)
            {
                return texture;
            }
        }

        throw new IllegalStateException("Framebuffer has no color texture");
    }

    public Texture getDepthTexture()
    {
        for (Texture texture : this.textures)
        {
            if (texture.getFormat().isDepth())
            {
                return texture;
            }
        }

        return null;
    }

    public Framebuffer attach(Texture texture)
    {
        return this.attach(texture, texture.getFormat().attachment);
    }

    public Framebuffer attach(Texture texture, int attachment)
    {
        if (this.closed)
        {
            throw new IllegalStateException("Cannot attach to a deleted framebuffer");
        }

        if (this.attachments.containsValue(attachment))
        {
            throw new IllegalArgumentException("Framebuffer attachment is already in use: " + attachment);
        }

        this.textures.add(texture);
        this.attachments.put(texture, attachment);

        return this;
    }

    public RenderPass createRenderPass(CommandEncoder encoder, String label, Optional<Vector4fc> clearColor, OptionalDouble clearDepth)
    {
        Texture depth = this.getDepthTexture();
        GpuTextureView depthView = depth == null ? null : depth.getTextureView();

        return encoder.createRenderPass(() -> label, this.getMainTexture().getTextureView(), clearColor, depthView, clearDepth);
    }

    public void applyClear()
    {
        this.clear();
        this.apply();
    }

    public void apply()
    {
        Texture texture = this.getMainTexture();

        this.bind();
        GlStateManager._viewport(0, 0, texture.width, texture.height);
    }

    public void clear()
    {
        this.clear(new Vector4f(0F), 0D);
    }

    public void clear(Vector4fc color, double depth)
    {
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        Texture depthTexture = this.getDepthTexture();

        if (depthTexture == null)
        {
            encoder.clearColorTexture(this.getMainTexture().getTexture(), color);
        }
        else
        {
            encoder.clearColorAndDepthTextures(this.getMainTexture().getTexture(), color, depthTexture.getTexture(), depth);
        }
    }

    public void bind()
    {
        if (this.closed)
        {
            throw new IllegalStateException("Cannot bind a deleted framebuffer");
        }

        if (this.id < 0)
        {
            this.id = GlStateManager.glGenFramebuffers();
        }

        GlStateManager._glBindFramebuffer(GlConst.GL_FRAMEBUFFER, this.id);

        for (Texture texture : this.textures)
        {
            int attachment = this.attachments.get(texture);
            int id = texture.id;

            texture.getTexture();

            if (this.attachedIds.getOrDefault(attachment, -1) != id)
            {
                GlStateManager._glFramebufferTexture2D(GlConst.GL_FRAMEBUFFER, attachment, texture.target, id, 0);
                this.attachedIds.put(attachment, id);
            }
        }
    }

    public void unbind()
    {
        GlStateManager._glBindFramebuffer(GlConst.GL_FRAMEBUFFER, 0);
    }

    public void resize(int w, int h)
    {
        for (Texture texture : this.textures)
        {
            texture.setSize(w, h);
        }
    }

    public void delete()
    {
        this.close();
    }

    @Override
    public void close()
    {
        this.closed = true;

        if (this.id >= 0)
        {
            GlStateManager._glDeleteFramebuffers(this.id);
            this.id = -1;
        }

        if (this.deleteTextures)
        {
            for (Texture texture : this.textures)
            {
                texture.delete();
            }
        }

        this.textures.clear();
        this.attachments.clear();
        this.attachedIds.clear();
    }
}
