package mchorse.bbs_mod.graphics.texture;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.backend.opengl.GlStateManager;
import com.mojang.renderpearl.util.TextureViewAndSampler;
import mchorse.bbs_mod.utils.resources.Pixels;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.OptionalDouble;

public class Texture implements AutoCloseable
{
    public int id = -1;
    public final int target = GL11.GL_TEXTURE_2D;
    public int width;
    public int height;

    private boolean mipmap;
    private boolean mipmapEnabled;
    private boolean closed;
    private AnimatedTexture parent;
    private TextureFormat format = TextureFormat.RGBA_U8;
    private TextureFilter filter = TextureFilter.NEAREST;
    private TextureWrap wrapS = TextureWrap.REPEAT;
    private TextureWrap wrapT = TextureWrap.REPEAT;
    private GpuTexture texture;
    private GpuTextureView view;
    private final Map<Sampling, GpuSampler> samplers = new HashMap<>();

    public static Pixels pixelsFromTexture(Texture texture)
    {
        return texture.isValid() ? new Pixels(OpenGLTextures.readRGBA(texture.getTexture()), texture.width, texture.height) : null;
    }

    public static Texture textureFromPixels(Pixels pixels, TextureFilter filter)
    {
        Texture texture = new Texture();

        try
        {
            texture.setFilter(filter);
            texture.uploadTexture(pixels);

            return texture;
        }
        catch (RuntimeException | Error e)
        {
            texture.delete();

            throw e;
        }
    }

    public void setParent(AnimatedTexture parent)
    {
        this.parent = parent;
    }

    public AnimatedTexture getParent()
    {
        return this.parent;
    }

    public TextureFormat getFormat()
    {
        return this.format;
    }

    public GpuTexture getTexture()
    {
        if (!this.isValid())
        {
            throw new IllegalStateException("Texture has no allocated storage");
        }

        return this.texture;
    }

    public GpuTextureView getTextureView()
    {
        this.getTexture();

        return this.view;
    }

    public GpuSampler getSampler()
    {
        this.getTexture();

        Sampling sampling = new Sampling(this.filter, this.mipmapEnabled, this.wrapS, this.wrapT);

        return this.samplers.computeIfAbsent(sampling, key ->
        {
            GpuSampler sampler = RenderSystem.getDevice().createSampler(key.wrapS().mode, key.wrapT().mode, key.filter().mode, key.filter().mode, 1, OptionalDouble.of(key.mipmap() ? 4D : 0D));

            try
            {
                OpenGLTextures.configureSampler(sampler, key.filter(), key.mipmap(), key.wrapS(), key.wrapT());

                return sampler;
            }
            catch (RuntimeException | Error e)
            {
                sampler.close();

                throw e;
            }
        });
    }

    public TextureViewAndSampler getSamplerBinding()
    {
        return new TextureViewAndSampler(this.getTextureView(), this.getSampler());
    }

    public boolean isMipmap()
    {
        return this.mipmap;
    }

    public boolean isMipmapEnabled()
    {
        return this.mipmapEnabled;
    }

    public boolean isValid()
    {
        return !this.closed && this.texture != null && !this.texture.isClosed();
    }

    public void bind()
    {
        GlStateManager._bindTexture(OpenGLTextures.getId(this.getTexture()));
    }

    public void bind(int unit)
    {
        GlStateManager._activeTexture(GL13.GL_TEXTURE0 + unit);
        this.bind();
    }

    public void unbind()
    {
        GlStateManager._bindTexture(0);
    }

    public void unbind(int unit)
    {
        GlStateManager._activeTexture(GL13.GL_TEXTURE0 + unit);
        this.unbind();
    }

    public void setFormat(TextureFormat format)
    {
        this.format = format;
    }

    public TextureFilter getFilter()
    {
        return this.filter;
    }

    public boolean isLinear()
    {
        return this.filter.isLinear();
    }

    public void setFilterMipmap(boolean linear, boolean mipmap)
    {
        if (mipmap && !this.isMipmap())
        {
            this.generateMipmap();
        }

        this.mipmapEnabled = mipmap;
        this.setFilter(linear ? TextureFilter.LINEAR : TextureFilter.NEAREST);
    }

    public void setFilter(TextureFilter filter)
    {
        this.filter = filter;
    }

    public void setWrap(TextureWrap wrap)
    {
        this.wrapS = wrap;
        this.wrapT = wrap;
    }

    public void setWrapS(TextureWrap wrap)
    {
        this.wrapS = wrap;
    }

    public void delete()
    {
        this.close();
    }

    @Override
    public void close()
    {
        this.closed = true;
        this.releaseStorage();

        for (GpuSampler sampler : this.samplers.values())
        {
            sampler.close();
        }

        this.samplers.clear();
    }

    private void releaseStorage()
    {
        if (this.view != null)
        {
            this.view.close();
            this.view = null;
        }

        if (this.texture != null)
        {
            this.texture.close();
            this.texture = null;
        }

        this.id = -1;
        this.mipmap = false;
    }

    public void setSize(int width, int height)
    {
        this.allocate(width, height, 1);
    }

    private void allocate(int width, int height, int levels)
    {
        if (this.closed)
        {
            throw new IllegalStateException("Cannot allocate a deleted texture");
        }

        if (this.isValid() && this.width == width && this.height == height && this.texture.getFormat() == this.format.gpu && this.texture.getMipLevels() == levels)
        {
            return;
        }

        if (width < 1 || height < 1)
        {
            throw new IllegalArgumentException("Texture dimensions must be positive");
        }

        GpuDevice device = RenderSystem.getDevice();
        GpuTexture texture = device.createTexture("BBS texture", GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_COPY_SRC | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT, this.format.gpu, width, height, 1, levels);
        GpuTextureView view;
        int id;

        try
        {
            id = OpenGLTextures.getId(texture);
            view = device.createTextureView(texture);
        }
        catch (RuntimeException | Error e)
        {
            texture.close();

            throw e;
        }

        this.releaseStorage();
        this.texture = texture;
        this.view = view;
        this.id = id;
        this.width = width;
        this.height = height;
    }

    public void updateTexture(Pixels pixels)
    {
        if (pixels.bits != 3 && pixels.bits != 4)
        {
            throw new IllegalArgumentException("BBS texture pixels must be RGB or RGBA");
        }

        int count = Math.multiplyExact(pixels.width, pixels.height);
        ByteBuffer data = pixels.getBuffer().duplicate();

        data.clear().limit(Math.multiplyExact(count, pixels.bits));

        ByteBuffer converted = pixels.bits == 3 ? MemoryUtil.memAlloc(Math.multiplyExact(count, 4)) : null;

        try
        {
            if (converted != null)
            {
                while (data.hasRemaining())
                {
                    converted.put(data.get()).put(data.get()).put(data.get()).put((byte) 255);
                }

                data = converted.flip();
            }

            this.setFormat(TextureFormat.RGBA_U8);
            this.allocate(pixels.width, pixels.height, Math.min(5, 32 - Integer.numberOfLeadingZeros(Math.max(pixels.width, pixels.height))));
            RenderSystem.getDevice().createCommandEncoder().writeToTexture(this.texture, data, 0, 0, 0, 0, pixels.width, pixels.height);
        }
        finally
        {
            if (converted != null)
            {
                MemoryUtil.memFree(converted);
            }
        }

        this.mipmap = false;

        if (this.mipmapEnabled)
        {
            this.generateMipmap();
        }
    }

    public void uploadTexture(Pixels pixels)
    {
        try
        {
            this.updateTexture(pixels);
        }
        finally
        {
            pixels.delete();
        }
    }

    public void generateMipmap()
    {
        OpenGLTextures.generateMipmap(this.getTexture());
        this.mipmap = true;
    }

    private record Sampling(TextureFilter filter, boolean mipmap, TextureWrap wrapS, TextureWrap wrapT)
    {}
}
